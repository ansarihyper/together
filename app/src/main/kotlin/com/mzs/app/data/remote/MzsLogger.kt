package com.mzs.app.data.remote

import android.util.Log

/**
 * Basic centralized logger for MZS. Never log access tokens, passwords, or secrets.
 */
object MzsLogger {
    private const val PREFIX = "MZS/"

    fun d(tag: String, message: String) {
        Log.d("$PREFIX$tag", message)
    }

    fun w(tag: String, message: String, error: Throwable? = null) {
        if (error != null) {
            Log.w("$PREFIX$tag", message, error)
        } else {
            Log.w("$PREFIX$tag", message)
        }
    }

    fun e(tag: String, message: String, error: Throwable? = null) {
        if (error != null) {
            Log.e("$PREFIX$tag", message, error)
        } else {
            Log.e("$PREFIX$tag", message)
        }
    }
}
