package com.mzs.app.domain.repository

interface PushRepository {
    suspend fun saveToken(token: String): Result<Unit>
    suspend fun refreshAndSyncCurrentToken(): Result<Unit>
    suspend fun deleteCurrentToken(): Result<Unit>
}
