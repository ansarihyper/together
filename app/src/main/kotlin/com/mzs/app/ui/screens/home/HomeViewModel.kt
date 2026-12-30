package com.mzs.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mzs.app.data.media.MovieSyncController
import com.mzs.app.data.media.MusicSyncController
import com.mzs.app.domain.model.MovieFileInfo
import com.mzs.app.domain.model.RecentMovie
import com.mzs.app.domain.model.Song
import com.mzs.app.domain.repository.ChatRepository
import com.mzs.app.domain.repository.LocalMovieRepository
import com.mzs.app.domain.repository.ProfileRepository
import com.mzs.app.domain.repository.RoomRepository
import com.mzs.app.domain.util.TimeFormatUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val roomRepository: RoomRepository,
    private val profileRepository: ProfileRepository,
    private val chatRepository: ChatRepository,
    private val musicSyncController: MusicSyncController,
    private val movieSyncController: MovieSyncController,
    private val localMovieRepository: LocalMovieRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var presenceJob: Job? = null
    private var roomUpdatesJob: Job? = null

    init {
        loadHome(isRefresh = false, silent = false)
        viewModelScope.launch {
            localMovieRepository.getRecentMovies()
            localMovieRepository.observeRecentMovies()
                .map { it.take(MAX_RECENT_MOVIES) }
                .distinctUntilChanged()
                .collect { movies ->
                    _uiState.update { it.copy(recentMovies = movies) }
                }
        }
        viewModelScope.launch {
            musicSyncController.state
                .map { it.songs.take(MAX_RECENT_SONGS) }
                .distinctUntilChanged()
                .collect { songs ->
                    _uiState.update { it.copy(recentSongs = songs) }
                }
        }
    }

    fun refresh() {
        loadHome(isRefresh = true, silent = false)
    }

    fun refreshSilently() {
        if (_uiState.value.isLoading || _uiState.value.isRefreshing) return
        loadHome(isRefresh = false, silent = true)
    }

    fun retry() {
        loadHome(isRefresh = false, silent = false)
    }

    private fun loadHome(isRefresh: Boolean, silent: Boolean) {
        viewModelScope.launch {
            if (!silent) {
                _uiState.update {
                    it.copy(
                        isLoading = !isRefresh && it.currentUserName.isBlank(),
                        isRefreshing = isRefresh,
                        errorMessage = null,
                    )
                }
            }

            // Best-effort heartbeat so partner sees accurate "Last seen" when offline.
            profileRepository.touchLastSeen()

            roomRepository.getCurrentRoomMembership()
                .onSuccess { membership ->
                    val partner = membership?.partner
                    if (membership == null || !membership.room.isPaired || partner == null) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                isUnpairedRedirect = true,
                            )
                        }
                        return@onSuccess
                    }

                    val hour = LocalTime.now().hour
                    val greeting = TimeFormatUtils.greetingForHour(hour, membership.currentUser.displayName)
                    val days = TimeFormatUtils.daysTogether(membership.room.createdAt)
                    val since = TimeFormatUtils.formatPairedSince(membership.room.createdAt)
                    val lastSeen = TimeFormatUtils.formatLastSeen(partner.lastSeen)
                    val chatSummary = chatRepository
                        .getChatSummary(membership.room.id, membership.currentUser.id)
                        .getOrNull()

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                            greeting = greeting,
                            currentUserName = membership.currentUser.displayName,
                            currentUserAvatarUrl = membership.currentUser.avatarUrl,
                            partnerName = partner.displayName,
                            partnerAvatarUrl = partner.avatarUrl,
                            partnerLastSeenLabel = lastSeen,
                            roomCode = membership.room.code,
                            daysTogether = days,
                            pairedSinceLabel = since,
                            lastMessagePreview = chatSummary?.lastMessagePreview,
                            unreadChatCount = chatSummary?.unreadCount ?: 0,
                        )
                    }

                    if (presenceJob?.isActive != true || isRefresh) {
                        startPresence(
                            roomId = membership.room.id,
                            currentUserId = membership.currentUser.id,
                            partnerId = partner.id,
                        )
                    }
                    if (roomUpdatesJob?.isActive != true || isRefresh) {
                        startRoomUpdates(membership.room.id)
                    }
                    musicSyncController.ensureInitialized()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = if (it.currentUserName.isBlank()) {
                                err.message ?: "Unable to load your room."
                            } else {
                                null
                            },
                        )
                    }
                }
        }
    }

    fun playSong(song: Song) {
        musicSyncController.playSong(song)
    }

    fun resumeMovie(movie: RecentMovie) {
        movieSyncController.ensureInitialized()
        movieSyncController.selectLocalMovie(
            file = MovieFileInfo(
                uriString = movie.uriString,
                fileName = movie.fileName,
                fileSize = movie.fileSize,
                durationMs = movie.durationMs,
            ),
            resumeFromMs = movie.lastPositionMs,
        )
    }

    fun setSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(isSheetVisible = visible) }
    }

    fun onUnpairedHandled() {
        _uiState.update { it.copy(isUnpairedRedirect = false) }
    }

    private fun startPresence(
        roomId: String,
        currentUserId: String,
        partnerId: String,
    ) {
        presenceJob?.cancel()
        presenceJob = viewModelScope.launch {
            roomRepository.observePartnerPresence(
                roomId = roomId,
                currentUserId = currentUserId,
                partnerId = partnerId,
            )
                .catch { _uiState.update { state -> state.copy(isPartnerOnline = false) } }
                .collect { online ->
                    _uiState.update { it.copy(isPartnerOnline = online) }
                }
        }
    }

    private fun startRoomUpdates(roomId: String) {
        roomUpdatesJob?.cancel()
        roomUpdatesJob = viewModelScope.launch {
            roomRepository.observeRoomUpdates(roomId)
                .catch { /* Keep current view; pull-to-refresh available */ }
                .collect { updated ->
                    if (updated == null || !updated.isPaired) {
                        _uiState.update { it.copy(isUnpairedRedirect = true) }
                    }
                }
        }
    }

    override fun onCleared() {
        presenceJob?.cancel()
        roomUpdatesJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val MAX_RECENT_MOVIES = 8
        const val MAX_RECENT_SONGS = 10
    }
}
