package app.smartvpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Bottom navigation of the Signal design: Eternal (home), Locations (servers), Stats, Settings.
 * The selected destination gets a soft accent pill behind its icon.
 */
@Composable
fun EternalTabBar(selected: String, onSelect: (String) -> Unit) {
    val palette = LocalPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background.copy(alpha = 0.95f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(if (palette.isLight) palette.text.copy(alpha = 0.08f) else palette.highlight.copy(alpha = 0.07f)),
        )
        Row(
            modifier = Modifier
                .navigationBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabItem("Eternal", LineIcons.Eternal, selected == "home") { onSelect("home") }
            TabItem("Locations", LineIcons.Globe, selected == "plans") { onSelect("plans") }
            TabItem("Stats", LineIcons.Pulse, selected == "stats") { onSelect("stats") }
            TabItem("Settings", LineIcons.Sliders, selected == "settings") { onSelect("settings") }
        }
    }
}

@Composable
private fun RowScope.TabItem(label: String, icon: List<IconStroke>, isSelected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val pill = RoundedCornerShape(50)
    // On a pale page the pink highlight would vanish, so the accent itself is the icon color there.
    val iconTint = when {
        !isSelected -> palette.muted
        palette.isLight -> palette.glow
        else -> palette.highlight
    }
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(16.dp))
            .semantics { selected = isSelected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(pill)
                .background(if (isSelected) palette.glow.copy(alpha = 0.20f) else Color.Transparent, pill)
                .border(1.dp, if (isSelected) palette.glow.copy(alpha = 0.35f) else Color.Transparent, pill)
                .padding(horizontal = 14.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(icon, tint = iconTint, size = 17.dp, strokeWidth = if (isSelected) 1.85f else 1.75f)
        }
        Text(
            label,
            color = if (isSelected) palette.text else palette.muted,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
