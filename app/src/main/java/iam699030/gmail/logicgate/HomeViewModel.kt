package iam699030.gmail.logicgate

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import iam699030.gmail.logicgate.data.LogicGateDatabase
import iam699030.gmail.logicgate.data.ProcessEntity
import iam699030.gmail.logicgate.data.ProcessRepository
import iam699030.gmail.logicgate.service.ExecutionService
import iam699030.gmail.logicgate.trigger.TimeTriggerScheduler
import iam699030.gmail.logicgate.util.DirectBootPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProcessRepository(LogicGateDatabase.getInstance(application).processDao())

    val processes = repository.observeAll().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    fun createProcess(name: String, onInserted: (Long) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = repository.insert(
                ProcessEntity(
                    name = name,
                    blocklyXml = "",
                    compiledJs = ""
                )
            )
            withContext(Dispatchers.Main) { onInserted(id) }
        }
    }

    fun deleteProcess(process: ProcessEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.delete(process)
            DirectBootPrefs.setAnyRunning(
                getApplication(),
                repository.countRunning() > 0
            )
            TimeTriggerScheduler.syncAlarms(getApplication())
        }
    }

    fun setProcessRunning(id: Long, running: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateRunningState(id, running)
            DirectBootPrefs.setAnyRunning(
                getApplication(),
                repository.countRunning() > 0
            )
            TimeTriggerScheduler.syncAlarms(getApplication())
            if (running) {
                withContext(Dispatchers.Main) {
                    ExecutionService.start(getApplication())
                }
            }
        }
    }
}
