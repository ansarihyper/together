package com.mzs.app.ui.screens.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mzs.app.data.remote.ForegroundScreenTracker
import com.mzs.app.domain.repository.ChatRepository
import com.mzs.app.domain.repository.RoomRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class MainViewModel @Inject constructor(
    private val roomRepository: RoomRepository,
    private val chatRepository: ChatRepository,
    private val foregroundScreenTracker: ForegroundScreenTracker,
) : ViewModel() {

    private val _chatUnreadCount = MutableStateFlow(0)
    val chatUnreadCount: StateFlow<Int> = _chatUnreadCount.asStateFlow()

    val pendingNotificationRoute: StateFlow<String?> = foregroundScreenTracker.pendingRoute

    init {
        refreshUnreadCount()
    }

    fun setActiveScreen(screen: String) {
        foregroundScreenTracker.setActiveScreen(screen)
    }

    fun consumePendingNotificationRoute() {
        foregroundScreenTracker.consumePendingRoute()
    }

    fun refreshUnreadCount() {
        viewModelScope.launch {
            val membership = roomRepository.getCurrentRoomMembership().getOrNull() ?: return@launch
            if (!membership.room.isPaired) {
                _chatUnreadCount.value = 0
                return@launch
            }
            val summary = chatRepository
                .getChatSummary(membership.room.id, membership.currentUser.id)
                .getOrNull()
            _chatUnreadCount.value = summary?.unreadCount ?: 0
        }
    }

    fun clearUnreadBadge() {
        _chatUnreadCount.value = 0
    }
}
