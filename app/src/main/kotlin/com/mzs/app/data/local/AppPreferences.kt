package com.mzs.app.data.local

import android.content.Context
import com.mzs.app.domain.model.UserPreferences
import com.mzs.app.domain.model.VideoQualityPreset
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(readAll())
    val state: StateFlow<UserPreferences> = _state.asStateFlow()

    private fun readAll(): UserPreferences = UserPreferences(
        notifyChat = prefs.getBoolean(KEY_NOTIFY_CHAT, true),
        notifyCalls = prefs.getBoolean(KEY_NOTIFY_CALLS, true),
        notifyMedia = prefs.getBoolean(KEY_NOTIFY_MEDIA, true),
        videoQuality = VideoQualityPreset.entries.firstOrNull {
            it.name == prefs.getString(KEY_VIDEO_QUALITY, VideoQualityPreset.AUTO.name)
        } ?: VideoQualityPreset.AUTO,
        autoDuckingEnabled = prefs.getBoolean(KEY_AUTO_DUCKING, true),
        hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
        hasAskedNotificationPermission = prefs.getBoolean(KEY_ASKED_NOTIF_PERM, false),
    )

    fun setNotifyChat(enabled: Boolean) = update(KEY_NOTIFY_CHAT, enabled) { it.copy(notifyChat = enabled) }
    fun setNotifyCalls(enabled: Boolean) = update(KEY_NOTIFY_CALLS, enabled) { it.copy(notifyCalls = enabled) }
    fun setNotifyMedia(enabled: Boolean) = update(KEY_NOTIFY_MEDIA, enabled) { it.copy(notifyMedia = enabled) }
    fun setAutoDuckingEnabled(enabled: Boolean) = update(KEY_AUTO_DUCKING, enabled) { it.copy(autoDuckingEnabled = enabled) }
    fun setHapticsEnabled(enabled: Boolean) = update(KEY_HAPTICS, enabled) { it.copy(hapticsEnabled = enabled) }
    fun markNotificationPermissionAsked() =
        update(KEY_ASKED_NOTIF_PERM, true) { it.copy(hasAskedNotificationPermission = true) }

    fun setVideoQuality(preset: VideoQualityPreset) {
        prefs.edit().putString(KEY_VIDEO_QUALITY, preset.name).apply()
        _state.update { it.copy(videoQuality = preset) }
    }

    private fun update(key: String, value: Boolean, transform: (UserPreferences) -> UserPreferences) {
        prefs.edit().putBoolean(key, value).apply()
        _state.update(transform)
    }

    private companion object {
        const val PREFS_NAME = "mzs_user_preferences"
        const val KEY_NOTIFY_CHAT = "notify_chat"
        const val KEY_NOTIFY_CALLS = "notify_calls"
        const val KEY_NOTIFY_MEDIA = "notify_media"
        const val KEY_VIDEO_QUALITY = "video_quality"
        const val KEY_AUTO_DUCKING = "auto_ducking"
        const val KEY_HAPTICS = "haptics_enabled"
        const val KEY_ASKED_NOTIF_PERM = "asked_notif_perm"
    }
}
