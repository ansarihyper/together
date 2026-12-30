package com.mzs.app.domain.repository

import com.mzs.app.domain.model.AppConfigStatus

interface AppConfigRepository {
    fun getConfigStatus(): AppConfigStatus
}
