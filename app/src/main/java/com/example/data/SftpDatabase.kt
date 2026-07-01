package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [SftpProfile::class], version = 1, exportSchema = false)
abstract class SftpDatabase : RoomDatabase() {
    abstract fun sftpProfileDao(): SftpProfileDao

    companion object {
        @Volatile
        private var INSTANCE: SftpDatabase? = null

        fun getDatabase(context: Context): SftpDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    SftpDatabase::class.java,
                    "sftp_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
