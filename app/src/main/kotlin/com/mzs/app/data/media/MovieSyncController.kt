package com.mzs.app.data.media

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.mzs.app.di.ApplicationScope
import com.mzs.app.domain.model.FloatingEmoji
import com.mzs.app.domain.model.MovieAspectRatio
import com.mzs.app.domain.model.MovieFileInfo
import com.mzs.app.domain.model.MovieMatchStatus
import com.mzs.app.domain.model.MovieSyncAction
import com.mzs.app.domain.model.MovieSyncEvent
import com.mzs.app.domain.model.PartnerMovieFile
import com.mzs.app.domain.model.RecentMovie
import com.mzs.app.domain.model.SubtitleSizeOption
import com.mzs.app.domain.model.TrackOption
import com.mzs.app.domain.model.WatchSession
import com.mzs.app.domain.repository.LocalMovieRepository
import com.mzs.app.domain.repository.MovieRepository
import com.mzs.app.domain.repository.RoomRepository
import com.mzs.app.domain.util.MovieSyncMath
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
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

data class MoviePlayerState(
    val isLoading: Boolean = false,
    val isOffline: Boolean = false,
    val errorMessage: String? = null,
    val roomId: String = "",
    val currentUserId: String = "",
    val currentUserName: String = "You",
    val partnerId: String = "",
    val partnerName: String = "Partner",
    val isPartnerOnline: Boolean = false,
    val recentMovies: List<RecentMovie> = emptyList(),
    val activeSession: WatchSession? = null,
    val selectedFile: MovieFileInfo? = null,
    val partnerFile: PartnerMovieFile? = null,
    val matchStatus: MovieMatchStatus = MovieMatchStatus.NONE,
    val showMismatchWarning: Boolean = false,
    val isPlaying: Boolean = false,
    val isLocalBuffering: Boolean = false,
    val isPartnerBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val aspectRatio: MovieAspectRatio = MovieAspectRatio.FIT,
    val subtitleSize: SubtitleSizeOption = SubtitleSizeOption.MEDIUM,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val subtitlesDisabled: Boolean = true,
    val externalSubtitleName: String? = null,
    val syncChipText: String? = null,
    val floatingEmojis: List<FloatingEmoji> = emptyList(),
    val duckingEnabled: Boolean = true,
    val isAudioDucked: Boolean = false,
)

/**
 * Coordinates local SAF ExoPlayer playback, SQLite resume positions, and Supabase Realtime
 * Broadcast sync (drift correction > 400 ms, shared buffering pause, late join catch-up,
 * floating reactions, and file matching).
 */
@OptIn(UnstableApi::class)
@Singleton
class MovieSyncController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val roomRepository: RoomRepository,
    private val movieRepository: MovieRepository,
    private val localMovieRepository: LocalMovieRepository,
    @ApplicationScope private val appScope: CoroutineScope,
) {
    private val _state = MutableStateFlow(MoviePlayerState())
    val state: StateFlow<MoviePlayerState> = _state.asStateFlow()

    @Volatile
    var exoPlayer: ExoPlayer? = null
        private set

    private var syncJob: Job? = null
    private var sessionJob: Job? = null
    private var presenceJob: Job? = null
    private var tickerJob: Job? = null
    private var heartbeatJob: Job? = null
    private var positionSaveJob: Job? = null
    private var chipDismissJob: Job? = null
    private var recentCollectJob: Job? = null

    @Volatile
    private var clockOffsetMs: Long = 0L

    @Volatile
    private var initializedRoomId: String? = null

    @Volatile
    private var hasRenderedFirstReady = false

    @Volatile
    private var pausedForPartnerBuffer = false

    @Volatile
    private var externalSubtitleUri: Uri? = null

    @Volatile
    private var suppressLocalBroadcast = false

    private fun nowServerMs(): Long = System.currentTimeMillis() + clockOffsetMs

    fun ensureInitialized(forceRefresh: Boolean = false) {
        if (recentCollectJob?.isActive != true) {
            recentCollectJob = appScope.launch {
                localMovieRepository.getRecentMovies()
                localMovieRepository.observeRecentMovies().collect { movies ->
                    _state.update { it.copy(recentMovies = movies) }
                }
            }
        }

        appScope.launch {
            if (!forceRefresh && initializedRoomId != null && _state.value.roomId.isNotBlank()) {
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
                                errorMessage = "Pair with a partner to watch movies together.",
                            )
                        }
                        return@onSuccess
                    }

                    val roomChanged = initializedRoomId != membership.room.id
                    initializedRoomId = membership.room.id

                    _state.update {
                        it.copy(
                            isLoading = false,
                            isOffline = false,
                            errorMessage = null,
                            roomId = membership.room.id,
                            currentUserId = membership.currentUser.id,
                            currentUserName = membership.currentUser.displayName,
                            partnerId = partner.id,
                            partnerName = partner.displayName,
                        )
                    }

                    clockOffsetMs = movieRepository.fetchServerClockOffsetMs()

                    val latestSession = movieRepository.getLatestActiveSession(membership.room.id).getOrNull()
                    if (latestSession != null) {
                        applyActiveSession(latestSession)
                    }

                    if (roomChanged || syncJob?.isActive != true) {
                        startSyncObserver(membership.room.id, membership.currentUser.id)
                    }
                    if (roomChanged || sessionJob?.isActive != true) {
                        startSessionObserver(membership.room.id)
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
                            errorMessage = err.message ?: "Unable to connect to movie room.",
                        )
                    }
                }
        }
    }

    fun selectLocalMovie(file: MovieFileInfo, resumeFromMs: Long? = null) {
        val existingRecent = _state.value.recentMovies.firstOrNull { it.uriString == file.uriString }
        val startPos = resumeFromMs ?: existingRecent?.lastPositionMs?.takeIf {
            file.durationMs <= 0L || it < file.durationMs - 15_000L
        } ?: 0L

        externalSubtitleUri = null
        val partner = _state.value.partnerFile
        val matchStatus = if (partner != null) {
            MovieSyncMath.compareMovieFiles(
                localSizeBytes = file.fileSize,
                localDurationMs = file.durationMs,
                partnerSizeBytes = partner.fileSize,
                partnerDurationMs = partner.durationMs,
            )
        } else {
            MovieMatchStatus.WAITING_FOR_PARTNER
        }

        _state.update {
            it.copy(
                selectedFile = file,
                positionMs = startPos,
                durationMs = file.durationMs,
                matchStatus = matchStatus,
                showMismatchWarning = matchStatus == MovieMatchStatus.MISMATCH,
                externalSubtitleName = null,
                errorMessage = null,
                syncChipText = if (matchStatus == MovieMatchStatus.WAITING_FOR_PARTNER) {
                    "Waiting for partner to pick the file"
                } else {
                    null
                },
            )
        }

        appScope.launch {
            localMovieRepository.upsertRecentMovie(
                RecentMovie(
                    uriString = file.uriString,
                    fileName = file.fileName,
                    fileSize = file.fileSize,
                    durationMs = file.durationMs,
                    lastPositionMs = startPos,
                    lastPlayedAtMs = System.currentTimeMillis(),
                ),
            )
            prepareExoPlayer(file, startPos, autoPlay = matchStatus != MovieMatchStatus.MISMATCH)

            val roomId = _state.value.roomId
            val userId = _state.value.currentUserId
            if (roomId.isNotBlank() && userId.isNotBlank()) {
                if (partner == null) {
                    movieRepository.startWatchSession(
                        roomId = roomId,
                        startedBy = userId,
                        fileName = file.fileName,
                        fileSize = file.fileSize,
                        durationMs = file.durationMs,
                    ).onSuccess { session ->
                        _state.update { it.copy(activeSession = session) }
                    }
                }
                emitSync(
                    action = MovieSyncAction.FILE_SELECTED,
                    positionMs = startPos,
                    isPlaying = matchStatus != MovieMatchStatus.MISMATCH,
                    fileName = file.fileName,
                    fileSize = file.fileSize,
                    durationMs = file.durationMs,
                )
            }
        }
    }

    fun dismissMismatchAndContinue() {
        _state.update { it.copy(showMismatchWarning = false) }
        appScope.launch(Dispatchers.Main.immediate) {
            exoPlayer?.play()
            emitSync(
                action = MovieSyncAction.PLAY,
                positionMs = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _state.value.positionMs,
                isPlaying = true,
            )
        }
    }

    fun dismissMismatchWarningOnly() {
        _state.update { it.copy(showMismatchWarning = false) }
    }

    fun ensurePlayerAttachedToCurrentFile() {
        val file = _state.value.selectedFile ?: return
        appScope.launch(Dispatchers.Main.immediate) {
            if (exoPlayer == null) {
                prepareExoPlayer(file, _state.value.positionMs, autoPlay = false)
            }
        }
    }

    fun onPlayerScreenResumed() {
        ensureInitialized()
        appScope.launch {
            requestSyncState()
        }
    }

    fun onPlayerScreenExited() {
        appScope.launch(Dispatchers.Main.immediate) {
            saveCurrentPositionNow()
            exoPlayer?.pause()
            _state.update { it.copy(isPlaying = false, isLocalBuffering = false) }
            tickerJob?.cancel()
            heartbeatJob?.cancel()
            positionSaveJob?.cancel()
        }
    }

    fun releasePlayer() {
        appScope.launch(Dispatchers.Main.immediate) {
            saveCurrentPositionNow()
            tickerJob?.cancel()
            heartbeatJob?.cancel()
            positionSaveJob?.cancel()
            exoPlayer?.release()
            exoPlayer = null
            hasRenderedFirstReady = false
            pausedForPartnerBuffer = false
        }
    }

    // -----------------------------------------------------------------------
    // Playback controls (symmetric — either partner can control)
    // -----------------------------------------------------------------------

    fun togglePlayPause() {
        appScope.launch(Dispatchers.Main.immediate) {
            val player = exoPlayer ?: return@launch
            val pos = player.currentPosition.coerceAtLeast(0L)
            if (player.isPlaying) {
                pausedForPartnerBuffer = false
                suppressLocalBroadcast = true
                player.pause()
                suppressLocalBroadcast = false
                emitSync(MovieSyncAction.PAUSE, pos, isPlaying = false)
            } else {
                pausedForPartnerBuffer = false
                suppressLocalBroadcast = true
                player.play()
                suppressLocalBroadcast = false
                emitSync(MovieSyncAction.PLAY, pos, isPlaying = true)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val duration = _state.value.durationMs
        val clamped = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        appScope.launch(Dispatchers.Main.immediate) {
            exoPlayer?.seekTo(clamped)
            _state.update { it.copy(positionMs = clamped) }
            emitSync(MovieSyncAction.SEEK, clamped, isPlaying = _state.value.isPlaying)
        }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(_state.value.positionMs + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(0.5f, 2.0f)
        appScope.launch(Dispatchers.Main.immediate) {
            exoPlayer?.playbackParameters = PlaybackParameters(safeSpeed)
            _state.update { it.copy(playbackSpeed = safeSpeed) }
            val pos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _state.value.positionMs
            emitSync(
                action = MovieSyncAction.SPEED_CHANGE,
                positionMs = pos,
                isPlaying = _state.value.isPlaying,
                playbackSpeed = safeSpeed,
            )
        }
    }

    fun cycleAspectRatio() {
        _state.update { it.copy(aspectRatio = it.aspectRatio.next()) }
    }

    fun setAspectRatio(ratio: MovieAspectRatio) {
        _state.update { it.copy(aspectRatio = ratio) }
    }

    fun setSubtitleSize(size: SubtitleSizeOption) {
        _state.update { it.copy(subtitleSize = size) }
    }

    fun setDuckingEnabled(enabled: Boolean) {
        _state.update { it.copy(duckingEnabled = enabled) }
        if (!enabled) {
            setAudioDuckingLevel(ducked = false)
        }
    }

    fun setAudioDuckingLevel(ducked: Boolean) {
        val shouldDuck = ducked && _state.value.duckingEnabled
        _state.update { it.copy(isAudioDucked = shouldDuck) }
        appScope.launch(Dispatchers.Main.immediate) {
            exoPlayer?.volume = if (shouldDuck) DUCKED_VOLUME else FULL_VOLUME
        }
    }

    /**
     * When a LiveKit call is running alongside a movie, disable ExoPlayer's automatic audio-focus
     * pause so talking on the call never interrupts synced movie playback.
     */
    fun setCallActive(active: Boolean) {
        appScope.launch(Dispatchers.Main.immediate) {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()
            exoPlayer?.setAudioAttributes(audioAttributes, !active)
            if (!active) {
                exoPlayer?.volume = FULL_VOLUME
            }
        }
    }

    fun selectAudioTrack(option: TrackOption) {
        appScope.launch(Dispatchers.Main.immediate) {
            val player = exoPlayer ?: return@launch
            val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return@launch
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex)))
                .build()
            refreshTrackLists(player)
        }
    }

    fun disableSubtitles() {
        appScope.launch(Dispatchers.Main.immediate) {
            val player = exoPlayer ?: return@launch
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .build()
            refreshTrackLists(player)
        }
    }

    fun selectSubtitleTrack(option: TrackOption) {
        appScope.launch(Dispatchers.Main.immediate) {
            val player = exoPlayer ?: return@launch
            val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return@launch
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex)))
                .build()
            refreshTrackLists(player)
        }
    }

    fun loadExternalSubtitle(uri: Uri, displayName: String) {
        val file = _state.value.selectedFile ?: return
        externalSubtitleUri = uri
        _state.update { it.copy(externalSubtitleName = displayName, subtitlesDisabled = false) }
        appScope.launch(Dispatchers.Main.immediate) {
            val player = exoPlayer ?: return@launch
            val pos = player.currentPosition.coerceAtLeast(0L)
            val wasPlaying = player.isPlaying
            val item = buildMediaItem(file, uri, displayName)
            player.setMediaItem(item, pos)
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()
            player.prepare()
            if (wasPlaying) player.play() else player.pause()
            showChip("Loaded subtitles")
        }
    }

    fun sendReaction(emoji: String) {
        spawnFloatingEmoji(emoji = emoji, isMine = true)
        appScope.launch {
            emitSync(
                action = MovieSyncAction.REACTION,
                positionMs = _state.value.positionMs,
                isPlaying = _state.value.isPlaying,
                emoji = emoji,
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun removeRecentMovie(uriString: String) {
        appScope.launch { localMovieRepository.removeRecentMovie(uriString) }
    }

    // -----------------------------------------------------------------------
    // Internal ExoPlayer setup & sync loops
    // -----------------------------------------------------------------------

    private suspend fun prepareExoPlayer(
        file: MovieFileInfo,
        startPositionMs: Long,
        autoPlay: Boolean,
    ) = withContext(Dispatchers.Main.immediate) {
        hasRenderedFirstReady = false
        pausedForPartnerBuffer = false
        val player = exoPlayer ?: createExoPlayer().also { exoPlayer = it }
        val item = buildMediaItem(file, externalSubtitleUri, _state.value.externalSubtitleName)
        player.setMediaItem(item, startPositionMs.coerceAtLeast(0L))
        player.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
        player.prepare()
        if (autoPlay) player.play() else player.pause()
        startPositionLoops()
    }

    private fun createExoPlayer(): ExoPlayer {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        return ExoPlayer.Builder(context)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                addListener(playerListener)
            }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val player = exoPlayer ?: return
            _state.update {
                it.copy(
                    isPlaying = isPlaying,
                    durationMs = player.duration.coerceAtLeast(it.selectedFile?.durationMs ?: 0L),
                )
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = exoPlayer ?: return
            val isBuffering = playbackState == Player.STATE_BUFFERING
            val wasBuffering = _state.value.isLocalBuffering
            _state.update {
                it.copy(
                    isLocalBuffering = isBuffering,
                    durationMs = player.duration.coerceAtLeast(it.selectedFile?.durationMs ?: 0L),
                )
            }

            if (playbackState == Player.STATE_READY) {
                if (!hasRenderedFirstReady) {
                    hasRenderedFirstReady = true
                }
                if (wasBuffering) {
                    appScope.launch {
                        emitSync(
                            action = MovieSyncAction.BUFFERING_STATE,
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                            isPlaying = player.playWhenReady,
                            isBuffering = false,
                        )
                    }
                }
                refreshTrackLists(player)
            } else if (isBuffering && hasRenderedFirstReady && !suppressLocalBroadcast && player.playWhenReady) {
                appScope.launch {
                    emitSync(
                        action = MovieSyncAction.BUFFERING_STATE,
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        isPlaying = true,
                        isBuffering = true,
                    )
                }
            } else if (playbackState == Player.STATE_ENDED) {
                _state.update { it.copy(isPlaying = false) }
                appScope.launch {
                    saveCurrentPositionNow()
                    _state.value.activeSession?.id?.let { sessionId ->
                        movieRepository.endWatchSession(sessionId)
                    }
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            exoPlayer?.let(::refreshTrackLists)
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "Movie playback error", error)
            _state.update {
                it.copy(
                    isPlaying = false,
                    isLocalBuffering = false,
                    errorMessage = "Could not play this file. Permission may have expired — pick the video again.",
                )
            }
        }
    }

    private fun refreshTrackLists(player: ExoPlayer) {
        val audio = mutableListOf<TrackOption>()
        val subtitles = mutableListOf<TrackOption>()
        val groups = player.currentTracks.groups
        var audioCounter = 1
        var subCounter = 1

        groups.forEachIndexed { groupIdx, group ->
            for (trackIdx in 0 until group.length) {
                val format = group.getTrackFormat(trackIdx)
                val selected = group.isTrackSelected(trackIdx)
                val langDisplay = format.language
                    ?.takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED }
                    ?.let { tag ->
                        Locale.forLanguageTag(tag).displayLanguage.replaceFirstChar { it.titlecase() }
                    }
                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> {
                        val channelTag = when (format.channelCount) {
                            1 -> "Mono"
                            2 -> "Stereo"
                            6 -> "5.1"
                            8 -> "7.1"
                            else -> null
                        }
                        val base = format.label?.takeIf { it.isNotBlank() }
                            ?: langDisplay
                            ?: "Audio $audioCounter"
                        val label = listOfNotNull(base, channelTag).joinToString(" · ")
                        audio += TrackOption(
                            id = "a-$groupIdx-$trackIdx",
                            groupIndex = groupIdx,
                            trackIndex = trackIdx,
                            label = label,
                            languageCode = format.language,
                            isSelected = selected,
                        )
                        audioCounter++
                    }

                    C.TRACK_TYPE_TEXT -> {
                        val base = format.label?.takeIf { it.isNotBlank() }
                            ?: langDisplay
                            ?: "Subtitle $subCounter"
                        subtitles += TrackOption(
                            id = "s-$groupIdx-$trackIdx",
                            groupIndex = groupIdx,
                            trackIndex = trackIdx,
                            label = base,
                            languageCode = format.language,
                            isSelected = selected,
                        )
                        subCounter++
                    }
                }
            }
        }

        val disabled = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) ||
            subtitles.none { it.isSelected }

        _state.update {
            it.copy(
                audioTracks = audio,
                subtitleTracks = subtitles,
                subtitlesDisabled = disabled,
            )
        }
    }

    private fun buildMediaItem(
        file: MovieFileInfo,
        subUri: Uri?,
        subName: String?,
    ): MediaItem {
        val builder = MediaItem.Builder()
            .setMediaId(file.uriString)
            .setUri(Uri.parse(file.uriString))
        if (subUri != null) {
            val lower = (subName ?: subUri.toString()).lowercase(Locale.US)
            val mimeType = when {
                lower.endsWith(".vtt") -> MimeTypes.TEXT_VTT
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(mimeType)
                .setLanguage("und")
                .setLabel(subName ?: "External Subtitles")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }
        return builder.build()
    }

    private fun startPositionLoops() {
        tickerJob?.cancel()
        tickerJob = appScope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                val player = exoPlayer
                if (player != null && _state.value.selectedFile != null) {
                    val dur = player.duration.coerceAtLeast(_state.value.selectedFile?.durationMs ?: 0L)
                    _state.update {
                        it.copy(
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                            durationMs = dur,
                        )
                    }
                }
                delay(250L)
            }
        }

        heartbeatJob?.cancel()
        heartbeatJob = appScope.launch {
            while (isActive) {
                delay(HEARTBEAT_INTERVAL_MS)
                val snapshot = _state.value
                if (snapshot.isPlaying && snapshot.selectedFile != null && !snapshot.isLocalBuffering) {
                    val pos = withContext(Dispatchers.Main.immediate) {
                        exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: snapshot.positionMs
                    }
                    emitSync(
                        action = MovieSyncAction.HEARTBEAT,
                        positionMs = pos,
                        isPlaying = true,
                        playbackSpeed = snapshot.playbackSpeed,
                    )
                }
            }
        }

        positionSaveJob?.cancel()
        positionSaveJob = appScope.launch {
            while (isActive) {
                delay(SAVE_POSITION_INTERVAL_MS)
                saveCurrentPositionNow()
            }
        }
    }

    private suspend fun saveCurrentPositionNow() {
        val file = _state.value.selectedFile ?: return
        val pos = withContext(Dispatchers.Main.immediate) {
            exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _state.value.positionMs
        }
        val dur = _state.value.durationMs.coerceAtLeast(file.durationMs)
        if (pos > 0L) {
            localMovieRepository.updateLastPosition(file.uriString, pos, dur)
        }
    }

    // -----------------------------------------------------------------------
    // Realtime sync observers & handlers
    // -----------------------------------------------------------------------

    private fun startSessionObserver(roomId: String) {
        sessionJob?.cancel()
        sessionJob = appScope.launch {
            movieRepository.observeSessionUpdates(roomId)
                .catch { /* Keep current session */ }
                .collect { session ->
                    if (session != null) applyActiveSession(session)
                }
        }
    }

    private fun applyActiveSession(session: WatchSession) {
        val state = _state.value
        val partnerStarted = session.startedBy != state.currentUserId
        val updatedPartner = if (partnerStarted) {
            PartnerMovieFile(
                fileName = session.fileName,
                fileSize = session.fileSize,
                durationMs = session.durationMs,
                selectedBy = state.partnerName,
            )
        } else {
            state.partnerFile
        }
        val local = state.selectedFile
        val matchStatus = when {
            local != null && updatedPartner != null -> MovieSyncMath.compareMovieFiles(
                localSizeBytes = local.fileSize,
                localDurationMs = local.durationMs,
                partnerSizeBytes = updatedPartner.fileSize,
                partnerDurationMs = updatedPartner.durationMs,
            )
            local != null -> MovieMatchStatus.WAITING_FOR_PARTNER
            else -> MovieMatchStatus.NONE
        }
        _state.update {
            it.copy(
                activeSession = session,
                partnerFile = updatedPartner,
                matchStatus = matchStatus,
                showMismatchWarning = it.showMismatchWarning || (local != null && matchStatus == MovieMatchStatus.MISMATCH),
            )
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

    private fun startSyncObserver(roomId: String, currentUserId: String) {
        syncJob?.cancel()
        syncJob = appScope.launch {
            launch {
                delay(650L)
                emitSync(MovieSyncAction.JOINED, _state.value.positionMs, _state.value.isPlaying)
                requestSyncState()
            }
            movieRepository.observeSyncEvents(roomId, currentUserId)
                .catch { _state.update { s -> s.copy(isOffline = true) } }
                .collect { event ->
                    _state.update { it.copy(isOffline = false) }
                    handleRemoteSyncEvent(event)
                }
        }
    }

    private suspend fun handleRemoteSyncEvent(event: MovieSyncEvent) {
        val state = _state.value
        when (event.action) {
            MovieSyncAction.JOINED -> {
                showChip("Partner joined")
                if (state.selectedFile != null) {
                    emitSync(
                        action = MovieSyncAction.FILE_SELECTED,
                        positionMs = state.positionMs,
                        isPlaying = state.isPlaying,
                        fileName = state.selectedFile.fileName,
                        fileSize = state.selectedFile.fileSize,
                        durationMs = state.selectedFile.durationMs,
                    )
                }
            }

            MovieSyncAction.FILE_SELECTED -> {
                val partnerFile = PartnerMovieFile(
                    fileName = event.fileName.orEmpty().ifBlank { "Movie" },
                    fileSize = event.fileSize,
                    durationMs = event.durationMs,
                    selectedBy = event.senderName.ifBlank { state.partnerName },
                )
                val local = state.selectedFile
                val match = if (local != null) {
                    MovieSyncMath.compareMovieFiles(
                        localSizeBytes = local.fileSize,
                        localDurationMs = local.durationMs,
                        partnerSizeBytes = partnerFile.fileSize,
                        partnerDurationMs = partnerFile.durationMs,
                    )
                } else {
                    MovieMatchStatus.NONE
                }
                _state.update {
                    it.copy(
                        partnerFile = partnerFile,
                        matchStatus = match,
                        showMismatchWarning = match == MovieMatchStatus.MISMATCH,
                    )
                }
                showChip(
                    when (match) {
                        MovieMatchStatus.MATCHED -> "Files matched"
                        MovieMatchStatus.MISMATCH -> "Files look different"
                        else -> "Partner picked a movie"
                    },
                )
            }

            MovieSyncAction.SYNC_REQUEST -> {
                val activeFile = state.selectedFile ?: return
                val pos = withContext(Dispatchers.Main.immediate) {
                    exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: state.positionMs
                }
                emitSync(
                    action = MovieSyncAction.SYNC_STATE,
                    positionMs = pos,
                    isPlaying = state.isPlaying,
                    playbackSpeed = state.playbackSpeed,
                    fileName = activeFile.fileName,
                    fileSize = activeFile.fileSize,
                    durationMs = activeFile.durationMs,
                )
            }

            MovieSyncAction.PLAY -> {
                val targetPos = MovieSyncMath.compensatedPositionMs(
                    basePositionMs = event.positionMs,
                    eventServerTimestampMs = event.serverTimestampMs,
                    nowServerTimestampMs = nowServerMs(),
                    isPlaying = true,
                    playbackSpeed = event.playbackSpeed,
                    durationMs = state.durationMs,
                )
                withContext(Dispatchers.Main.immediate) {
                    val player = exoPlayer ?: return@withContext
                    pausedForPartnerBuffer = false
                    if (MovieSyncMath.shouldCorrectDrift(player.currentPosition, targetPos)) {
                        player.seekTo(targetPos)
                    }
                    player.playbackParameters = PlaybackParameters(event.playbackSpeed.coerceIn(0.5f, 2.0f))
                    suppressLocalBroadcast = true
                    player.play()
                    suppressLocalBroadcast = false
                }
                _state.update { it.copy(playbackSpeed = event.playbackSpeed.coerceIn(0.5f, 2.0f)) }
                showChip("Partner resumed")
            }

            MovieSyncAction.PAUSE -> {
                val targetPos = MovieSyncMath.compensatedPositionMs(
                    basePositionMs = event.positionMs,
                    eventServerTimestampMs = event.serverTimestampMs,
                    nowServerTimestampMs = nowServerMs(),
                    isPlaying = false,
                    durationMs = state.durationMs,
                )
                withContext(Dispatchers.Main.immediate) {
                    val player = exoPlayer ?: return@withContext
                    pausedForPartnerBuffer = false
                    player.seekTo(targetPos)
                    suppressLocalBroadcast = true
                    player.pause()
                    suppressLocalBroadcast = false
                }
                showChip("Partner paused")
            }

            MovieSyncAction.SEEK -> {
                val targetPos = MovieSyncMath.compensatedPositionMs(
                    basePositionMs = event.positionMs,
                    eventServerTimestampMs = event.serverTimestampMs,
                    nowServerTimestampMs = nowServerMs(),
                    isPlaying = event.isPlaying,
                    playbackSpeed = event.playbackSpeed,
                    durationMs = state.durationMs,
                )
                withContext(Dispatchers.Main.immediate) {
                    exoPlayer?.seekTo(targetPos)
                }
                _state.update { it.copy(positionMs = targetPos) }
                showChip("Partner seeked")
            }

            MovieSyncAction.SPEED_CHANGE -> {
                val speed = event.playbackSpeed.coerceIn(0.5f, 2.0f)
                withContext(Dispatchers.Main.immediate) {
                    exoPlayer?.playbackParameters = PlaybackParameters(speed)
                }
                _state.update { it.copy(playbackSpeed = speed) }
                showChip("Speed: ${MovieSyncMath.formatSpeed(speed)}")
            }

            MovieSyncAction.BUFFERING_STATE -> {
                if (event.isBuffering) {
                    _state.update { it.copy(isPartnerBuffering = true) }
                    withContext(Dispatchers.Main.immediate) {
                        val player = exoPlayer ?: return@withContext
                        if (player.isPlaying) {
                            pausedForPartnerBuffer = true
                            suppressLocalBroadcast = true
                            player.pause()
                            suppressLocalBroadcast = false
                        }
                    }
                    showChip("Partner is buffering...", durationMs = 6_000L)
                } else {
                    _state.update { it.copy(isPartnerBuffering = false) }
                    if (pausedForPartnerBuffer && !_state.value.isLocalBuffering) {
                        pausedForPartnerBuffer = false
                        withContext(Dispatchers.Main.immediate) {
                            suppressLocalBroadcast = true
                            exoPlayer?.play()
                            suppressLocalBroadcast = false
                        }
                        showChip("Syncing...")
                    }
                }
            }

            MovieSyncAction.HEARTBEAT -> {
                if (state.selectedFile == null || !event.isPlaying || state.isPartnerBuffering) return
                val targetPos = MovieSyncMath.compensatedPositionMs(
                    basePositionMs = event.positionMs,
                    eventServerTimestampMs = event.serverTimestampMs,
                    nowServerTimestampMs = nowServerMs(),
                    isPlaying = true,
                    playbackSpeed = event.playbackSpeed,
                    durationMs = state.durationMs,
                )
                withContext(Dispatchers.Main.immediate) {
                    val player = exoPlayer ?: return@withContext
                    val localPos = player.currentPosition.coerceAtLeast(0L)
                    if (MovieSyncMath.shouldCorrectDrift(localPos, targetPos)) {
                        player.seekTo(targetPos)
                        if (kotlin.math.abs(localPos - targetPos) > MovieSyncMath.VISIBLE_SYNC_CHIP_THRESHOLD_MS) {
                            showChip("Syncing...")
                        }
                    }
                }
            }

            MovieSyncAction.SYNC_STATE -> {
                if (!event.fileName.isNullOrBlank()) {
                    val partnerFile = PartnerMovieFile(
                        fileName = event.fileName,
                        fileSize = event.fileSize,
                        durationMs = event.durationMs,
                        selectedBy = event.senderName.ifBlank { state.partnerName },
                    )
                    _state.update { it.copy(partnerFile = partnerFile) }
                }
                if (state.selectedFile == null) return
                val targetPos = MovieSyncMath.compensatedPositionMs(
                    basePositionMs = event.positionMs,
                    eventServerTimestampMs = event.serverTimestampMs,
                    nowServerTimestampMs = nowServerMs(),
                    isPlaying = event.isPlaying,
                    playbackSpeed = event.playbackSpeed,
                    durationMs = state.durationMs,
                )
                val speed = event.playbackSpeed.coerceIn(0.5f, 2.0f)
                withContext(Dispatchers.Main.immediate) {
                    val player = exoPlayer ?: return@withContext
                    player.playbackParameters = PlaybackParameters(speed)
                    player.seekTo(targetPos)
                    suppressLocalBroadcast = true
                    if (event.isPlaying) player.play() else player.pause()
                    suppressLocalBroadcast = false
                }
                _state.update { it.copy(playbackSpeed = speed, positionMs = targetPos) }
                showChip("Syncing...")
            }

            MovieSyncAction.REACTION -> {
                val emoji = event.emoji?.takeIf { it.isNotBlank() } ?: return
                spawnFloatingEmoji(emoji = emoji, isMine = false)
            }
        }
    }

    private suspend fun requestSyncState() {
        emitSync(
            action = MovieSyncAction.SYNC_REQUEST,
            positionMs = _state.value.positionMs,
            isPlaying = _state.value.isPlaying,
        )
    }

    private suspend fun emitSync(
        action: MovieSyncAction,
        positionMs: Long,
        isPlaying: Boolean,
        playbackSpeed: Float = _state.value.playbackSpeed,
        isBuffering: Boolean = false,
        fileName: String? = null,
        fileSize: Long = 0L,
        durationMs: Long = 0L,
        emoji: String? = null,
    ) {
        val snapshot = _state.value
        if (snapshot.roomId.isBlank() || snapshot.currentUserId.isBlank()) return
        movieRepository.broadcastSyncEvent(
            roomId = snapshot.roomId,
            event = MovieSyncEvent(
                action = action,
                positionMs = positionMs,
                isPlaying = isPlaying,
                playbackSpeed = playbackSpeed,
                isBuffering = isBuffering,
                fileName = fileName,
                fileSize = fileSize,
                durationMs = durationMs,
                emoji = emoji,
                serverTimestampMs = nowServerMs(),
                senderId = snapshot.currentUserId,
                senderName = snapshot.currentUserName,
            ),
        )
    }

    private fun spawnFloatingEmoji(emoji: String, isMine: Boolean) {
        val id = UUID.randomUUID().toString()
        val xFraction = Random.nextFloat() * 0.45f + if (isMine) 0.45f else 0.12f
        val item = FloatingEmoji(id = id, emoji = emoji, isMine = isMine, startXFraction = xFraction)
        _state.update { it.copy(floatingEmojis = (it.floatingEmojis + item).takeLast(12)) }
        appScope.launch {
            delay(2_400L)
            _state.update { s -> s.copy(floatingEmojis = s.floatingEmojis.filterNot { it.id == id }) }
        }
    }

    private fun showChip(text: String, durationMs: Long = CHIP_DURATION_MS) {
        chipDismissJob?.cancel()
        _state.update { it.copy(syncChipText = text) }
        chipDismissJob = appScope.launch {
            delay(durationMs)
            _state.update { it.copy(syncChipText = null) }
        }
    }

    private companion object {
        const val TAG = "MovieSyncController"
        const val HEARTBEAT_INTERVAL_MS = 2_500L
        const val SAVE_POSITION_INTERVAL_MS = 5_000L
        const val CHIP_DURATION_MS = 2_800L
        const val FULL_VOLUME = 1.0f
        const val DUCKED_VOLUME = 0.26f
    }
}
