package com.mzs.app.data.remote.dto

import com.mzs.app.domain.model.UserProfile
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProfileDto(
    val id: String,
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_url")
    val avatarUrl: String? = null,
    @SerialName("last_seen")
    val lastSeen: String? = null,
    @SerialName("created_at")
    val createdAt: String = "",
) {
    fun toDomain(): UserProfile = UserProfile(
        id = id,
        displayName = displayName.ifBlank { "Member" },
        avatarUrl = avatarUrl,
        lastSeen = lastSeen,
        createdAt = createdAt,
    )
}
