package com.example.hybridai.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.hybridai.domain.PrivacyLog
import com.example.hybridai.domain.PrivacyLogEntry
import com.example.hybridai.domain.Route
import com.example.hybridai.domain.SensitiveType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.logStore by preferencesDataStore("privacy_log")

/** Persists metadata-only privacy log entries. Prompt text is never stored. */
@Singleton
class DataStorePrivacyLog @Inject constructor(
    @ApplicationContext private val ctx: Context,
) : PrivacyLog {
    private val entriesKey = stringPreferencesKey("entries")

    override val entries: Flow<List<PrivacyLogEntry>> = ctx.logStore.data.map { prefs ->
        val raw = prefs[entriesKey].orEmpty()
        if (raw.isBlank()) emptyList()
        else raw.lineSequence().mapNotNull(::decode).toList()
    }

    override suspend fun record(
        route: Route?,
        reason: String,
        findings: Set<SensitiveType>,
        blocked: Boolean,
    ) {
        val entry = PrivacyLogEntry(
            timestampMillis = System.currentTimeMillis(),
            route = route,
            reason = reason,
            findings = findings,
            blocked = blocked,
        )
        ctx.logStore.edit { prefs ->
            val existing = prefs[entriesKey].orEmpty()
                .lineSequence()
                .filter { it.isNotBlank() }
                .toList()
            val updated = (listOf(encode(entry)) + existing).take(MAX_ENTRIES)
            prefs[entriesKey] = updated.joinToString("\n")
        }
    }

    override suspend fun clear() {
        ctx.logStore.edit { it.remove(entriesKey) }
    }

    private fun encode(e: PrivacyLogEntry): String {
        val safeReason = e.reason.replace("\n", " ").replace("|", "/")
        val findingsStr = e.findings.joinToString(",") { it.name }
        return listOf(
            e.timestampMillis.toString(),
            e.route?.name.orEmpty(),
            e.blocked.toString(),
            findingsStr,
            safeReason,
        ).joinToString("|")
    }

    private fun decode(line: String): PrivacyLogEntry? {
        val parts = line.split("|", limit = 5)
        if (parts.size < 5) return null
        val ts = parts[0].toLongOrNull() ?: return null
        val route = parts[1].takeIf { it.isNotEmpty() }?.let { name ->
            Route.entries.firstOrNull { it.name == name }
        }
        val blocked = parts[2].toBooleanStrictOrNull() ?: false
        val findings = parts[3].split(",")
            .mapNotNull { name -> SensitiveType.entries.firstOrNull { it.name == name } }
            .toSet()
        return PrivacyLogEntry(
            timestampMillis = ts,
            route = route,
            reason = parts[4],
            findings = findings,
            blocked = blocked,
        )
    }

    private companion object {
        const val MAX_ENTRIES = 100
    }
}
