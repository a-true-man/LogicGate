package iam699030.gmail.logicgate.data

import kotlinx.coroutines.flow.Flow

class ProcessRepository(private val dao: ProcessDao) {

    fun observeAll(): Flow<List<ProcessEntity>> = dao.observeAll()

    fun observeRunningProcesses(): Flow<List<ProcessEntity>> = dao.observeRunningProcesses()

    suspend fun getById(id: Long): ProcessEntity? = dao.getById(id)

    suspend fun insert(entity: ProcessEntity): Long = dao.insert(entity)

    suspend fun update(entity: ProcessEntity) = dao.update(entity)

    suspend fun delete(entity: ProcessEntity) = dao.delete(entity)

    suspend fun updateRunningState(id: Long, running: Boolean) = dao.updateRunningState(id, running)

    suspend fun clearAllRunning() = dao.clearAllRunning()

    suspend fun countRunning(): Int = dao.countRunning()
}
