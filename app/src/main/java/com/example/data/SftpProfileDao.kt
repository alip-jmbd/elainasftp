package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SftpProfileDao {
    @Query("SELECT * FROM sftp_profiles ORDER BY lastConnected DESC, label ASC")
    fun getAllProfiles(): Flow<List<SftpProfile>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: SftpProfile)

    @Delete
    suspend fun deleteProfile(profile: SftpProfile)

    @Query("SELECT * FROM sftp_profiles WHERE id = :id")
    suspend fun getProfileById(id: Int): SftpProfile?
}
