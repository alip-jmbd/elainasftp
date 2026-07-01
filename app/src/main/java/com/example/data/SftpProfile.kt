package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sftp_profiles")
data class SftpProfile(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val label: String,
    val host: String,
    val port: Int = 22,
    val username: String,
    val authType: String, // "PASSWORD" or "PRIVATE_KEY"
    val password: String? = null,
    val privateKey: String? = null,
    val lastConnected: Long = 0L
)
