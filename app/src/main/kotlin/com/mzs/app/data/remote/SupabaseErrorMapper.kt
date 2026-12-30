package com.mzs.app.data.remote

import kotlin.coroutines.cancellation.CancellationException

/**
 * Like [runCatching], but never swallows coroutine [CancellationException].
 */
suspend inline fun <T> runSuspendCatching(crossinline block: suspend () -> T): Result<T> {
    return try {
        Result.success(block())
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (t: Throwable) {
        Result.failure(t)
    }
}

object SupabaseErrorMapper {

    fun toUserMessage(error: Throwable, fallback: String): String {
        val raw = error.message.orEmpty()
        return when {
            raw.contains("ROOM_NOT_FOUND", ignoreCase = true) ->
                "No room found with that 6-digit code."
            raw.contains("ROOM_FULL", ignoreCase = true) ->
                "That room already has two members."
            raw.contains("CANNOT_JOIN_OWN_ROOM", ignoreCase = true) ->
                "You can't join your own room. Share the code with your partner."
            raw.contains("ALREADY_IN_ROOM", ignoreCase = true) ->
                "You are already paired or waiting in an active room."
            raw.contains("INVALID_CODE", ignoreCase = true) ->
                "Please enter a valid 6-digit code."
            raw.contains("PROFILE_NOT_FOUND", ignoreCase = true) ->
                "Your profile row is missing. Confirm supabase/schema.sql has been run."
            raw.contains("CODE_GENERATION_FAILED", ignoreCase = true) ->
                "Could not generate a unique room code. Please try again."
            raw.contains("NOT_AUTHENTICATED", ignoreCase = true) ->
                "Please sign in again to continue."
            raw.contains("Invalid login credentials", ignoreCase = true) ->
                "Incorrect email or password."
            raw.contains("Email not confirmed", ignoreCase = true) ->
                "Please confirm your email address before signing in."
            raw.contains("User already registered", ignoreCase = true) ||
                raw.contains("already been registered", ignoreCase = true) ->
                "An account with that email already exists."
            raw.contains("Password should be at least", ignoreCase = true) ->
                "Password must be at least 6 characters long."
            raw.contains("Unable to resolve host", ignoreCase = true) ||
                raw.contains("Failed to connect", ignoreCase = true) ||
                raw.contains("timeout", ignoreCase = true) ->
                "Network error. Check your connection and try again."
            raw.contains("local.properties", ignoreCase = true) ->
                raw
            raw.isNotBlank() && raw.length < 140 && !raw.contains('{') ->
                raw
            else -> fallback
        }
    }
}
