package app.smartvpn.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.filled.ArrowBack
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import app.smartvpn.data.AppSettings
import app.smartvpn.data.isOpenVpn
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.smartvpn.data.Profile
import app.smartvpn.data.ProfileStore
import app.smartvpn.data.ShareSettings
import app.smartvpn.parse.Importer
import app.smartvpn.vpn.Format
import app.smartvpn.vpn.IpInfo
import app.smartvpn.vpn.VpnState
import app.smartvpn.vpn.VpnStatus
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MainScreen(
    onConnect: (profileId: String?) -> Unit,
    onDisconnect: () -> Unit,
    onTest: () -> Unit,
    onFastest: () -> Unit,
    onAddTile: (() -> Unit)? = null,
) {
    var page by rememberSaveable { mutableStateOf("home") }
    val state by VpnStatus.state.collectAsStateWithLifecycle()
    val active = state is VpnState.Connecting || state is VpnState.Connected

    BackHandler(enabled = page != "home") { page = "home" }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        when (page) {
            "settings" -> {
                AppBackground(strength = 0.16f)
                SettingsScreen(onBack = { page = "home" }, onAddTile = onAddTile)
            }
            "servers" -> {
                AppBackground(strength = 0.16f)
                ServersScreen(
                    onBack = { page = "home" },
                    onConnect = onConnect,
                    onTest = onTest,
                    onFastest = onFastest,
                )
            }
            else -> HomeScreen(
                onToggle = { if (active) onDisconnect() else onConnect(null) },
                onSettings = { page = "settings" },
                onServers = { page = "servers" },
            )
        }
    }
}

/** The server list: add servers, ping them, pick one. After connecting only the 5 fastest show. */
@Composable
private fun ServersScreen(
    onBack: () -> Unit,
    onConnect: (profileId: String?) -> Unit,
    onTest: () -> Unit,
    onFastest: () -> Unit,
) {
    val profiles by ProfileStore.profiles.collectAsStateWithLifecycle()
    val state by VpnStatus.state.collectAsStateWithLifecycle()
    val logs by VpnStatus.logs.collectAsStateWithLifecycle()
    val pings by VpnStatus.pings.collectAsStateWithLifecycle()
    val settings by AppSettings.state.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }
    var showAll by remember { mutableStateOf(false) }
    var loginFor by remember { mutableStateOf<Profile?>(null) }

    val connected = state is VpnState.Connected
    val sorted = remember(profiles, pings) {
        if (pings.ms.isEmpty()) {
            profiles
        } else {
            profiles.sortedBy { p -> pings.ms[p.id]?.takeIf { it > 0 } ?: Int.MAX_VALUE }
        }
    }
    val visible = remember(sorted, connected, showAll, settings, state) {
        if (connected && !showAll) {
            val usable = sorted.filter { it.id !in settings.excluded }
            val top = usable.take(5).toMutableList()
            val current = (state as? VpnState.Connected)?.profileId
            if (current != null && top.none { it.id == current }) {
                sorted.firstOrNull { it.id == current }?.let {
                    top.add(0, it)
                    if (top.size > 5) top.removeAt(5)
                }
            }
            top
        } else {
            sorted
        }
    }
    val hiddenCount = profiles.size - visible.size

    Column(modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Color.White) }
            Text(
                if (connected && !showAll) "Top servers" else "Servers (${profiles.size})",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { showLogs = !showLogs }) { Text(if (showLogs) "Hide log" else "Log") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onTest, enabled = profiles.isNotEmpty() && !pings.testing) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (pings.testing) "Testing..." else "Test all")
            }
            if (connected) {
                TextButton(onClick = onFastest) { Text("Switch to fastest") }
            }
            Spacer(Modifier.weight(1f))
            FilledTonalButton(onClick = { showAdd = true }) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        }
        AnimatedVisibility(visible = pings.testing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        }
        Spacer(Modifier.height(8.dp))

        when {
            showLogs -> LogPanel(logs, Modifier.weight(1f))
            profiles.isEmpty() -> Text(
                "No servers yet. Tap Add: paste a link, scan a QR code, or pick a file " +
                    "(vless, vmess, trojan, ss, hysteria2, WireGuard .conf, OpenVPN .ovpn, or a subscription URL).",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(visible, key = { it.id }) { profile ->
                    val isCurrent = (state as? VpnState.Connected)?.profileId == profile.id
                    ProfileRow(
                        profile = profile,
                        isCurrent = isCurrent,
                        enabledForSmart = profile.id !in settings.excluded,
                        ping = pings.ms[profile.id],
                        onUse = { onConnect(profile.id) },
                        onDelete = { ProfileStore.remove(profile.id) },
                        onLogin = { loginFor = profile },
                        modifier = Modifier.animateItem(),
                    )
                }
                if (connected && (hiddenCount > 0 || showAll)) {
                    item(key = "toggle-all") {
                        TextButton(onClick = { showAll = !showAll }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (showAll) "Show only the top 5" else "Show all servers ($hiddenCount more)")
                        }
                    }
                }
            }
        }
    }

    if (showAdd) AddDialog(onDismiss = { showAdd = false })
    loginFor?.let { LoginDialog(it, onDismiss = { loginFor = null }) }
}

// ------------------------------------------------------------ Server list

@Composable
private fun ProfileRow(
    profile: Profile,
    isCurrent: Boolean,
    enabledForSmart: Boolean,
    ping: Int?,
    onUse: () -> Unit,
    onDelete: () -> Unit,
    onLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container by animateColorAsState(
        if (isCurrent) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        tween(400),
        label = "rowColor",
    )
    val needsLogin = profile.isOpenVpn &&
        (profile.outbound["needs_auth"] as? kotlinx.serialization.json.JsonPrimitive)?.content == "true"
    val hasLogin = !(profile.outbound["username"] as? kotlinx.serialization.json.JsonPrimitive)?.content.isNullOrEmpty()
    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onUse),
        colors = CardDefaults.cardColors(containerColor = container),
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
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabledForSmart) 1f else 0.5f),
                )
                Text(
                    profile.protocol.uppercase() +
                        (if (!enabledForSmart) "  -  off in Settings" else "") +
                        (if (isCurrent) "  -  in use" else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCurrent) StatusGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (needsLogin) {
                TextButton(onClick = onLogin) { Text(if (hasLogin) "Login" else "Login needed") }
            }
            PingBadge(ping)
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
        }
    }
}

/** Username and password for an OpenVPN server. */
@Composable
private fun LoginDialog(profile: Profile, onDismiss: () -> Unit) {
    fun current(key: String) = (profile.outbound[key] as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
    var user by remember { mutableStateOf(current("username")) }
    var pass by remember { mutableStateOf(current("password")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Login for ${profile.name}") },
        text = {
            Column {
                OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Username") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                ProfileStore.update(profile.id) { p ->
                    p.copy(
                        outbound = kotlinx.serialization.json.JsonObject(
                            p.outbound + mapOf(
                                "username" to kotlinx.serialization.json.JsonPrimitive(user),
                                "password" to kotlinx.serialization.json.JsonPrimitive(pass),
                            ),
                        ),
                    )
                }
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PingBadge(ping: Int?) {
    val (text, color) = when {
        ping == null -> return
        ping < 0 -> "timeout" to MaterialTheme.colorScheme.error
        ping < 300 -> "$ping ms" to StatusGreen
        ping < 800 -> "$ping ms" to StatusAmber
        else -> "$ping ms" to MaterialTheme.colorScheme.error
    }
    Text(text, color = color, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 6.dp))
}

@Composable
private fun LogPanel(logs: List<String>, modifier: Modifier) {
    val clipboard = LocalClipboardManager.current
    Column(modifier = modifier) {
        Row {
            TextButton(onClick = { clipboard.setText(AnnotatedString(logs.joinToString("\n"))) }) { Text("Copy log") }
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
                items(logs) { line -> Text(line, fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
            }
        }
    }
}

// ------------------------------------------------------------- Add dialog

@Composable
private fun AddDialog(onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun report(outcome: Importer.Outcome) {
        val added = ProfileStore.addAll(outcome.profiles)
        outcome.errors.forEach { VpnStatus.log("Import: $it") }
        val message = when {
            outcome.profiles.isEmpty() -> outcome.errors.firstOrNull() ?: "Nothing imported"
            outcome.errors.isEmpty() -> "Added $added server(s)"
            else -> "Added $added server(s), ${outcome.errors.size} skipped (see Log)"
        }
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val content = result.contents
        if (content != null) {
            working = true
            scope.launch {
                report(Importer.fromInput(content))
                working = false
                onDismiss()
            }
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            working = true
            scope.launch {
                val all = mutableListOf<app.smartvpn.data.Profile>()
                val errors = mutableListOf<String>()
                for (uri in uris) {
                    val (name, body) = withContext(Dispatchers.IO) { readFile(context, uri) }
                    if (body == null) {
                        errors.add("$name: could not read")
                        continue
                    }
                    val outcome = Importer.fromFile(name, body)
                    all.addAll(outcome.profiles)
                    errors.addAll(outcome.errors)
                }
                report(Importer.Outcome(all, errors))
                working = false
                onDismiss()
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text("Add servers") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = !working,
                        onClick = {
                            scanner.launch(
                                ScanOptions()
                                    .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                    .setPrompt("Point the camera at a QR code")
                                    .setBeepEnabled(false)
                                    .setCaptureActivity(PortraitCaptureActivity::class.java)
                                    .setOrientationLocked(true),
                            )
                        },
                    ) { Text("Scan QR") }
                    OutlinedButton(
                        enabled = !working,
                        onClick = { filePicker.launch(arrayOf("*/*")) },
                    ) { Text("Choose file") }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Or paste share links (one per line), a WireGuard config, or a subscription URL.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    minLines = 3,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = { text = clipboard.getText()?.text ?: text }) { Text("Paste from clipboard") }
            }
        },
        confirmButton = {
            Button(
                enabled = text.isNotBlank() && !working,
                onClick = {
                    working = true
                    scope.launch {
                        report(Importer.fromFile("", text))
                        working = false
                        onDismiss()
                    }
                },
            ) { Text(if (working) "Working..." else "Import") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !working) { Text("Cancel") } },
    )
}

/** Reads a picked file (up to 1 MB of text). Returns its display name and content (null if unreadable). */
private fun readFile(context: Context, uri: Uri): Pair<String, String?> {
    var name = "file"
    try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) name = c.getString(0) ?: name
        }
    } catch (e: Exception) {
        // keep the default name
    }
    val body = try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val bytes = input.readBytes()
            String(bytes, 0, minOf(bytes.size, 1_000_000), Charsets.UTF_8)
        }
    } catch (e: Exception) {
        null
    }
    return name to body
}
