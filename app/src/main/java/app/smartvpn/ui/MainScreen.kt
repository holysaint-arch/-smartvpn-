package app.smartvpn.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.smartvpn.data.Profile
import app.smartvpn.data.ProfileStore
import app.smartvpn.parse.Importer
import app.smartvpn.vpn.VpnState
import app.smartvpn.vpn.VpnStatus
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    onConnect: (profileId: String?) -> Unit,
    onDisconnect: () -> Unit,
) {
    val profiles by ProfileStore.profiles.collectAsStateWithLifecycle()
    val state by VpnStatus.state.collectAsStateWithLifecycle()
    val logs by VpnStatus.logs.collectAsStateWithLifecycle()
    var showImport by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                "Smart VPN",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))

            StatusCard(state)
            Spacer(Modifier.height(12.dp))

            val active = state is VpnState.Connecting || state is VpnState.Connected
            if (active) {
                OutlinedButton(
                    onClick = onDisconnect,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text("Disconnect") }
            } else {
                Button(
                    onClick = { onConnect(null) },
                    enabled = profiles.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text("Smart Connect", fontWeight = FontWeight.SemiBold) }
            }
            Spacer(Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Servers (${profiles.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { showLogs = !showLogs }) {
                    Text(if (showLogs) "Hide log" else "Log")
                }
                FilledTonalButton(onClick = { showImport = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }
            Spacer(Modifier.height(8.dp))

            when {
                showLogs -> LogPanel(logs, Modifier.weight(1f))
                profiles.isEmpty() -> Text(
                    "No servers yet. Tap Add and paste a link (vless://, vmess://, trojan://, ss://, hysteria2://) or a subscription URL.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(profiles, key = { it.id }) { profile ->
                        val isCurrent = (state as? VpnState.Connected)?.profileId == profile.id
                        ProfileRow(
                            profile = profile,
                            isCurrent = isCurrent,
                            onUse = { onConnect(profile.id) },
                            onDelete = { ProfileStore.remove(profile.id) },
                        )
                    }
                }
            }
        }
    }

    if (showImport) {
        ImportDialog(onDismiss = { showImport = false })
    }
}

@Composable
private fun StatusCard(state: VpnState) {
    val title: String
    val subtitle: String
    val color: Color
    when (state) {
        is VpnState.Disconnected -> {
            title = "Not connected"
            subtitle = "Tap Smart Connect to start"
            color = MaterialTheme.colorScheme.onSurfaceVariant
        }
        is VpnState.Connecting -> {
            title = "Connecting..."
            subtitle = "Trying ${state.profileName} (${state.attempt}/${state.total})"
            color = StatusAmber
        }
        is VpnState.Connected -> {
            title = "Connected"
            subtitle = "${state.profileName}  -  ${state.latencyMs} ms"
            color = StatusGreen
        }
        is VpnState.Failed -> {
            title = "Not connected"
            subtitle = state.message
            color = MaterialTheme.colorScheme.error
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state is VpnState.Connecting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = color,
                )
            } else {
                Surface(
                    modifier = Modifier.size(14.dp),
                    shape = CircleShape,
                    color = color,
                ) {}
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = color)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ProfileRow(
    profile: Profile,
    isCurrent: Boolean,
    onUse: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrent) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    profile.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    profile.protocol.uppercase() + if (isCurrent) "  -  in use" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCurrent) StatusGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onUse) { Text("Use only this") }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete")
            }
        }
    }
}

@Composable
private fun LogPanel(logs: List<String>, modifier: Modifier) {
    val clipboard = LocalClipboardManager.current
    Column(modifier = modifier) {
        Row {
            TextButton(onClick = { clipboard.setText(AnnotatedString(logs.joinToString("\n"))) }) {
                Text("Copy log")
            }
            TextButton(onClick = { VpnStatus.clearLogs() }) { Text("Clear") }
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            val listState = rememberLazyListState()
            LaunchedEffect(logs.size) {
                if (logs.isNotEmpty()) listState.scrollToItem(logs.lastIndex)
            }
            LazyColumn(state = listState, contentPadding = PaddingValues(8.dp)) {
                items(logs) { line ->
                    Text(line, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ImportDialog(onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text("Add servers") },
        text = {
            Column {
                Text(
                    "Paste share links (one per line) or a subscription URL.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = { text = clipboard.getText()?.text ?: text }) {
                    Text("Paste from clipboard")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = text.isNotBlank() && !working,
                onClick = {
                    working = true
                    scope.launch {
                        val outcome = Importer.fromInput(text)
                        val added = ProfileStore.addAll(outcome.profiles)
                        outcome.errors.forEach { VpnStatus.log("Import: $it") }
                        val message = when {
                            outcome.profiles.isEmpty() -> outcome.errors.firstOrNull() ?: "Nothing imported"
                            outcome.errors.isEmpty() -> "Added $added server(s)"
                            else -> "Added $added server(s), ${outcome.errors.size} skipped (see Log)"
                        }
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        working = false
                        onDismiss()
                    }
                },
            ) { Text(if (working) "Importing..." else "Import") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !working) { Text("Cancel") }
        },
    )
}
