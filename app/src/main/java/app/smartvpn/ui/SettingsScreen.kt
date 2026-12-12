package app.smartvpn.ui

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.smartvpn.data.AppSettings
import app.smartvpn.data.ProfileStore
import app.smartvpn.data.IpMode
import app.smartvpn.data.ShareSettings
import app.smartvpn.data.UserPrefs
import app.smartvpn.data.looksLikeDns
import app.smartvpn.data.TransportMode
import app.smartvpn.data.transports
import app.smartvpn.vpn.VpnState
import app.smartvpn.vpn.VpnStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(onBack: () -> Unit, onAddTile: (() -> Unit)?) {
    val settings by AppSettings.state.collectAsStateWithLifecycle()
    val profiles by ProfileStore.profiles.collectAsStateWithLifecycle()
    val state by VpnStatus.state.collectAsStateWithLifecycle()
    val prefs by UserPrefs.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Surface(modifier = Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color.Transparent) {
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // ---- Appearance (first: mode, themes, then font)
                item {
                    Section("Mode", "Light or dark. The sphere keeps the same shape and motion in both.") {
                        app.smartvpn.data.ThemeMode.entries.forEach { m ->
                            OptionRow(
                                selected = prefs.mode == m,
                                label = m.label,
                                hint = if (m == app.smartvpn.data.ThemeMode.SYSTEM) "Switches with your phone's setting" else null,
                                onClick = { UserPrefs.edit { it.copy(mode = m) } },
                            )
                        }
                    }
                }
                item {
                    val showDark = !LocalPalette.current.isLight
                    Section("Themes", "Applies at once and is kept when you close the app.") {
                        app.smartvpn.data.AppTheme.entries.forEach { theme ->
                            val pal = paletteFor(theme, showDark)
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { UserPrefs.edit { it.copy(theme = theme) } }.padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = prefs.theme == theme, onClick = { UserPrefs.edit { it.copy(theme = theme) } })
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(theme.label)
                                    Text(theme.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                listOf(pal.background, pal.surface, pal.glow).forEach { c ->
                                    Surface(
                                        color = c,
                                        shape = RoundedCornerShape(50),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)),
                                        modifier = Modifier.padding(start = 6.dp).size(20.dp),
                                    ) { }
                                }
                            }
                        }
                    }
                }
                item {
                    val hasMontreal = remember { fontAvailable(context) }
                    Section("Font", "Choose the typeface used across the app.") {
                        OptionRow(
                            selected = !prefs.systemFont,
                            label = APP_FONT_NAME,
                            hint = if (hasMontreal) "Default" else "Font files are not installed yet, so the system font is showing",
                            onClick = { UserPrefs.edit { it.copy(systemFont = false) } },
                        )
                        OptionRow(
                            selected = prefs.systemFont,
                            label = "System font",
                            hint = "Your phone's own font",
                            onClick = { UserPrefs.edit { it.copy(systemFont = true) } },
                        )
                    }
                }

                // ---- Connection type
                item {
                    Section("Connection type", "Smart Connect only uses servers of this kind.") {
                        TransportMode.entries.forEach { mode ->
                            OptionRow(
                                selected = settings.transport == mode,
                                label = mode.label,
                                hint = when (mode) {
                                    TransportMode.AUTO -> "Use every server (recommended)"
                                    TransportMode.TCP -> "VLESS, VMess, Trojan, Shadowsocks, OpenVPN-TCP. Slower, but passes strict networks."
                                    TransportMode.UDP -> "Hysteria2, WireGuard, Shadowsocks, OpenVPN-UDP. Faster, but some networks block it."
                                },
                                onClick = { AppSettings.setTransport(mode) },
                            )
                        }
                    }
                }

                // ---- Timeout
                item {
                    Section("Connection time limit", "How long the app keeps looking for a working server.") {
                        AppSettings.timeoutChoices.forEach { (seconds, label) ->
                            OptionRow(
                                selected = settings.timeoutSec == seconds,
                                label = label,
                                hint = if (seconds == 0) "Never gives up until you press disconnect" else null,
                                onClick = { AppSettings.setTimeout(seconds) },
                            )
                        }
                    }
                }

                // ---- Custom DNS
                item {
                    var dns by remember { mutableStateOf(prefs.customDns) }
                    val valid = looksLikeDns(dns)
                    Section("Custom DNS", "Leave empty for automatic DNS. Applies the next time you connect.") {
                        OutlinedTextField(
                            value = dns,
                            onValueChange = {
                                dns = it
                                if (looksLikeDns(it)) UserPrefs.edit { p -> p.copy(customDns = it.trim()) }
                            },
                            singleLine = true,
                            isError = !valid,
                            label = { Text("For example 8.8.8.8 or https://dns.google/dns-query") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (!valid) {
                            Text("That is not an IP address or a DNS link", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        } else if (dns.isNotBlank()) {
                            Text(
                                "Custom DNS is on, so the blocking options below are not used.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // ---- Blocking
                item {
                    Section("Protection", "Blocks by using a filtering DNS server. Apps that bring their own private DNS can get around it.") {
                        SwitchRow("Ad blocker", "Hides most ads in apps and websites", prefs.blockAds) { v -> UserPrefs.edit { it.copy(blockAds = v) } }
                        SwitchRow("Block trackers", "Stops known tracking and analytics domains", prefs.blockTrackers) { v -> UserPrefs.edit { it.copy(blockTrackers = v) } }
                        SwitchRow("Block adult sites", "Uses a family-safe DNS (also blocks ads and malware)", prefs.blockAdult) { v -> UserPrefs.edit { it.copy(blockAdult = v) } }
                        SwitchRow("Block malicious sites", "Blocks known malware and phishing domains", prefs.blockMalicious) { v -> UserPrefs.edit { it.copy(blockMalicious = v) } }
                        Text(
                            "Applies the next time you connect.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // ---- Kill switch
                item {
                    Section("Kill switch", "If the VPN drops, block the internet instead of letting data leave unprotected.") {
                        SwitchRow("Block traffic when the VPN fails", "Internet stays blocked until you reconnect or disconnect", prefs.killSwitch) { v ->
                            UserPrefs.edit { it.copy(killSwitch = v) }
                        }
                        Text(
                            "For the strongest protection (also between automatic retries and after a reboot) turn on Android's own " +
                                "\"Always-on VPN\" and \"Block connections without VPN\" for ETERNAL.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = {
                            try {
                                context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (e: Exception) {
                                Toast.makeText(context, "Open Android Settings > Network > VPN", Toast.LENGTH_LONG).show()
                            }
                        }) { Text("Open Android VPN settings") }
                    }
                }

                // ---- IP version
                item {
                    Section("IP version", "Which kind of internet address websites are reached with.") {
                        IpMode.entries.forEach { mode ->
                            OptionRow(
                                selected = prefs.ipMode == mode,
                                label = mode.label,
                                hint = mode.hint,
                                onClick = { UserPrefs.edit { it.copy(ipMode = mode) } },
                            )
                        }
                    }
                }

                // ---- Fallback
                item {
                    Section("If your pick fails", "The config you select is never replaced.") {
                        SwitchRow(
                            "Use the fastest config instead",
                            "The app tells you when it connects to a different config",
                            prefs.fallback,
                        ) { v -> UserPrefs.edit { it.copy(fallback = v) } }
                    }
                }

                // ---- Hotspot
                item { ShareCard(connected = state is VpnState.Connected) }

                // ---- Quick tile
                item {
                    Section("Quick button", "Connect from the swipe-down panel with one tap.") {
                        if (onAddTile != null) {
                            TextButton(onClick = onAddTile) { Text("Add ETERNAL to quick settings") }
                        } else {
                            Text(
                                "Swipe down twice, tap the pencil, and drag the ETERNAL tile into the panel.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                // ---- About
                item {
                    val version = remember {
                        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
                    }
                    Section("About ETERNAL", "Version $version. Logs can be exported from the profile page.") { }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun Section(title: String, subtitle: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun OptionRow(selected: Boolean, label: String, hint: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(modifier = Modifier.weight(1f)) {
            Text(label)
            if (hint != null) {
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun ShareCard(connected: Boolean) {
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

