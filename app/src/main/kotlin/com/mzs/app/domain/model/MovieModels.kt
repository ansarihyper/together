package com.mzs.app.domain.model

data class MovieFileInfo(
    val uriString: String,
    val fileName: String,
    val fileSize: Long,
    val durationMs: Long,
)

data class PartnerMovieFile(
    val fileName: String,
    val fileSize: Long,
    val durationMs: Long,
    val selectedBy: String = "",
)

enum class MovieMatchStatus {
    NONE,
    WAITING_FOR_PARTNER,
    MATCHED,
    MISMATCH,
}

data class RecentMovie(
    val uriString: String,
    val fileName: String,
    val fileSize: Long,
    val durationMs: Long,
    val lastPositionMs: Long,
    val lastPlayedAtMs: Long,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

data class WatchSession(
    val id: String,
    val roomId: String,
    val startedBy: String,
    val fileName: String,
    val fileSize: Long,
    val durationMs: Long,
    val startedAt: String,
    val endedAt: String? = null,
)

data class TrackOption(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val languageCode: String?,
    val isSelected: Boolean,
)

enum class MovieAspectRatio(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom"),
    ;

    fun next(): MovieAspectRatio = entries[(ordinal + 1) % entries.size]
}

enum class SubtitleSizeOption(val label: String, val sizeSp: Float) {
    SMALL("Small", 14f),
    MEDIUM("Medium", 18f),
    LARGE("Large", 22f),
    EXTRA_LARGE("XL", 26f),
}

enum class MovieSyncAction {
    PLAY,
    PAUSE,
    SEEK,
    SPEED_CHANGE,
    FILE_SELECTED,
    BUFFERING_STATE,
    REACTION,
    SYNC_REQUEST,
    SYNC_STATE,
    HEARTBEAT,
    JOINED,
}

data class MovieSyncEvent(
    val action: MovieSyncAction,
    val positionMs: Long = 0L,
    val isPlaying: Boolean = false,
    val playbackSpeed: Float = 1f,
    val isBuffering: Boolean = false,
    val fileName: String? = null,
    val fileSize: Long = 0L,
    val durationMs: Long = 0L,
    val emoji: String? = null,
    val serverTimestampMs: Long = 0L,
    val senderId: String = "",
    val senderName: String = "",
)

data class FloatingEmoji(
    val id: String,
    val emoji: String,
    val isMine: Boolean,
    val startXFraction: Float,
)
