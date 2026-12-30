package com.mzs.app.domain.model

enum class PushType(val wireValue: String) {
    CHAT_MESSAGE("chat_message"),
    INCOMING_CALL("incoming_call"),
    MISSED_CALL("missed_call"),
    WATCH_STARTED("watch_started"),
    SONG_STARTED("song_started"),
    ;

    companion object {
        fun fromWire(value: String?): PushType? =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) }
    }
}

data class PushPayload(
    val type: PushType,
    val roomId: String = "",
    val title: String = "MZS",
    val body: String = "",
    val senderName: String = "Partner",
    val messageId: String = "",
    val callSessionId: String = "",
    val callType: String = "video",
)

enum class VideoQualityPreset(val label: String, val description: String) {
    AUTO("Auto", "Adapts to network speed"),
    HD_720("720p HD", "Crisp video on Wi-Fi"),
    SD_480("480p Saver", "Lower data & battery"),
}

data class UserPreferences(
    val notifyChat: Boolean = true,
    val notifyCalls: Boolean = true,
    val notifyMedia: Boolean = true,
    val videoQuality: VideoQualityPreset = VideoQualityPreset.AUTO,
    val autoDuckingEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val hasAskedNotificationPermission: Boolean = false,
)
