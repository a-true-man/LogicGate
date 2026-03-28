package iam699030.gmail.logicgate

import android.os.Bundle
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import iam699030.gmail.logicgate.util.LogicLogger
import kotlinx.coroutines.launch

class LogActivity : LocalizedAppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_log)
        val root = findViewById<androidx.constraintlayout.widget.ConstraintLayout>(R.id.log_root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            setTitle(R.string.log_title)
            setNavigationOnClickListener { finish() }
            navigationIcon = androidx.appcompat.content.res.AppCompatResources.getDrawable(
                this@LogActivity,
                androidx.appcompat.R.drawable.abc_ic_ab_back_material
            )
        }

        val logView = findViewById<TextView>(R.id.log_content)
        lifecycleScope.launch {
            val text = LogicLogger.readAllText(this@LogActivity)
            logView.text = if (text.isBlank()) {
                getString(R.string.log_empty)
            } else {
                text
            }
        }
    }
}
