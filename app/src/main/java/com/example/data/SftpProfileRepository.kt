package com.example.data

import kotlinx.coroutines.flow.Flow

class SftpProfileRepository(private val sftpProfileDao: SftpProfileDao) {
    val allProfiles: Flow<List<SftpProfile>> = sftpProfileDao.getAllProfiles()

    suspend fun insert(profile: SftpProfile) = sftpProfileDao.insertProfile(profile)

    suspend fun delete(profile: SftpProfile) = sftpProfileDao.deleteProfile(profile)

    suspend fun getProfileById(id: Int) = sftpProfileDao.getProfileById(id)
}
