package com.mzs.app.data.remote.dto

import com.mzs.app.domain.model.MovieSyncAction
import com.mzs.app.domain.model.MovieSyncEvent
import com.mzs.app.domain.model.WatchSession
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WatchSessionDto(
    @SerialName("id") val id: String,
    @SerialName("room_id") val roomId: String,
    @SerialName("started_by") val startedBy: String,
    @SerialName("file_name") val fileName: String,
    @SerialName("file_size") val fileSize: Long = 0L,
    @SerialName("duration_ms") val durationMs: Long = 0L,
    @SerialName("started_at") val startedAt: String,
    @SerialName("ended_at") val endedAt: String? = null,
) {
    fun toDomain(): WatchSession = WatchSession(
        id = id,
        roomId = roomId,
        startedBy = startedBy,
        fileName = fileName,
        fileSize = fileSize,
        durationMs = durationMs,
        startedAt = startedAt,
        endedAt = endedAt,
    )
}

@Serializable
data class MovieSyncBroadcastDto(
    @SerialName("action") val action: String,
    @SerialName("position_ms") val positionMs: Long = 0L,
    @SerialName("is_playing") val isPlaying: Boolean = false,
    @SerialName("playback_speed") val playbackSpeed: Float = 1f,
    @SerialName("is_buffering") val isBuffering: Boolean = false,
    @SerialName("file_name") val fileName: String? = null,
    @SerialName("file_size") val fileSize: Long = 0L,
    @SerialName("duration_ms") val durationMs: Long = 0L,
    @SerialName("emoji") val emoji: String? = null,
    @SerialName("server_timestamp_ms") val serverTimestampMs: Long = 0L,
    @SerialName("sender_id") val senderId: String = "",
    @SerialName("sender_name") val senderName: String = "",
) {
    fun toDomain(): MovieSyncEvent? {
        val parsedAction = runCatching { MovieSyncAction.valueOf(action) }.getOrNull() ?: return null
        return MovieSyncEvent(
            action = parsedAction,
            positionMs = positionMs,
            isPlaying = isPlaying,
            playbackSpeed = playbackSpeed,
            isBuffering = isBuffering,
            fileName = fileName,
            fileSize = fileSize,
            durationMs = durationMs,
            emoji = emoji,
            serverTimestampMs = serverTimestampMs,
            senderId = senderId,
            senderName = senderName,
        )
    }

    companion object {
        fun fromDomain(event: MovieSyncEvent): MovieSyncBroadcastDto = MovieSyncBroadcastDto(
            action = event.action.name,
            positionMs = event.positionMs,
            isPlaying = event.isPlaying,
            playbackSpeed = event.playbackSpeed,
            isBuffering = event.isBuffering,
            fileName = event.fileName,
            fileSize = event.fileSize,
            durationMs = event.durationMs,
            emoji = event.emoji,
            serverTimestampMs = event.serverTimestampMs,
            senderId = event.senderId,
            senderName = event.senderName,
        )
    }
}
