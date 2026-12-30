package com.mzs.app.domain.model

data class RoomMembership(
    val room: Room,
    val currentUser: UserProfile,
    val partner: UserProfile? = null,
)
