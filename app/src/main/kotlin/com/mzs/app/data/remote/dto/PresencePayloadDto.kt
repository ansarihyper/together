package com.mzs.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PresencePayloadDto(
    @SerialName("user_id")
    val userId: String,
)
