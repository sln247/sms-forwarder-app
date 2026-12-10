package com.example

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SmsRelayEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PayRelayDatabase : RoomDatabase() {

    abstract fun smsRelayDao(): SmsRelayDao

    companion object {
        @Volatile
        private var instance: PayRelayDatabase? = null

        fun getInstance(context: Context): PayRelayDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PayRelayDatabase::class.java,
                    "pay_relay_db"
                ).build().also { instance = it }
            }
        }
    }
}
