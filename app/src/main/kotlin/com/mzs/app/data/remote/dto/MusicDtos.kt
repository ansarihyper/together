package com.mzs.app.data.remote.dto

import com.mzs.app.domain.model.MusicSyncAction
import com.mzs.app.domain.model.MusicSyncEvent
import com.mzs.app.domain.model.QueueItem
import com.mzs.app.domain.model.RepeatModeState
import com.mzs.app.domain.model.Song
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SongDto(
    val id: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("uploaded_by")
    val uploadedBy: String,
    val title: String,
    val artist: String = "Unknown Artist",
    @SerialName("cover_url")
    val coverUrl: String? = null,
    @SerialName("audio_url")
    val audioUrl: String,
    @SerialName("duration_ms")
    val durationMs: Long = 0L,
    @SerialName("created_at")
    val createdAt: String = "",
) {
    fun toDomain(
        resolvedCoverUrl: String? = null,
        resolvedAudioUrl: String? = null,
    ): Song = Song(
        id = id,
        roomId = roomId,
        uploadedBy = uploadedBy,
        title = title,
        artist = artist,
        coverPath = coverUrl,
        coverUrl = resolvedCoverUrl,
        audioPath = audioUrl,
        audioUrl = resolvedAudioUrl,
        durationMs = durationMs,
        createdAt = createdAt,
    )
}

@Serializable
data class QueueItemDto(
    val id: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("song_id")
    val songId: String,
    val position: Int = 0,
    @SerialName("added_by")
    val addedBy: String,
) {
    fun toDomain(song: Song? = null): QueueItem = QueueItem(
        id = id,
        roomId = roomId,
        songId = songId,
        position = position,
        addedBy = addedBy,
        song = song,
    )
}

@Serializable
data class MusicSyncBroadcastDto(
    val action: String,
    @SerialName("song_id")
    val songId: String? = null,
    @SerialName("position_ms")
    val positionMs: Long = 0L,
    @SerialName("is_playing")
    val isPlaying: Boolean = false,
    val shuffle: Boolean = false,
    @SerialName("repeat_mode")
    val repeatMode: String = "OFF",
    @SerialName("server_timestamp_ms")
    val serverTimestampMs: Long = 0L,
    @SerialName("sender_id")
    val senderId: String = "",
    @SerialName("sender_name")
    val senderName: String = "Partner",
) {
    fun toDomain(): MusicSyncEvent? {
        val parsedAction = MusicSyncAction.fromWire(action) ?: return null
        return MusicSyncEvent(
            action = parsedAction,
            songId = songId,
            positionMs = positionMs,
            isPlaying = isPlaying,
            shuffle = shuffle,
            repeatMode = RepeatModeState.fromWire(repeatMode),
            serverTimestampMs = serverTimestampMs,
            senderId = senderId,
            senderName = senderName,
        )
    }

    companion object {
        fun fromDomain(event: MusicSyncEvent): MusicSyncBroadcastDto = MusicSyncBroadcastDto(
            action = event.action.wireValue,
            songId = event.songId,
            positionMs = event.positionMs,
            isPlaying = event.isPlaying,
            shuffle = event.shuffle,
            repeatMode = event.repeatMode.wireValue,
            serverTimestampMs = event.serverTimestampMs,
            senderId = event.senderId,
            senderName = event.senderName,
        )
    }
}
