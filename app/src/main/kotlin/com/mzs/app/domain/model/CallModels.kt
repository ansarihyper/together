package com.mzs.app.domain.model

enum class CallType(val wireValue: String) {
    VIDEO("video"),
    VOICE("voice"),
    ;

    companion object {
        fun fromWire(value: String): CallType =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: VIDEO
    }
}

enum class CallStatus(val wireValue: String) {
    RINGING("ringing"),
    ACTIVE("active"),
    ENDED("ended"),
    MISSED("missed"),
    ;

    companion object {
        fun fromWire(value: String): CallStatus =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: ENDED
    }
}

enum class CallPhase {
    IDLE,
    OUTGOING_RINGING,
    INCOMING_RINGING,
    CONNECTING,
    ACTIVE,
    RECONNECTING,
    ENDED,
}

enum class CallQualityLevel(val label: String, val bars: Int) {
    EXCELLENT("HD", 4),
    GOOD("Good", 3),
    POOR("Poor", 1),
    LOST("Lost", 0),
    UNKNOWN("...", 2),
}

enum class PartnerCamSize(val widthDp: Int, val heightDp: Int) {
    SMALL(108, 140),
    MEDIUM(156, 204),
    ;

    fun toggle(): PartnerCamSize = if (this == SMALL) MEDIUM else SMALL
}

data class CallSession(
    val id: String,
    val roomId: String,
    val startedBy: String,
    val type: CallType,
    val status: CallStatus,
    val startedAt: String,
    val endedAt: String? = null,
)

data class CallTokenResponse(
    val token: String,
    val url: String,
    val roomName: String,
)
