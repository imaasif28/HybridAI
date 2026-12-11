package com.example.hybridai.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.hybridai.domain.Availability
import com.example.hybridai.domain.PrivacyLogEntry
import com.example.hybridai.domain.PrivacyMode
import com.example.hybridai.domain.Route
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(vm: ChatViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    var showPrivacyLog by remember { mutableStateOf(false) }

    LaunchedEffect(s.messages.size, s.messages.lastOrNull()?.text) {
        if (s.messages.isNotEmpty()) listState.animateScrollToItem(s.messages.lastIndex)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("HybridAI") },
                actions = {
                    TextButton(onClick = { showPrivacyLog = true }) {
                        Text("Privacy Log (${s.privacyLog.size})")
                    }
                },
            )
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Ask something…") },
                    maxLines = 4,
                )
                Spacer(Modifier.width(8.dp))
                if (s.busy) Button(onClick = vm::cancel) { Text("Stop") }
                else Button(onClick = { vm.send(input); input = "" }) { Text("Send") }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            StatusBar(s, vm)
            HorizontalDivider()
            s.error?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(s.messages) { m ->
                    MessageBubble(m)
                }
            }
        }
    }

    if (showPrivacyLog) {
        PrivacyLogSheet(
            entries = s.privacyLog,
            onClear = vm::clearPrivacyLog,
            onDismiss = { showPrivacyLog = false },
        )
    }
}

@Composable
private fun MessageBubble(m: ChatMessage) {
    val container = when {
        m.fromUser -> MaterialTheme.colorScheme.primaryContainer
        m.blocked -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (m.fromUser) Alignment.End else Alignment.Start,
    ) {
        Surface(color = container, shape = MaterialTheme.shapes.medium) {
            Text(
                m.text.ifEmpty { if (m.streaming) "…" else "" },
                modifier = Modifier.padding(12.dp).widthIn(max = 320.dp),
            )
        }
        if (!m.fromUser && (m.route != null || m.blocked)) {
            val badge = when {
                m.blocked -> "⛔ Blocked"
                m.route == Route.ON_DEVICE -> "🔒 On-device"
                m.route == Route.CLOUD -> "☁️ Cloud"
                else -> ""
            }
            val label = if (m.reason != null && !m.blocked) "$badge · ${m.reason}" else badge
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = if (m.blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatusBar(s: ChatUiState, vm: ChatViewModel) {
    val modes = listOf(
        PrivacyMode.PRIVATE_ONLY to "Private only",
        PrivacyMode.AUTO to "Auto",
        PrivacyMode.CLOUD_PREFERRED to "Cloud preferred",
    )
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            modes.forEachIndexed { index, (mode, label) ->
                SegmentedButton(
                    selected = s.policy.mode == mode,
                    onClick = { vm.setPrivacyMode(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                ) {
                    Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Allow cloud AI (non-sensitive only)",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = s.policy.cloudConsent,
                onCheckedChange = vm::setCloudConsent,
                enabled = s.policy.mode != PrivacyMode.PRIVATE_ONLY,
            )
        }
        when {
            s.downloadedBytes != null ->
                Text(
                    "Downloading Gemini Nano… ${s.downloadedBytes / 1_048_576} MB",
                    style = MaterialTheme.typography.bodySmall,
                )
            s.nanoStatus == Availability.DOWNLOADABLE ->
                TextButton(onClick = vm::downloadNano, contentPadding = PaddingValues(0.dp)) {
                    Text("Download on-device model (Gemini Nano)")
                }
            s.nanoStatus == Availability.UNAVAILABLE ->
                Text(
                    "On-device AI unavailable on this device. Sensitive prompts will be blocked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            else -> Unit
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrivacyLogSheet(
    entries: List<PrivacyLogEntry>,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val timeFormat = remember { SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Privacy Log", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Prompt text is never stored.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (entries.isNotEmpty()) {
                    TextButton(onClick = onClear) { Text("Clear") }
                }
            }
            HorizontalDivider()
            if (entries.isEmpty()) {
                Text(
                    "No requests recorded yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(entries) { entry ->
                        val badge = when {
                            entry.blocked -> "⛔ Blocked"
                            entry.route == Route.ON_DEVICE -> "🔒 On-device"
                            entry.route == Route.CLOUD -> "☁️ Cloud"
                            else -> "Unknown"
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(badge, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        timeFormat.format(Date(entry.timestampMillis)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(entry.reason, style = MaterialTheme.typography.bodySmall)
                                if (entry.findings.isNotEmpty()) {
                                    Text(
                                        "Detected: ${entry.findings.joinToString()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
