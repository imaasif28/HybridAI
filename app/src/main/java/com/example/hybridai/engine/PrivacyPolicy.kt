package com.example.hybridai.engine

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("privacy")

/** User-controlled "never leave the device" switch. */
@Singleton
class PrivacySettings @Inject constructor(@ApplicationContext private val ctx: Context) {
    private val key = booleanPreferencesKey("local_only")
    val localOnly: Flow<Boolean> = ctx.store.data.map { it[key] ?: false }
    suspend fun setLocalOnly(value: Boolean) { ctx.store.edit { it[key] = value } }
}

/** Cheap heuristic. Anything it flags is pinned to on-device, with no cloud fallback. */
@Singleton
class SensitivityClassifier @Inject constructor() {
    private val patterns = listOf(
        Regex("""[\w.+-]+@[\w-]+\.[\w.]+"""),               // email
        Regex("""\b(?:\d[ -]?){13,19}\b"""),                // card-like number
        Regex("""\b\d{10,12}\b"""),                         // phone / long ids
        Regex("""\b[A-Z]{5}\d{4}[A-Z]\b"""),                // PAN-style id
        Regex("""(?i)\b(password|passcode|otp|ssn|aadhaar|diagnosis|prescription)\b""")
    )
    fun isSensitive(text: String) = patterns.any { it.containsMatchIn(text) }
}
