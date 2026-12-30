package com.mzs.app.data.media

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks whether the host Activity is currently inside Picture-in-Picture mode
 * so the movie player hides all controls and overlays automatically in PiP.
 */
@Singleton
class PipStateHolder @Inject constructor() {
    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    fun updatePipMode(inPipMode: Boolean) {
        _isInPipMode.value = inPipMode
    }
}
