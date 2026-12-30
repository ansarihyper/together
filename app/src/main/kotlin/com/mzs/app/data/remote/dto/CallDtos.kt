package com.mzs.app.data.remote.dto

import com.mzs.app.domain.model.CallSession
import com.mzs.app.domain.model.CallStatus
import com.mzs.app.domain.model.CallTokenResponse
import com.mzs.app.domain.model.CallType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CallSessionDto(
    @SerialName("id") val id: String,
    @SerialName("room_id") val roomId: String,
    @SerialName("started_by") val startedBy: String,
    @SerialName("type") val type: String,
    @SerialName("status") val status: String,
    @SerialName("started_at") val startedAt: String,
    @SerialName("ended_at") val endedAt: String? = null,
) {
    fun toDomain(): CallSession = CallSession(
        id = id,
        roomId = roomId,
        startedBy = startedBy,
        type = CallType.fromWire(type),
        status = CallStatus.fromWire(status),
        startedAt = startedAt,
        endedAt = endedAt,
    )
}

@Serializable
data class LiveKitTokenResponseDto(
    @SerialName("token") val token: String = "",
    @SerialName("url") val url: String = "",
    @SerialName("roomName") val roomName: String = "",
    @SerialName("error") val error: String? = null,
) {
    fun toDomain(fallbackUrl: String): CallTokenResponse = CallTokenResponse(
        token = token,
        url = url.ifBlank { fallbackUrl },
        roomName = roomName,
    )
}
