package com.mzs.app.data.remote

import java.net.URI

data class SupabaseConfig(
    val url: String,
    val anonKey: String,
) {
    val isConfigured: Boolean
        get() = url.isNotBlank() && anonKey.isNotBlank()

    val hostLabel: String
        get() = if (!isConfigured) {
            "Not configured (add keys to local.properties)"
        } else {
            runCatching { URI(url).host }.getOrNull().takeUnless { it.isNullOrBlank() } ?: "Configured"
        }
}
