package com.mzs.app.domain.repository

import com.mzs.app.domain.model.Room
import com.mzs.app.domain.model.RoomMembership
import kotlinx.coroutines.flow.Flow

interface RoomRepository {
    suspend fun getCurrentRoomMembership(): Result<RoomMembership?>
    suspend fun createRoom(): Result<Room>
    suspend fun joinRoomByCode(code: String): Result<RoomMembership>
    suspend fun unpairRoom(): Result<Unit>
    fun observeRoomUpdates(roomId: String): Flow<Room?>
    fun observePartnerPresence(
        roomId: String,
        currentUserId: String,
        partnerId: String,
    ): Flow<Boolean>
}
