package com.mzs.app.domain.model

data class AppConfigStatus(
    val isSupabaseConfigured: Boolean,
    val supabaseHostLabel: String,
)
