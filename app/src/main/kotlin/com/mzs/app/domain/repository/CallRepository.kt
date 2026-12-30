package com.mzs.app.domain.repository

import com.mzs.app.domain.model.CallSession
import com.mzs.app.domain.model.CallStatus
import com.mzs.app.domain.model.CallTokenResponse
import com.mzs.app.domain.model.CallType
import kotlinx.coroutines.flow.Flow

interface CallRepository {
    suspend fun fetchLiveKitToken(roomId: String): Result<CallTokenResponse>
    suspend fun createCallSession(
        roomId: String,
        startedBy: String,
        type: CallType,
    ): Result<CallSession>

    suspend fun updateCallStatus(
        sessionId: String,
        status: CallStatus,
        markEndedNow: Boolean = false,
    ): Result<Unit>

    suspend fun getOpenCallSession(roomId: String): Result<CallSession?>
    fun observeCallSessions(roomId: String): Flow<CallSession?>
    suspend fun insertMissedCallChatMessage(
        roomId: String,
        senderId: String,
        type: CallType,
    ): Result<Unit>
}
