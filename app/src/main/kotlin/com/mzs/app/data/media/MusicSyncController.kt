package com.mzs.app.data.media

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.mzs.app.data.remote.ExtractedAudioMetadata
import com.mzs.app.di.ApplicationScope
import com.mzs.app.domain.model.MusicDataEvent
import com.mzs.app.domain.model.MusicSyncAction
import com.mzs.app.domain.model.MusicSyncEvent
import com.mzs.app.domain.model.QueueItem
import com.mzs.app.domain.model.RepeatModeState
import com.mzs.app.domain.model.Song
import com.mzs.app.domain.repository.MusicRepository
import com.mzs.app.domain.repository.RoomRepository
import com.mzs.app.domain.util.MusicSyncMath
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MusicPlayerState(
    val isLoading: Boolean = false,
    val isOffline: Boolean = false,
    val errorMessage: String? = null,
    val roomId: String = "",
    val currentUserId: String = "",
    val currentUserName: String = "You",
    val currentUserAvatarUrl: String? = null,
    val partnerId: String = "",
    val partnerName: String = "Partner",
    val partnerAvatarUrl: String? = null,
    val isPartnerOnline: Boolean = false,
    val songs: List<Song> = emptyList(),
    val queue: List<QueueItem> = emptyList(),
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val syncChipText: String? = null,
    val isUploading: Boolean = false,
    val uploadProgress: Float = 0f,
    val uploadingTitle: String? = null,
    val uploadError: String? = null,
)

/**
 * Singleton synced music engine backed by Media3 `MediaSessionService` + Supabase Realtime Broadcast.
 * Keeps audio playing and synchronized across tab navigation (Home, Chat, Together, Now Playing).
 */
@Singleton
class MusicSyncController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val roomRepository: RoomRepository,
    private val musicRepository: MusicRepository,
    @ApplicationScope private val appScope: CoroutineScope,
) {
    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private var mediaController: MediaController? = null
    private var controllerConnecting = false

    private data class PendingPlayback(
        val mediaItem: MediaItem,
        val startPositionMs: Long,
        val autoPlay: Boolean,
    )

    @Volatile
    private var pendingPlayback: PendingPlayback? = null

    private var dataJob: Job? = null
    private var syncJob: Job? = null
    private var presenceJob: Job? = null
    private var tickerJob: Job? = null
    private var heartbeatJob: Job? = null
    private var chipDismissJob: Job? = null

    @Volatile
    private var clockOffsetMs: Long = 0L

    @Volatile
    private var initializedRoomId: String? = null

    private fun nowServerMs(): Long = System.currentTimeMillis() + clockOffsetMs

    fun ensureInitialized(forceRefresh: Boolean = false) {
        ensureMediaController()

        appScope.launch {
            if (!forceRefresh && initializedRoomId != null && _state.value.songs.isNotEmpty()) {
                return@launch
            }
            if (!forceRefresh) {
                _state.update { it.copy(isLoading = it.roomId.isBlank(), errorMessage = null) }
            }

            roomRepository.getCurrentRoomMembership()
                .onSuccess { membership ->
                    val partner = membership?.partner
                    if (membership == null || !membership.room.isPaired || partner == null) {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = "Pair with a partner to listen together.",
                            )
                        }
                        return@onSuccess
                    }

                    val roomChanged = initializedRoomId != membership.room.id
                    initializedRoomId = membership.room.id

                    _state.update {
                        it.copy(
                            roomId = membership.room.id,
                            currentUserId = membership.currentUser.id,
                            currentUserName = membership.currentUser.displayName,
                            currentUserAvatarUrl = membership.currentUser.avatarUrl,
                            partnerId = partner.id,
                            partnerName = partner.displayName,
                            partnerAvatarUrl = partner.avatarUrl,
                            isOffline = false,
                            errorMessage = null,
                        )
                    }

                    // Estimate clock offset relative to Supabase server time.
                    clockOffsetMs = musicRepository.fetchServerClockOffsetMs()

                    reloadLibraryAndQueue(membership.room.id)

                    if (roomChanged || dataJob?.isActive != true) {
                        startDataObserver(membership.room.id)
                    }
                    if (roomChanged || syncJob?.isActive != true) {
                        startSyncObserver(membership.room.id, membership.currentUser.id)
                    }
                    if (roomChanged || presenceJob?.isActive != true) {
                        startPresenceObserver(membership.room.id, membership.currentUser.id, partner.id)
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isOffline = true,
                            errorMessage = err.message ?: "Unable to connect to music room.",
                        )
                    }
                }
        }
    }

    fun refreshLibrary() {
        ensureInitialized(forceRefresh = true)
    }

    private fun ensureMediaController() {
        if (mediaController != null || controllerConnecting) return
        controllerConnecting = true
        val token = SessionToken(context, ComponentName(context, MzsPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                controllerConnecting = false
                runCatching { future.get() }
                    .onSuccess { controller ->
                        mediaController = controller
                        attachPlayerListener(controller)
                        pendingPlayback?.let { pending ->
                            pendingPlayback = null
                            controller.setMediaItem(pending.mediaItem, pending.startPositionMs)
                            controller.prepare()
                            if (pending.autoPlay) controller.play() else controller.pause()
                        }
                        startPositionTicker()
                        startHeartbeatLoop()
                    }
                    .onFailure { err ->
                        Log.e(TAG, "Failed connecting to MzsPlaybackService", err)
                    }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    private fun attachPlayerListener(controller: MediaController) {
        controller.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _state.update {
                        it.copy(
                            isPlaying = isPlaying,
                            durationMs = controller.duration.coerceAtLeast(it.currentSong?.durationMs ?: 0L),
                        )
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    _state.update {
                        it.copy(
                            isBuffering = playbackState == Player.STATE_BUFFERING,
                            durationMs = controller.duration.coerceAtLeast(it.currentSong?.durationMs ?: 0L),
                        )
                    }
                    if (playbackState == Player.STATE_ENDED) {
                        handleTrackEnded()
                    }
                }
            },
        )
    }

    private suspend fun reloadLibraryAndQueue(roomId: String) {
        val songsResult = musicRepository.getSongs(roomId)
        val queueResult = musicRepository.getQueue(roomId)

        songsResult.onSuccess { songs ->
            val queue = queueResult.getOrDefault(emptyList())
            _state.update { current ->
                val refreshedCurrent = current.currentSong?.let { cur ->
                    songs.firstOrNull { it.id == cur.id } ?: cur
                }
                current.copy(
                    isLoading = false,
                    songs = songs,
                    queue = queue,
                    currentSong = refreshedCurrent,
                    isOffline = false,
                    errorMessage = null,
                )
            }
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isLoading = false,
                    isOffline = true,
                    errorMessage = if (it.songs.isEmpty()) err.message ?: "Failed to load songs." else null,
                )
            }
        }
    }

    private fun startDataObserver(roomId: String) {
        dataJob?.cancel()
        dataJob = appScope.launch {
            musicRepository.observeMusicDataEvents(roomId)
                .catch { _state.update { s -> s.copy(isOffline = true) } }
                .collect { event ->
                    when (event) {
                        MusicDataEvent.SongsChanged,
                        MusicDataEvent.QueueChanged,
                        -> reloadLibraryAndQueue(roomId)
                    }
                }
        }
    }

    private fun startSyncObserver(roomId: String, currentUserId: String) {
        syncJob?.cancel()
        syncJob = appScope.launch {
            launch {
                // Late join / reconnect catch-up request
                delay(700L)
                requestSyncState()
            }
            musicRepository.observeSyncEvents(roomId, currentUserId)
                .catch { _state.update { s -> s.copy(isOffline = true) } }
                .collect { event ->
                    _state.update { it.copy(isOffline = false) }
                    handleRemoteSyncEvent(event)
                }
        }
    }

    private fun startPresenceObserver(roomId: String, currentUserId: String, partnerId: String) {
        presenceJob?.cancel()
        presenceJob = appScope.launch {
            roomRepository.observePartnerPresence(roomId, currentUserId, partnerId)
                .catch { _state.update { s -> s.copy(isPartnerOnline = false) } }
                .collect { online ->
                    _state.update { it.copy(isPartnerOnline = online) }
                }
        }
    }

    private fun startPositionTicker() {
        tickerJob?.cancel()
        tickerJob = appScope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                val controller = mediaController
                if (controller != null && _state.value.currentSong != null) {
                    _state.update {
                        it.copy(
                            positionMs = controller.currentPosition.coerceAtLeast(0L),
                            durationMs = controller.duration.coerceAtLeast(it.currentSong?.durationMs ?: 0L),
                        )
                    }
                }
                delay(250L)
            }
        }
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = appScope.launch {
            while (isActive) {
                delay(HEARTBEAT_INTERVAL_MS)
                val snapshot = _state.value
                if (snapshot.isPlaying && snapshot.currentSong != null && snapshot.roomId.isNotBlank()) {
                    val pos = withContext(Dispatchers.Main.immediate) {
                        mediaController?.currentPosition?.coerceAtLeast(0L) ?: snapshot.positionMs
                    }
                    musicRepository.broadcastSyncEvent(
                        roomId = snapshot.roomId,
                        event = MusicSyncEvent(
                            action = MusicSyncAction.HEARTBEAT,
                            songId = snapshot.currentSong.id,
                            positionMs = pos,
                            isPlaying = true,
                            shuffle = snapshot.shuffleEnabled,
                            repeatMode = snapshot.repeatMode,
                            serverTimestampMs = nowServerMs(),
                            senderId = snapshot.currentUserId,
                            senderName = snapshot.currentUserName,
                        ),
                    )
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // User playback controls (symmetric — either partner can control)
    // -----------------------------------------------------------------------

    fun playSong(song: Song, broadcastAction: MusicSyncAction = MusicSyncAction.CHANGE_SONG) {
        ensureMediaController()
        val state = _state.value
        appScope.launch {
            loadAndPlayLocal(song, startPositionMs = 0L, autoPlay = true)
            emitSync(
                action = broadcastAction,
                songId = song.id,
                positionMs = 0L,
                isPlaying = true,
                shuffle = state.shuffleEnabled,
                repeatMode = state.repeatMode,
            )
        }
    }

    fun togglePlayPause() {
        ensureMediaController()
        val state = _state.value
        val song = state.currentSong ?: state.queue.firstOrNull()?.song ?: state.songs.firstOrNull() ?: return
        if (state.currentSong == null) {
            playSong(song)
            return
        }

        appScope.launch(Dispatchers.Main.immediate) {
            val controller = mediaController ?: return@launch
            val currentPos = controller.currentPosition.coerceAtLeast(0L)
            if (controller.isPlaying) {
                controller.pause()
                emitSync(MusicSyncAction.PAUSE, song.id, currentPos, isPlaying = false)
            } else {
                controller.play()
                emitSync(MusicSyncAction.PLAY, song.id, currentPos, isPlaying = true)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val state = _state.value
        val song = state.currentSong ?: return
        val clamped = if (state.durationMs > 0L) positionMs.coerceIn(0L, state.durationMs) else positionMs.coerceAtLeast(0L)
        appScope.launch(Dispatchers.Main.immediate) {
            mediaController?.seekTo(clamped)
            _state.update { it.copy(positionMs = clamped) }
            emitSync(MusicSyncAction.SEEK, song.id, clamped, isPlaying = state.isPlaying)
        }
    }

    fun skipNext() {
        val nextSong = resolveNextSong() ?: return
        playSong(nextSong, broadcastAction = MusicSyncAction.NEXT)
    }

    fun skipPrevious() {
        val state = _state.value
        if (state.positionMs > 4_000L && state.currentSong != null) {
            seekTo(0L)
            return
        }
        val prevSong = resolvePreviousSong() ?: return
        playSong(prevSong, broadcastAction = MusicSyncAction.PREVIOUS)
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _state.update { it.copy(repeatMode = it.repeatMode.next()) }
    }

    private fun handleTrackEnded() {
        val state = _state.value
        val current = state.currentSong ?: return
        when (state.repeatMode) {
            RepeatModeState.ONE -> playSong(current, broadcastAction = MusicSyncAction.SEEK)
            RepeatModeState.ALL -> {
                val next = resolveNextSong(wrapAround = true) ?: return
                playSong(next, broadcastAction = MusicSyncAction.NEXT)
            }
            RepeatModeState.OFF -> {
                val next = resolveNextSong(wrapAround = false)
                if (next != null) {
                    playSong(next, broadcastAction = MusicSyncAction.NEXT)
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // Library & Queue mutations
    // -----------------------------------------------------------------------

    fun uploadSong(metadata: ExtractedAudioMetadata) {
        val state = _state.value
        if (state.roomId.isBlank() || state.currentUserId.isBlank() || state.isUploading) return

        appScope.launch {
            _state.update {
                it.copy(
                    isUploading = true,
                    uploadProgress = 0.05f,
                    uploadingTitle = metadata.title,
                    uploadError = null,
                )
            }
            musicRepository.uploadSong(
                roomId = state.roomId,
                uploaderId = state.currentUserId,
                title = metadata.title,
                artist = metadata.artist,
                audioBytes = metadata.audioBytes,
                audioExtension = metadata.audioExtension,
                audioContentType = metadata.audioContentType,
                coverBytes = metadata.coverBytes,
                durationMs = metadata.durationMs,
                onProgress = { progress ->
                    _state.update { it.copy(uploadProgress = progress) }
                },
            ).onSuccess { song ->
                _state.update {
                    it.copy(
                        isUploading = false,
                        uploadProgress = 0f,
                        uploadingTitle = null,
                        songs = listOf(song) + it.songs.filterNot { existing -> existing.id == song.id },
                    )
                }
                showChip("Uploaded ${song.title}")
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isUploading = false,
                        uploadProgress = 0f,
                        uploadingTitle = null,
                        uploadError = err.message ?: "Upload failed.",
                    )
                }
            }
        }
    }

    fun reportUploadError(message: String) {
        _state.update { it.copy(uploadError = message) }
    }

    fun clearUploadError() {
        _state.update { it.copy(uploadError = null) }
    }

    fun deleteSong(song: Song) {
        appScope.launch {
            musicRepository.deleteSong(song)
                .onSuccess {
                    _state.update { s ->
                        s.copy(
                            songs = s.songs.filterNot { it.id == song.id },
                            queue = s.queue.filterNot { it.songId == song.id },
                        )
                    }
                }
        }
    }

    fun addToQueue(song: Song) {
        val state = _state.value
        if (state.roomId.isBlank() || state.currentUserId.isBlank()) return
        val nextPosition = (state.queue.maxOfOrNull { it.position } ?: -1) + 1
        appScope.launch {
            musicRepository.addToQueue(
                roomId = state.roomId,
                songId = song.id,
                addedBy = state.currentUserId,
                position = nextPosition,
            ).onSuccess { item ->
                _state.update { s ->
                    s.copy(queue = s.queue + item.copy(song = song))
                }
                showChip("Added to queue")
            }
        }
    }

    fun removeFromQueue(queueItemId: String) {
        val previous = _state.value.queue
        _state.update { it.copy(queue = it.queue.filterNot { q -> q.id == queueItemId }) }
        appScope.launch {
            musicRepository.removeFromQueue(queueItemId)
                .onFailure {
                    _state.update { it.copy(queue = previous) }
                }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val state = _state.value
        val current = state.queue
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val mutable = current.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        val reindexed = mutable.mapIndexed { idx, item -> item.copy(position = idx) }
        _state.update { it.copy(queue = reindexed) }

        appScope.launch {
            musicRepository.reorderQueue(state.roomId, reindexed.map { it.id })
                .onFailure {
                    _state.update { it.copy(queue = current) }
                }
        }
    }

    // -----------------------------------------------------------------------
    // Remote sync handling
    // -----------------------------------------------------------------------

    private suspend fun handleRemoteSyncEvent(event: MusicSyncEvent) {
        val state = _state.value
        when (event.action) {
            MusicSyncAction.SYNC_REQUEST -> {
                val activeSong = state.currentSong ?: return
                val pos = withContext(Dispatchers.Main.immediate) {
                    mediaController?.currentPosition?.coerceAtLeast(0L) ?: state.positionMs
                }
                emitSync(
                    action = MusicSyncAction.SYNC_STATE,
                    songId = activeSong.id,
                    positionMs = pos,
                    isPlaying = state.isPlaying,
                    shuffle = state.shuffleEnabled,
                    repeatMode = state.repeatMode,
                )
            }

            MusicSyncAction.HEARTBEAT -> {
                val activeSong = state.currentSong ?: return
                if (activeSong.id != event.songId || !event.isPlaying) return
                val targetPos = MusicSyncMath.compensatedPositionMs(
                    basePositionMs = event.positionMs,
                    eventServerTimestampMs = event.serverTimestampMs,
                    nowServerTimestampMs = nowServerMs(),
                    isPlaying = true,
                    durationMs = activeSong.durationMs,
                )
                withContext(Dispatchers.Main.immediate) {
                    val controller = mediaController ?: return@withContext
                    val localPos = controller.currentPosition.coerceAtLeast(0L)
                    if (MusicSyncMath.shouldCorrectDrift(localPos, targetPos)) {
                        controller.seekTo(targetPos)
                        if (kotlin.math.abs(localPos - targetPos) > MusicSyncMath.VISIBLE_SYNC_CHIP_THRESHOLD_MS) {
                            showChip("Syncing...")
                        }
                    }
                    if (!controller.isPlaying) {
                        controller.play()
                    }
                }
            }

            MusicSyncAction.PAUSE -> {
                val targetPos = MusicSyncMath.compensatedPositionMs(
                    basePositionMs = event.positionMs,
                    eventServerTimestampMs = event.serverTimestampMs,
                    nowServerTimestampMs = nowServerMs(),
                    isPlaying = false,
                    durationMs = state.durationMs,
                )
                withContext(Dispatchers.Main.immediate) {
                    mediaController?.seekTo(targetPos)
                    mediaController?.pause()
                }
                showChip("Partner paused")
            }

            MusicSyncAction.PLAY -> {
                val song = findOrReloadSong(event.songId) ?: return
                val targetPos = MusicSyncMath.compensatedPositionMs(
                    basePositionMs = event.positionMs,
                    eventServerTimestampMs = event.serverTimestampMs,
                    nowServerTimestampMs = nowServerMs(),
                    isPlaying = true,
                    durationMs = song.durationMs,
                )
                if (_state.value.currentSong?.id != song.id) {
                    loadAndPlayLocal(song, startPositionMs = targetPos, autoPlay = true)
                } else {
                    withContext(Dispatchers.Main.immediate) {
                        val controller = mediaController ?: return@withContext
                        if (MusicSyncMath.shouldCorrectDrift(controller.currentPosition, targetPos)) {
                            controller.seekTo(targetPos)
                        }
                        controller.play()
                    }
                }
                showChip("Partner resumed")
            }

            MusicSyncAction.SEEK -> {
                val song = findOrReloadSong(event.songId) ?: state.currentSong ?: return
                val targetPos = MusicSyncMath.compensatedPositionMs(
                    basePositionMs = event.positionMs,
                    eventServerTimestampMs = event.serverTimestampMs,
                    nowServerTimestampMs = nowServerMs(),
                    isPlaying = event.isPlaying,
                    durationMs = song.durationMs,
                )
                withContext(Dispatchers.Main.immediate) {
                    mediaController?.seekTo(targetPos)
                }
                showChip("Syncing...")
            }

            MusicSyncAction.CHANGE_SONG,
            MusicSyncAction.NEXT,
            MusicSyncAction.PREVIOUS,
            -> {
                val song = findOrReloadSong(event.songId) ?: return
                val targetPos = MusicSyncMath.compensatedPositionMs(
                    basePositionMs = event.positionMs,
                    eventServerTimestampMs = event.serverTimestampMs,
                    nowServerTimestampMs = nowServerMs(),
                    isPlaying = event.isPlaying,
                    durationMs = song.durationMs,
                )
                loadAndPlayLocal(song, startPositionMs = targetPos, autoPlay = event.isPlaying)
                showChip("Partner changed the song")
            }

            MusicSyncAction.SYNC_STATE -> {
                val song = findOrReloadSong(event.songId) ?: return
                val targetPos = MusicSyncMath.compensatedPositionMs(
                    basePositionMs = event.positionMs,
                    eventServerTimestampMs = event.serverTimestampMs,
                    nowServerTimestampMs = nowServerMs(),
                    isPlaying = event.isPlaying,
                    durationMs = song.durationMs,
                )
                _state.update {
                    it.copy(
                        shuffleEnabled = event.shuffle,
                        repeatMode = event.repeatMode,
                    )
                }
                loadAndPlayLocal(song, startPositionMs = targetPos, autoPlay = event.isPlaying)
                showChip("Syncing...")
            }
        }
    }

    private suspend fun findOrReloadSong(songId: String?): Song? {
        if (songId.isNullOrBlank()) return null
        val state = _state.value
        val existing = state.songs.firstOrNull { it.id == songId }
            ?: state.queue.firstOrNull { it.songId == songId }?.song
        if (existing != null) return existing
        if (state.roomId.isNotBlank()) {
            reloadLibraryAndQueue(state.roomId)
            return _state.value.songs.firstOrNull { it.id == songId }
        }
        return null
    }

    private suspend fun loadAndPlayLocal(song: Song, startPositionMs: Long, autoPlay: Boolean) {
        ensureMediaController()
        val resolvedAudioUrl = song.audioUrl ?: musicRepository.resolveMediaUrl(song.audioPath) ?: return
        val resolvedCoverUrl = song.coverUrl ?: song.coverPath?.let { musicRepository.resolveMediaUrl(it) }
        val playableSong = song.copy(audioUrl = resolvedAudioUrl, coverUrl = resolvedCoverUrl)

        _state.update {
            it.copy(
                currentSong = playableSong,
                durationMs = playableSong.durationMs,
                positionMs = startPositionMs,
            )
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(playableSong.title)
            .setArtist(playableSong.artist)
            .apply {
                resolvedCoverUrl?.let { setArtworkUri(Uri.parse(it)) }
            }
            .build()

        // Use stable song.id as custom cache key so signed URL refreshes always hit SimpleCache.
        val mediaItem = MediaItem.Builder()
            .setMediaId(playableSong.id)
            .setCustomCacheKey(playableSong.id)
            .setUri(resolvedAudioUrl)
            .setMediaMetadata(metadata)
            .build()

        withContext(Dispatchers.Main.immediate) {
            val controller = mediaController
            if (controller == null) {
                pendingPlayback = PendingPlayback(mediaItem, startPositionMs, autoPlay)
                return@withContext
            }
            pendingPlayback = null
            controller.setMediaItem(mediaItem, startPositionMs)
            controller.prepare()
            if (autoPlay) controller.play() else controller.pause()
        }
    }

    private suspend fun requestSyncState() {
        val state = _state.value
        if (state.roomId.isBlank() || state.currentUserId.isBlank()) return
        musicRepository.broadcastSyncEvent(
            roomId = state.roomId,
            event = MusicSyncEvent(
                action = MusicSyncAction.SYNC_REQUEST,
                serverTimestampMs = nowServerMs(),
                senderId = state.currentUserId,
                senderName = state.currentUserName,
            ),
        )
    }

    private suspend fun emitSync(
        action: MusicSyncAction,
        songId: String?,
        positionMs: Long,
        isPlaying: Boolean,
        shuffle: Boolean = _state.value.shuffleEnabled,
        repeatMode: RepeatModeState = _state.value.repeatMode,
    ) {
        val state = _state.value
        if (state.roomId.isBlank() || state.currentUserId.isBlank()) return
        musicRepository.broadcastSyncEvent(
            roomId = state.roomId,
            event = MusicSyncEvent(
                action = action,
                songId = songId,
                positionMs = positionMs,
                isPlaying = isPlaying,
                shuffle = shuffle,
                repeatMode = repeatMode,
                serverTimestampMs = nowServerMs(),
                senderId = state.currentUserId,
                senderName = state.currentUserName,
            ),
        )
    }

    private fun resolveNextSong(wrapAround: Boolean = true): Song? {
        val state = _state.value
        val ordered = effectivePlaylist(state)
        if (ordered.isEmpty()) return null
        val curId = state.currentSong?.id ?: return ordered.first()
        if (state.shuffleEnabled && ordered.size > 1) {
            return ordered.filterNot { it.id == curId }.random()
        }
        val idx = ordered.indexOfFirst { it.id == curId }
        return when {
            idx < 0 -> ordered.first()
            idx + 1 < ordered.size -> ordered[idx + 1]
            wrapAround -> ordered.first()
            else -> null
        }
    }

    private fun resolvePreviousSong(): Song? {
        val state = _state.value
        val ordered = effectivePlaylist(state)
        if (ordered.isEmpty()) return null
        val curId = state.currentSong?.id ?: return ordered.first()
        val idx = ordered.indexOfFirst { it.id == curId }
        return when {
            idx < 0 -> ordered.first()
            idx - 1 >= 0 -> ordered[idx - 1]
            else -> ordered.last()
        }
    }

    private fun effectivePlaylist(state: MusicPlayerState): List<Song> {
        val queued = state.queue.mapNotNull { it.song }
        return if (queued.isNotEmpty()) queued else state.songs
    }

    private fun showChip(text: String) {
        chipDismissJob?.cancel()
        _state.update { it.copy(syncChipText = text) }
        chipDismissJob = appScope.launch {
            delay(CHIP_DURATION_MS)
            _state.update { it.copy(syncChipText = null) }
        }
    }

    private companion object {
        const val TAG = "MusicSyncController"
        const val HEARTBEAT_INTERVAL_MS = 2_500L
        const val CHIP_DURATION_MS = 2_600L
    }
}
