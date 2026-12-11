package com.example.hybridai.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.hybridai.domain.PrivacyMode
import com.example.hybridai.domain.PrivacyPolicyStore
import com.example.hybridai.domain.RoutingPolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.privacyStore by preferencesDataStore("privacy_preferences")

@Singleton
class PrivacyPreferences @Inject constructor(
    @ApplicationContext private val ctx: Context,
) : PrivacyPolicyStore {
    private val modeKey = stringPreferencesKey("privacy_mode")
    private val consentKey = booleanPreferencesKey("cloud_consent")

    override val policy: Flow<RoutingPolicy> = ctx.privacyStore.data.map { prefs ->
        val mode = prefs[modeKey]?.let { name ->
            PrivacyMode.entries.firstOrNull { it.name == name }
        } ?: PrivacyMode.AUTO
        val consent = prefs[consentKey] ?: false
        RoutingPolicy(mode = mode, cloudConsent = consent)
    }

    override suspend fun setPrivacyMode(mode: PrivacyMode) {
        ctx.privacyStore.edit { it[modeKey] = mode.name }
    }

    override suspend fun setCloudConsent(allowed: Boolean) {
        ctx.privacyStore.edit { it[consentKey] = allowed }
    }
}
