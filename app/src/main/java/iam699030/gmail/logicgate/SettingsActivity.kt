package iam699030.gmail.logicgate

import android.annotation.SuppressLint
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import iam699030.gmail.logicgate.bridge.BlocklyBridge
import iam699030.gmail.logicgate.settings.AppSettings
import org.json.JSONObject
import iam699030.gmail.logicgate.util.BatteryOptimizationHelper
import iam699030.gmail.logicgate.util.LogicLogger
import iam699030.gmail.logicgate.util.OemSettingsHelper

class SettingsActivity : LocalizedAppCompatActivity() {

    private lateinit var batteryStatusText: TextView
    private lateinit var appLanguageSwitch: SwitchCompat
    private lateinit var blockLanguageSwitch: SwitchCompat

    private val blocklyBridge by lazy {
        BlocklyBridge(this, BlocklyBridge.NOTIFICATION_CHANNEL_ACTIONS)
    }

    private val batteryExemptionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshBatteryStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_settings)
        val root = findViewById<androidx.constraintlayout.widget.ConstraintLayout>(R.id.settings_root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            setTitle(R.string.settings_title)
            navigationIcon = androidx.appcompat.content.res.AppCompatResources.getDrawable(
                this@SettingsActivity,
                androidx.appcompat.R.drawable.abc_ic_ab_back_material
            )
            setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        }

        appLanguageSwitch = findViewById(R.id.switch_app_language_hebrew)
        bindSwitch(appLanguageSwitch, AppSettings.getAppLanguageTag() == AppSettings.LANGUAGE_HEBREW) { isChecked ->
            val tag = if (isChecked) AppSettings.LANGUAGE_HEBREW else AppSettings.LANGUAGE_ENGLISH
            AppSettings.setAppLanguageTag(tag)
            val label = if (isChecked) {
                getString(R.string.language_name_hebrew)
            } else {
                getString(R.string.language_name_english)
            }
            LogicLogger.i(
                this,
                getString(R.string.log_tag_settings),
                getString(R.string.log_settings_app_language_changed, label)
            )
            recreate()
        }

        blockLanguageSwitch = findViewById(R.id.switch_block_language_hebrew)
        bindSwitch(blockLanguageSwitch, AppSettings.getBlockLanguageTag() == AppSettings.LANGUAGE_HEBREW) { isChecked ->
            val tag = if (isChecked) AppSettings.LANGUAGE_HEBREW else AppSettings.LANGUAGE_ENGLISH
            AppSettings.setBlockLanguageTag(tag)
            val label = if (isChecked) {
                getString(R.string.language_name_hebrew)
            } else {
                getString(R.string.language_name_english)
            }
            LogicLogger.i(
                this,
                getString(R.string.log_tag_settings),
                getString(R.string.log_settings_block_language_changed, label)
            )
        }

        batteryStatusText = findViewById(R.id.text_battery_status)

        findViewById<MaterialButton>(R.id.button_test_notification).setOnClickListener {
            val json = JSONObject().apply {
                put("title", getString(R.string.app_name))
                put("body", getString(R.string.settings_test_notification_body))
            }.toString()
            blocklyBridge.actionShowNotification(json)
        }
        findViewById<MaterialButton>(R.id.button_test_log).setOnClickListener {
            val json = JSONObject().apply {
                put("message", getString(R.string.settings_test_log_message))
            }.toString()
            blocklyBridge.logFromBlockly(json)
        }

        findViewById<MaterialButton>(R.id.button_battery_request).setOnClickListener {
            requestIgnoreBatteryOptimizations()
        }
        findViewById<MaterialButton>(R.id.button_battery_open_settings).setOnClickListener {
            BatteryOptimizationHelper.openAppBatterySettings(this)
        }

        findViewById<MaterialButton>(R.id.button_oem_dontkillmyapp).setOnClickListener {
            OemSettingsHelper.openDontKillMyAppInBrowser(this)
        }
        findViewById<MaterialButton>(R.id.button_oem_exact_alarm).apply {
            visibility = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) View.VISIBLE else View.GONE
            setOnClickListener {
                OemSettingsHelper.openExactAlarmSettings(this@SettingsActivity)
            }
        }
        findViewById<MaterialButton>(R.id.button_oem_app_details).setOnClickListener {
            OemSettingsHelper.openThisAppDetailsSettings(this)
        }
        findViewById<MaterialButton>(R.id.button_oem_samsung).setOnClickListener {
            OemSettingsHelper.tryOpenSamsungDeviceCare(this)
        }
        findViewById<MaterialButton>(R.id.button_oem_xiaomi).setOnClickListener {
            OemSettingsHelper.tryOpenXiaomiAutostartOrBattery(this)
        }

        refreshBatteryStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshBatteryStatus()
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBatteryOptimizations() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            batteryExemptionLauncher.launch(
                BatteryOptimizationHelper.createRequestIgnoreBatteryOptimizationsIntent(this)
            )
        }
    }

    private fun refreshBatteryStatus() {
        val ignoring = BatteryOptimizationHelper.isIgnoringBatteryOptimizations(this)
        batteryStatusText.text = if (ignoring) {
            getString(R.string.settings_battery_status_allowed)
        } else {
            getString(R.string.settings_battery_status_restricted)
        }
    }

    private fun bindSwitch(switchView: SwitchCompat, checked: Boolean, onUserChange: (Boolean) -> Unit) {
        switchView.setOnCheckedChangeListener(null)
        switchView.isChecked = checked
        switchView.setOnCheckedChangeListener { _, isChecked -> onUserChange(isChecked) }
    }
}
