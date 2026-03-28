package iam699030.gmail.logicgate

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import iam699030.gmail.logicgate.data.ProcessEntity
import iam699030.gmail.logicgate.ui.ProcessListAdapter
import iam699030.gmail.logicgate.util.BatteryOptimizationHelper
import kotlinx.coroutines.launch

class MainActivity : LocalizedAppCompatActivity() {

    private val viewModel: HomeViewModel by viewModels()
    private lateinit var adapter: ProcessListAdapter
    private var pendingRunProcessId: Long? = null
    private var batteryExemptionDialog: AlertDialog? = null

    private val batteryOptimizationLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        /* Status refreshed in onResume via maybeShowBatteryExemptionPrompt() */
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val id = pendingRunProcessId
        pendingRunProcessId = null
        if (id != null && granted) {
            viewModel.setProcessRunning(id, true)
        } else if (!granted) {
            Toast.makeText(
                this,
                getString(R.string.process_run_needs_notifications),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        val root = findViewById<View>(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val toolbar = findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbar)
        toolbar.setTitle(R.string.main_title)
        toolbar.inflateMenu(R.menu.menu_main)
        toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_settings -> {
                    startActivity(android.content.Intent(this, SettingsActivity::class.java))
                    true
                }
                R.id.action_logs -> {
                    startActivity(android.content.Intent(this, LogActivity::class.java))
                    true
                }
                else -> false
            }
        }

        adapter = ProcessListAdapter(
            onEdit = { p -> startActivity(EditorActivity.createIntent(this, p.id)) },
            onDelete = { p -> confirmDelete(p) },
            onToggleRun = { p -> toggleRun(p) }
        )
        val recycler = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.processRecycler)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        val empty = findViewById<View>(R.id.emptyProcesses)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.processes.collect { list ->
                    adapter.submitList(list)
                    empty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }

        findViewById<FloatingActionButton>(R.id.fabNewProcess).setOnClickListener {
            showNewProcessDialog()
        }
    }

    override fun onResume() {
        super.onResume()
        maybeShowBatteryExemptionPrompt()
    }

    @SuppressLint("BatteryLife")
    private fun maybeShowBatteryExemptionPrompt() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        if (BatteryOptimizationHelper.isIgnoringBatteryOptimizations(this)) {
            batteryExemptionDialog?.dismiss()
            batteryExemptionDialog = null
            return
        }
        if (batteryExemptionDialog?.isShowing == true) return
        batteryExemptionDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.main_battery_required_title)
            .setMessage(R.string.main_battery_required_message)
            .setCancelable(false)
            .setPositiveButton(R.string.main_battery_request_exemption) { _, _ ->
                batteryOptimizationLauncher.launch(
                    BatteryOptimizationHelper.createRequestIgnoreBatteryOptimizationsIntent(this)
                )
            }
            .setNeutralButton(R.string.settings_battery_open_settings) { _, _ ->
                BatteryOptimizationHelper.openAppBatterySettings(this)
            }
            .show()
    }

    private fun showNewProcessDialog() {
        val input = TextInputEditText(this)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val wrap = FrameLayout(this).apply {
            setPadding(pad, pad / 2, pad, pad)
            addView(
                input,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.process_new_dialog_title)
            .setView(wrap)
            .setPositiveButton(android.R.string.ok) { d, _ ->
                val name = input.text?.toString()?.trim().orEmpty()
                if (name.isEmpty()) {
                    Toast.makeText(this, R.string.process_name_required, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                viewModel.createProcess(name) { id ->
                    startActivity(EditorActivity.createIntent(this, id))
                }
                d.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirmDelete(process: ProcessEntity) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.process_delete_confirm_title)
            .setMessage(getString(R.string.process_delete_confirm_message, process.name))
            .setPositiveButton(R.string.process_delete) { _, _ ->
                viewModel.deleteProcess(process)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun toggleRun(process: ProcessEntity) {
        val wantRun = !process.isRunning
        if (wantRun && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingRunProcessId = process.id
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        viewModel.setProcessRunning(process.id, wantRun)
    }
}
