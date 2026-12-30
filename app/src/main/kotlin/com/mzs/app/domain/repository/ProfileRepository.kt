package com.mzs.app.domain.repository

import com.mzs.app.domain.model.UserProfile

interface ProfileRepository {
    suspend fun getCurrentProfile(): Result<UserProfile>
    suspend fun updateDisplayName(displayName: String): Result<UserProfile>
    suspend fun uploadAvatar(bytes: ByteArray, contentType: String = "image/jpeg"): Result<UserProfile>
    suspend fun touchLastSeen(): Result<Unit>
}
