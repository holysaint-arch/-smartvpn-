package app.smartvpn.ui

import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The bottom bar: exactly three tabs, Home, Stats and Settings. The selected one is full ink, the others dim grey. */
@Composable
fun EternalTabBar(selected: String, onSelect: (String) -> Unit) {
    val p = LocalPalette.current
    Column(
        Modifier.fillMaxWidth().background(
            Brush.verticalGradient(listOf(p.dockTop, p.dockBottom)),
        ),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.lineBase.copy(alpha = if (p.dark) 0.14f else 0.10f)))
        Row(
            modifier = Modifier
                .navigationBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabItem("HOME", LineIcons.Rings, selected == "home") { onSelect("home") }
            TabItem("STATS", LineIcons.Trend, selected == "stats") { onSelect("stats") }
            TabItem("SETTINGS", LineIcons.Gear, selected == "settings") { onSelect("settings") }
        }
    }
}

@Composable
private fun RowScope.TabItem(label: String, icon: List<IconStroke>, isSelected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val tint = if (isSelected) p.text else p.faint
    Column(
        modifier = Modifier
            .semantics { selected = isSelected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LineIcon(icon, tint = tint, size = 18.dp, strokeWidth = 1.4f)
        Text(label, color = tint, fontSize = 9.5.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.5.sp, maxLines = 1)
    }
}
