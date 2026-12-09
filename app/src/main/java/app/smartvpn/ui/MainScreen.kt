package app.smartvpn.ui

import android.content.Context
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
    val profiles by ProfileStore.profiles.collectAsStateWithLifecycle()
    val state by VpnStatus.state.collectAsStateWithLifecycle()
    val logs by VpnStatus.logs.collectAsStateWithLifecycle()
    val pings by VpnStatus.pings.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }

    val active = state is VpnState.Connecting || state is VpnState.Connected
    val sorted = remember(profiles, pings) {
        if (pings.ms.isEmpty()) {
            profiles
        } else {
            profiles.sortedBy { p -> pings.ms[p.id]?.takeIf { it > 0 } ?: Int.MAX_VALUE }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Smart VPN",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (onAddTile != null) TextButton(onClick = onAddTile) { Text("Quick tile") }
                TextButton(onClick = { showLogs = !showLogs }) { Text(if (showLogs) "Hide log" else "Log") }
            }

            AnimatedVisibility(visible = !showLogs) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    PowerButton(
                        state = state,
                        enabled = profiles.isNotEmpty() || active,
                        onClick = { if (active) onDisconnect() else onConnect(null) },
                    )
                    StatusText(state, hasServers = profiles.isNotEmpty())
                    Spacer(Modifier.height(10.dp))
                    AnimatedVisibility(
                        visible = state is VpnState.Connected,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column {
                            StatsCard()
                            Spacer(Modifier.height(8.dp))
                            LocationCard()
                            Spacer(Modifier.height(4.dp))
                            TextButton(onClick = onFastest, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                Text("Switch to fastest now")
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = !showLogs) {
                Column {
                    Spacer(Modifier.height(6.dp))
                    ShareCard(connected = state is VpnState.Connected)
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Servers (${profiles.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onTest, enabled = profiles.isNotEmpty() && !pings.testing) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (pings.testing) "Testing..." else "Test all")
                }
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
                        "(vless, vmess, trojan, ss, hysteria2, WireGuard .conf, or a subscription URL).",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(sorted, key = { it.id }) { profile ->
                        val isCurrent = (state as? VpnState.Connected)?.profileId == profile.id
                        ProfileRow(
                            profile = profile,
                            isCurrent = isCurrent,
                            ping = pings.ms[profile.id],
                            onUse = { onConnect(profile.id) },
                            onDelete = { ProfileStore.remove(profile.id) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddDialog(onDismiss = { showAdd = false })
    }
}

// ------------------------------------------------------------------- Hero

@Composable
private fun PowerButton(state: VpnState, enabled: Boolean, onClick: () -> Unit) {
    val target = when (state) {
        is VpnState.Connected -> StatusGreen
        is VpnState.Connecting -> StatusAmber
        is VpnState.Failed -> MaterialTheme.colorScheme.error
        VpnState.Disconnected -> MaterialTheme.colorScheme.primary
    }
    val color by animateColorAsState(target, tween(500), label = "buttonColor")
    val disc = MaterialTheme.colorScheme.surface

    val transition = rememberInfiniteTransition(label = "hero")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe",
    )
    val connecting = state is VpnState.Connecting
    val connected = state is VpnState.Connected

    Box(
        modifier = Modifier
            .size(160.dp)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            val c = center
            if (connecting) {
                drawCircle(
                    color = color.copy(alpha = (1f - pulse) * 0.5f),
                    radius = r * (0.62f + 0.38f * pulse),
                    center = c,
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
            if (connected) {
                drawCircle(color = color.copy(alpha = 0.14f), radius = r * 0.98f * breathe, center = c)
                drawCircle(color = color.copy(alpha = 0.10f), radius = r * 0.80f * breathe, center = c)
            }
            val main = r * 0.58f
            drawCircle(color = disc, radius = main, center = c)
            drawCircle(color = color, radius = main, center = c, style = Stroke(width = 4.dp.toPx()))

            // The power symbol.
            val ir = main * 0.42f
            val w = 5.dp.toPx()
            drawArc(
                color = color,
                startAngle = -60f,
                sweepAngle = 300f,
                useCenter = false,
                topLeft = Offset(c.x - ir, c.y - ir),
                size = Size(ir * 2, ir * 2),
                style = Stroke(width = w, cap = StrokeCap.Round),
            )
            drawLine(
                color = color,
                start = Offset(c.x, c.y - ir * 1.15f),
                end = Offset(c.x, c.y - ir * 0.1f),
                strokeWidth = w,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun StatusText(state: VpnState, hasServers: Boolean) {
    val title: String
    val subtitle: String
    val color: Color
    when (state) {
        is VpnState.Disconnected -> {
            title = "Not connected"
            subtitle = if (hasServers) "Tap the button: Smart Connect picks the fastest server" else "Add a server to start"
            color = MaterialTheme.colorScheme.onSurfaceVariant
        }
        is VpnState.Connecting -> {
            title = "Connecting"
            subtitle = state.step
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
    AnimatedContent(
        targetState = title to subtitle,
        transitionSpec = {
            (slideInVertically { it / 3 } + fadeIn(tween(250))) togetherWith fadeOut(tween(150))
        },
        label = "status",
    ) { (t, s) ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(t, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.SemiBold)
            Text(
                s,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun StatsCard() {
    val traffic by VpnStatus.traffic.collectAsStateWithLifecycle()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Stat("Download", Format.speed(traffic.downSpeed), "Total " + Format.bytes(traffic.downTotal), Modifier.weight(1f))
            Stat("Upload", Format.speed(traffic.upSpeed), "Total " + Format.bytes(traffic.upTotal), Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stat(label: String, speed: String, total: String, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(speed, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(total, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LocationCard() {
    val ip by VpnStatus.ip.collectAsStateWithLifecycle()
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(targetState = ip, label = "ip", modifier = Modifier.weight(1f)) { details ->
                if (details == null) {
                    Text(
                        "Finding your VPN location...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(IpInfo.flag(details.countryCode).ifEmpty { "?" }, fontSize = 28.sp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                listOf(details.country, details.city).filter { it.isNotEmpty() }.joinToString(", "),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                listOf(details.ip, details.isp).filter { it.isNotEmpty() }.joinToString("  -  "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareCard(connected: Boolean) {
    val share by ShareSettings.state.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var ips by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(share.enabled, connected) {
        if (share.enabled) ips = withContext(Dispatchers.IO) { localAddresses() }
    }
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Share over hotspot", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Other phones use this VPN without any app",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = share.enabled, onCheckedChange = {
                    ShareSettings.setEnabled(it)
                    if (connected) {
                        Toast.makeText(context, "Applies the next time you connect", Toast.LENGTH_SHORT).show()
                    }
                })
            }
            AnimatedVisibility(visible = share.enabled) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    Text(
                        "1. Turn on your phone's hotspot.\n" +
                            "2. On the other phone, join that Wi-Fi, open its settings, set Proxy to Manual and enter:",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(6.dp))
                    val host = ips.firstOrNull() ?: "(turn on hotspot / Wi-Fi)"
                    val details = "Host: $host\nPort: ${share.port}\nUser: ${share.user}\nPassword: ${share.pass}"
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            details,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(10.dp).fillMaxWidth(),
                        )
                    }
                    if (ips.size > 1) {
                        Text(
                            "Other addresses of this phone: " + ips.drop(1).joinToString(", "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row {
                        TextButton(onClick = { clipboard.setText(AnnotatedString(details)) }) { Text("Copy") }
                        TextButton(onClick = { ShareSettings.newPassword() }) { Text("New password") }
                    }
                    Text(
                        "Works only while the VPN is connected. Keep the password private.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** This phone's own IPv4 addresses on Wi-Fi / hotspot networks (not the VPN or mobile data). */
private fun localAddresses(): List<String> = try {
    java.net.NetworkInterface.getNetworkInterfaces().toList()
        .filter { it.isUp && !it.isLoopback && !it.name.startsWith("tun") && !it.name.startsWith("rmnet") }
        .flatMap { it.inetAddresses.toList() }
        .filterIsInstance<java.net.Inet4Address>()
        .filter { it.isSiteLocalAddress }
        .mapNotNull { it.hostAddress }
        .filter { it != "172.19.0.1" }
        .distinct()
} catch (e: Exception) {
    emptyList()
}

// ------------------------------------------------------------ Server list

@Composable
private fun ProfileRow(
    profile: Profile,
    isCurrent: Boolean,
    ping: Int?,
    onUse: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container by animateColorAsState(
        if (isCurrent) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        tween(400),
        label = "rowColor",
    )
    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onUse),
        colors = CardDefaults.cardColors(containerColor = container),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(profile.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    profile.protocol.uppercase() + if (isCurrent) "  -  in use" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCurrent) StatusGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PingBadge(ping)
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
        }
    }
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
