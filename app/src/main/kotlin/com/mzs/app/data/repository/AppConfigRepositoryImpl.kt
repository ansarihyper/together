package com.mzs.app.data.repository

import com.mzs.app.data.remote.SupabaseConfig
import com.mzs.app.domain.model.AppConfigStatus
import com.mzs.app.domain.repository.AppConfigRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppConfigRepositoryImpl @Inject constructor(
    private val supabaseConfig: SupabaseConfig,
) : AppConfigRepository {

    override fun getConfigStatus(): AppConfigStatus {
        return AppConfigStatus(
            isSupabaseConfigured = supabaseConfig.isConfigured,
            supabaseHostLabel = supabaseConfig.hostLabel,
        )
    }
}
