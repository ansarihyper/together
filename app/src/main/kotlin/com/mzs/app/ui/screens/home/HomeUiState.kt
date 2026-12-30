package com.mzs.app.ui.screens.home

import com.mzs.app.domain.model.RecentMovie
import com.mzs.app.domain.model.Song

data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val isUnpairedRedirect: Boolean = false,
    val greeting: String = "",
    val currentUserName: String = "",
    val currentUserAvatarUrl: String? = null,
    val partnerName: String = "",
    val partnerAvatarUrl: String? = null,
    val partnerLastSeenLabel: String = "Offline",
    val isPartnerOnline: Boolean = false,
    val roomCode: String = "",
    val daysTogether: Long = 1L,
    val pairedSinceLabel: String? = null,
    val lastMessagePreview: String? = null,
    val unreadChatCount: Int = 0,
    val recentMovies: List<RecentMovie> = emptyList(),
    val recentSongs: List<Song> = emptyList(),
    val isSheetVisible: Boolean = false,
)
