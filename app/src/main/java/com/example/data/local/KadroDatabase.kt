package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [TeamMemberEntity::class, WorkEntryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class KadroDatabase : RoomDatabase() {
    abstract fun kadroDao(): KadroDao

    companion object {
        @Volatile
        private var INSTANCE: KadroDatabase? = null

        fun getInstance(context: Context): KadroDatabase {
            return INSTANCE ?: synchronized(this) {
                val appContext = context.applicationContext
                val instance = Room.databaseBuilder(
                    appContext,
                    KadroDatabase::class.java,
                    "kadro_sayim.db"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                                getInstance(appContext).kadroDao().upsertMembers(DefaultRoster.members)
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
