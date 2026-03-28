package iam699030.gmail.logicgate.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [ProcessEntity::class], version = 2, exportSchema = false)
abstract class LogicGateDatabase : RoomDatabase() {

    abstract fun processDao(): ProcessDao

    companion object {
        @Volatile
        private var instance: LogicGateDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE processes ADD COLUMN timeTriggerHour INTEGER NOT NULL DEFAULT -1"
                )
                db.execSQL(
                    "ALTER TABLE processes ADD COLUMN timeTriggerMinute INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE processes ADD COLUMN timeTriggerRepeatDaily INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun getInstance(context: Context): LogicGateDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LogicGateDatabase::class.java,
                    "logicgate.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
