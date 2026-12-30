package com.mzs.app.data.remote.dto

import com.mzs.app.domain.model.Room
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RoomDto(
    val id: String,
    val code: String,
    @SerialName("owner_id")
    val ownerId: String,
    @SerialName("partner_id")
    val partnerId: String? = null,
    @SerialName("created_at")
    val createdAt: String = "",
) {
    fun toDomain(): Room = Room(
        id = id,
        code = code,
        ownerId = ownerId,
        partnerId = partnerId,
        createdAt = createdAt,
    )
}
