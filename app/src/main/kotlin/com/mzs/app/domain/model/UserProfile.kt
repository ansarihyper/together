package com.mzs.app.domain.model

data class UserProfile(
    val id: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val lastSeen: String? = null,
    val createdAt: String = "",
)
