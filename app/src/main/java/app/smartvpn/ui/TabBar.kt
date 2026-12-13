package app.smartvpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
 * The bottom dock: a rounded frosted pill with Home, Locations, Activity and Settings.
 * The selected item gets a soft white fill.
 */
@Composable
fun EternalTabBar(selected: String, onSelect: (String) -> Unit) {
    val dock = RoundedCornerShape(50)
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(dock)
                .glassDock(dock)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabItem("Home", LineIcons.Home, selected == "home") { onSelect("home") }
            TabItem("Locations", LineIcons.Globe, selected == "plans") { onSelect("plans") }
            TabItem("Activity", LineIcons.Pulse, selected == "stats") { onSelect("stats") }
            TabItem("Settings", LineIcons.Gear, selected == "settings") { onSelect("settings") }
        }
    }
}

@Composable
private fun RowScope.TabItem(label: String, icon: List<IconStroke>, isSelected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val pill = RoundedCornerShape(50)
    val tint = if (isSelected) palette.text else palette.text.copy(alpha = 0.60f)
    Row(
        modifier = Modifier
            .weight(1f)
            .clip(pill)
            .background(if (isSelected) Color.White.copy(alpha = 0.14f) else Color.Transparent, pill)
            .semantics { selected = isSelected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(icon, tint = tint, size = 16.dp, strokeWidth = 1.5f)
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            color = tint,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}
