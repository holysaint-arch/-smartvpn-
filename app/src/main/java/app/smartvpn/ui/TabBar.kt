package app.smartvpn.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Bottom navigation: Eternal (home), Locations (servers), Stats, Settings. */
@Composable
fun EternalTabBar(selected: String, onSelect: (String) -> Unit) {
    val palette = LocalPalette.current
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.highlight.copy(alpha = 0.12f)),
        modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabItem("Eternal", selected == "home", { onSelect("home") }) { tint ->
                Icon(Icons.Filled.Home, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
            TabItem("Locations", selected == "plans", { onSelect("plans") }) { tint ->
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
            TabItem("Stats", selected == "stats", { onSelect("stats") }) { tint -> BarsIcon(tint) }
            TabItem("Settings", selected == "settings", { onSelect("settings") }) { tint ->
                Icon(Icons.Filled.Settings, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun RowScope.TabItem(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val palette = LocalPalette.current
    val tint = if (isSelected) palette.onGlow else palette.muted
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(22.dp))
            .background(if (isSelected) palette.glow else Color.Transparent)
            .semantics { selected = isSelected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon(tint)
        Text(label, color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Three rising bars; the core icon set has no chart icon. */
@Composable
private fun BarsIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width / 5f
        val heights = listOf(0.45f, 0.75f, 1f)
        heights.forEachIndexed { i, hFrac ->
            val h = size.height * hFrac * 0.9f
            drawRoundRect(
                color = tint,
                topLeft = Offset(w * (i * 1.6f + 0.2f), size.height - h),
                size = Size(w, h),
                cornerRadius = CornerRadius(w / 2f, w / 2f),
            )
        }
    }
}
