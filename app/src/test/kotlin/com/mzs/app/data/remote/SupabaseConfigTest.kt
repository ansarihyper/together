package com.mzs.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseConfigTest {

    @Test
    fun blankConfig_reportsNotConfigured() {
        val config = SupabaseConfig(url = "", anonKey = "")
        assertFalse(config.isConfigured)
        assertEquals("Not configured (add keys to local.properties)", config.hostLabel)
    }

    @Test
    fun validConfig_reportsConfiguredAndExtractsHost() {
        val config = SupabaseConfig(
            url = "https://example-project.supabase.co",
            anonKey = "test-anon-key",
        )
        assertTrue(config.isConfigured)
        assertEquals("example-project.supabase.co", config.hostLabel)
    }
}
