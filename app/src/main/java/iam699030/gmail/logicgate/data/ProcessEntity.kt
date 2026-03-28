package iam699030.gmail.logicgate.data

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "processes")
@Keep
data class ProcessEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val blocklyXml: String,
    val compiledJs: String,
    val isRunning: Boolean = false,
    /** Local wall-clock hour [0,23] for [AlarmManager]; `-1` = no time hat / alarm. */
    val timeTriggerHour: Int = -1,
    val timeTriggerMinute: Int = 0,
    val timeTriggerRepeatDaily: Boolean = false
)
