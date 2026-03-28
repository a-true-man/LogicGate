package iam699030.gmail.logicgate

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import iam699030.gmail.logicgate.data.LogicGateDatabase
import iam699030.gmail.logicgate.bridge.TimeTriggerSavePayload
import iam699030.gmail.logicgate.data.ProcessEntity
import iam699030.gmail.logicgate.data.ProcessRepository
import iam699030.gmail.logicgate.settings.AppSettings
import iam699030.gmail.logicgate.trigger.TimeTriggerScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EditorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProcessRepository(LogicGateDatabase.getInstance(application).processDao())

    /** Saved XML from DB; reinjected after Blockly reload (e.g. block language change). */
    var workspaceSeedXml: String? = null
        private set

    fun blocklyAssetUrl(): String {
        val lang = when (AppSettings.getBlockLanguageTag()) {
            AppSettings.LANGUAGE_HEBREW -> AppSettings.LANGUAGE_HEBREW
            else -> AppSettings.LANGUAGE_ENGLISH
        }
        return "file:///android_asset/blockly/index.html?lang=$lang&minimal=1&v=9"
    }

    fun loadProcess(processId: Long, onLoaded: (ProcessEntity?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val p = repository.getById(processId)
            val seed = p?.blocklyXml?.takeIf { it.isNotBlank() }
            withContext(Dispatchers.Main) {
                workspaceSeedXml = seed
                onLoaded(p)
            }
        }
    }

    fun saveProcess(
        processId: Long,
        blocklyXml: String,
        compiledJs: String,
        timeTrigger: TimeTriggerSavePayload?,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = repository.getById(processId)
            if (existing == null) {
                withContext(Dispatchers.Main) { onDone(false) }
                return@launch
            }
            val hour = if (timeTrigger?.enabled == true) timeTrigger.hour.coerceIn(0, 23) else -1
            val minute = if (hour >= 0) (timeTrigger?.minute ?: 0).coerceIn(0, 59) else 0
            val repeatDaily = hour >= 0 && (timeTrigger?.repeatDaily == true)
            repository.update(
                existing.copy(
                    blocklyXml = blocklyXml,
                    compiledJs = compiledJs,
                    timeTriggerHour = hour,
                    timeTriggerMinute = minute,
                    timeTriggerRepeatDaily = repeatDaily
                )
            )
            TimeTriggerScheduler.syncAlarms(getApplication())
            withContext(Dispatchers.Main) { onDone(true) }
        }
    }
}
