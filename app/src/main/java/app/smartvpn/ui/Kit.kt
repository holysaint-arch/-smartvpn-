package app.smartvpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The shared pieces of the black-and-white design (dark or light): one card, one row, one switch, one button, one sheet.

// Colors that depend on the mode are read from the palette (LocalPalette), never written here as fixed values.
private val Mono = FontFamily.Monospace

/** The small outlined tag next to a title (a state, a count, a version). */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(4.dp)
    Text(
        text,
        color = LocalPalette.current.muted,
        fontSize = 9.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.3.sp,
        maxLines = 1,
        modifier = modifier.clip(shape).border(1.dp, LocalPalette.current.hairline, shape).padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

/** The top bar of Stats, Settings, Locations and Profile: a title, an optional tag, and an optional back button. */
@Composable
fun SubpageHeader(
    title: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalPalette.current
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .semantics { contentDescription = "Back" }
                        .clickable(role = Role.Button, onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) { Text("‹", color = palette.text, fontSize = 24.sp) }
                Spacer(Modifier.width(6.dp))
            }
            Text(title, color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 3.sp, modifier = Modifier.weight(1f))
            if (badge != null) {
                Tag(badge)
                Spacer(Modifier.width(8.dp))
            }
            trailing?.invoke()
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.hairline))
    }
}

/** Two to four tabs inside a page. The selected one is raised with a border. */
@Composable
fun SegmentedBar(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    // A glass pill track; the selected tab is a raised pill with a border.
    val p = LocalPalette.current
    val track = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier.fillMaxWidth().clip(track).glass(track).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            val inner = RoundedCornerShape(999.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(inner)
                    .then(
                        if (on) Modifier
                            .background(
                                Brush.linearGradient(
                                    0f to p.selectedFillA,
                                    1f to p.selectedFillB,
                                ),
                                inner,
                            )
                            .border(1.dp, p.selectedBorder, inner)
                        else Modifier,
                    )
                    .semantics { contentDescription = label }
                    .clickable(role = Role.Tab, onClick = { onSelect(i) })
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (on) p.selectedText else p.muted,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.3.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** A matte card with a hairline border. */
@Composable
fun MatteCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(modifier = modifier.fillMaxWidth().clip(shape).glass(shape).padding(horizontal = 16.dp, vertical = 14.dp), content = content)
}

/** The group title above a card in Settings. */
@Composable
fun GroupLabel(text: String) {
    Text(
        text,
        color = LocalPalette.current.muted,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 2.sp,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp),
    )
}

/** One line of a settings group: a title, an optional hint, and whatever sits on the right. */
@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val palette = LocalPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.text, fontSize = 13.sp)
            if (hint != null) Text(hint, color = palette.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}

@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(LocalPalette.current.hairline))
}

/** The 40 x 22 switch of the design: a knob that slides, an outline that strengthens when on. */
@Composable
fun MonoSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 22.dp)
            .clip(shape)
            .background(if (checked) p.switchOnTrack else p.field, shape)
            .border(1.dp, if (checked) p.switchOnBorder else p.hairline, shape)
            .semantics { contentDescription = if (checked) "On" else "Off" }
            .clickable(role = Role.Switch, onClick = { onChange(!checked) }),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.padding(horizontal = 3.dp).size(16.dp).clip(CircleShape).background(if (checked) p.switchKnobOn else p.disabled))
    }
}

@Composable
fun SwitchRow(title: String, hint: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    SettingRow(title = title, hint = hint, onClick = { onChange(!checked) }) { MonoSwitch(checked, onChange) }
}

/** The current value on the right of a row that opens a choice sheet. */
@Composable
fun ValueText(text: String) {
    Text(text, color = LocalPalette.current.muted, fontSize = 11.sp, fontFamily = Mono, letterSpacing = 1.sp, maxLines = 1)
}

/** A button. [primary] is a solid ink fill with contrasting text; otherwise a hairline outline. */
@Composable
fun MonoButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false, enabled: Boolean = true) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(12.dp)
    val bg = if (primary) p.glow else p.fieldHigh
    val fg = if (primary) p.onGlow else p.text
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (enabled) bg else p.field, shape)
            .border(1.dp, if (primary) p.glow else p.hairline, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (enabled) fg else p.disabled,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.6.sp,
            maxLines = 1,
        )
    }
}

/** One choice inside a [ChoiceSheet]. */
@Composable
fun ChoiceRow(label: String, hint: String?, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable(role = Role.RadioButton, onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = if (selected) palette.text else palette.muted, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal)
            if (hint != null) Text(hint, color = palette.faint, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Box(
            Modifier.size(18.dp).clip(CircleShape).border(1.dp, if (selected) palette.text else palette.hairline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(8.dp).clip(CircleShape).background(palette.text))
        }
    }
}

/** A bottom sheet in glass (smoked on dark, frosted on light). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoiceSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    val top = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.Transparent,
        contentColor = p.text,
        shape = top,
        dragHandle = null,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(top)
                .background(
                    Brush.linearGradient(
                        0f to p.sheetA,
                        0.55f to p.sheetB,
                        1f to p.sheetC,
                        start = Offset.Zero,
                        end = Offset.Infinite,
                    ),
                )
                .drawBehind {
                    drawLine(p.sheetEdge, Offset(0f, 0.5f), Offset(size.width, 0.5f), strokeWidth = 1.dp.toPx())
                }
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Box(Modifier.padding(top = 12.dp, bottom = 10.dp).align(Alignment.CenterHorizontally).size(width = 36.dp, height = 3.dp).clip(RoundedCornerShape(2.dp)).background(p.sheetHandle))
            Text(title, color = p.text, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 2.sp, modifier = Modifier.padding(vertical = 10.dp, horizontal = 2.dp))
            content()
        }
    }
}
