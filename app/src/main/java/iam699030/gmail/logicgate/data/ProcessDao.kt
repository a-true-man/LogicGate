package iam699030.gmail.logicgate.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProcessDao {

    @Query("SELECT * FROM processes ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ProcessEntity>>

    @Query("SELECT * FROM processes WHERE isRunning = 1")
    fun observeRunningProcesses(): Flow<List<ProcessEntity>>

    /**
     * Blocking read — call only from a background thread (never the main thread).
     * Used for immediate event triggers so we never rely on a possibly stale Flow snapshot.
     */
    @Query("SELECT * FROM processes WHERE isRunning = 1")
    fun getRunningProcessesSync(): List<ProcessEntity>

    @Query("SELECT * FROM processes")
    suspend fun getAllProcesses(): List<ProcessEntity>

    @Query("SELECT * FROM processes WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ProcessEntity?

    @Insert
    suspend fun insert(entity: ProcessEntity): Long

    @Update
    suspend fun update(entity: ProcessEntity)

    @Delete
    suspend fun delete(entity: ProcessEntity)

    @Query("UPDATE processes SET isRunning = :running WHERE id = :id")
    suspend fun updateRunningState(id: Long, running: Boolean)

    @Query("UPDATE processes SET isRunning = 0")
    suspend fun clearAllRunning()

    @Query("SELECT COUNT(*) FROM processes WHERE isRunning = 1")
    suspend fun countRunning(): Int
}
