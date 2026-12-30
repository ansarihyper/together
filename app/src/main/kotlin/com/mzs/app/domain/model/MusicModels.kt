package com.mzs.app.domain.model

data class Song(
    val id: String,
    val roomId: String,
    val uploadedBy: String,
    val title: String,
    val artist: String,
    val coverPath: String? = null,
    val coverUrl: String? = null,
    val audioPath: String,
    val audioUrl: String? = null,
    val durationMs: Long = 0L,
    val createdAt: String = "",
)

data class QueueItem(
    val id: String,
    val roomId: String,
    val songId: String,
    val position: Int,
    val addedBy: String,
    val song: Song? = null,
)

enum class RepeatModeState(val wireValue: String) {
    OFF("OFF"),
    ALL("ALL"),
    ONE("ONE");

    fun next(): RepeatModeState = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }

    companion object {
        fun fromWire(raw: String?): RepeatModeState = when (raw?.uppercase()) {
            "ALL" -> ALL
            "ONE" -> ONE
            else -> OFF
        }
    }
}

enum class MusicSyncAction(val wireValue: String) {
    PLAY("play"),
    PAUSE("pause"),
    SEEK("seek"),
    NEXT("next"),
    PREVIOUS("previous"),
    CHANGE_SONG("change_song"),
    SYNC_REQUEST("sync_request"),
    SYNC_STATE("sync_state"),
    HEARTBEAT("heartbeat");

    companion object {
        fun fromWire(raw: String?): MusicSyncAction? = entries.firstOrNull {
            it.wireValue.equals(raw, ignoreCase = true)
        }
    }
}

data class MusicSyncEvent(
    val action: MusicSyncAction,
    val songId: String? = null,
    val positionMs: Long = 0L,
    val isPlaying: Boolean = false,
    val shuffle: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val serverTimestampMs: Long = 0L,
    val senderId: String = "",
    val senderName: String = "Partner",
)

sealed interface MusicDataEvent {
    data object SongsChanged : MusicDataEvent
    data object QueueChanged : MusicDataEvent
}
