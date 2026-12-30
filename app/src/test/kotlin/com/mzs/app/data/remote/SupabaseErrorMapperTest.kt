package com.mzs.app.data.remote

import com.mzs.app.data.remote.dto.ProfileDto
import com.mzs.app.data.remote.dto.RoomDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseErrorMapperTest {

    @Test
    fun mapsRoomErrorCodes_toFriendlyMessages() {
        assertEquals(
            "No room found with that 6-digit code.",
            SupabaseErrorMapper.toUserMessage(IllegalStateException("ROOM_NOT_FOUND"), "fallback"),
        )
        assertEquals(
            "That room already has two members.",
            SupabaseErrorMapper.toUserMessage(IllegalStateException("ERROR: ROOM_FULL"), "fallback"),
        )
        assertEquals(
            "You can't join your own room. Share the code with your partner.",
            SupabaseErrorMapper.toUserMessage(IllegalStateException("CANNOT_JOIN_OWN_ROOM"), "fallback"),
        )
        assertEquals(
            "Please enter a valid 6-digit code.",
            SupabaseErrorMapper.toUserMessage(IllegalStateException("INVALID_CODE"), "fallback"),
        )
    }

    @Test
    fun mapsAuthErrors_toFriendlyMessages() {
        assertEquals(
            "Incorrect email or password.",
            SupabaseErrorMapper.toUserMessage(IllegalStateException("Invalid login credentials"), "fallback"),
        )
        assertEquals(
            "Please confirm your email address before signing in.",
            SupabaseErrorMapper.toUserMessage(IllegalStateException("Email not confirmed"), "fallback"),
        )
    }

    @Test
    fun roomDtoAndProfileDto_mapToDomainProperly() {
        val waitingRoom = RoomDto(id = "r1", code = "123456", ownerId = "u1").toDomain()
        assertFalse(waitingRoom.isPaired)

        val pairedRoom = RoomDto(id = "r1", code = "123456", ownerId = "u1", partnerId = "u2").toDomain()
        assertTrue(pairedRoom.isPaired)

        val blankProfile = ProfileDto(id = "u1", displayName = "").toDomain()
        assertEquals("Member", blankProfile.displayName)
    }
}
