package com.mzs.app.data.remote

data class LiveKitConfig(
    val url: String,
) {
    val isConfigured: Boolean
        get() = url.isNotBlank() && !url.contains("unconfigured", ignoreCase = true)
}
