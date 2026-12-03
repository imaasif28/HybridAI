package com.example.hybridai.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.hybridai.domain.Availability
import com.example.hybridai.domain.Source

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(vm: ChatViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }

    LaunchedEffect(s.messages.size, s.messages.lastOrNull()?.text) {
        if (s.messages.isNotEmpty()) listState.animateScrollToItem(s.messages.lastIndex)
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Hybrid AI") }) },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = input, onValueChange = { input = it },
                    modifier = Modifier.weight(1f), placeholder = { Text("Ask something…") },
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
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp)) }
            LazyColumn(
                state = listState, modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(s.messages) { m ->
                    val container = if (m.fromUser) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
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
                        m.source?.let {
                            Text(
                                if (it == Source.ON_DEVICE) "On-device" else "Cloud",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBar(s: ChatUiState, vm: ChatViewModel) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Local only", Modifier.weight(1f))
            Switch(checked = s.localOnly, onCheckedChange = vm::setLocalOnly)
        }
        when {
            s.downloadedBytes != null ->
                Text("Downloading Gemini Nano… ${s.downloadedBytes / 1_048_576} MB")
            s.nanoStatus == Availability.DOWNLOADABLE ->
                TextButton(onClick = vm::downloadNano) { Text("Download on-device model") }
            s.nanoStatus == Availability.UNAVAILABLE ->
                Text("Gemini Nano unavailable on this device. Using cloud.", style = MaterialTheme.typography.bodySmall)
            else -> Unit
        }
    }
}
