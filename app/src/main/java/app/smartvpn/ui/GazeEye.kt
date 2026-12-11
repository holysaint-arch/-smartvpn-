package app.smartvpn.ui

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.smartvpn.data.AppTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * ETERNAL's connection control: a dark, smoked-glass vessel containing a turbulent
 * molten-energy core. The outer shell stays dark; colour and light are concentrated
 * inside the object. The same control remains legible in every connection state.
 */
@Composable
fun GazeEye(
    openness: Float,
    connecting: Boolean,
    palette: Palette,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit = {},
) {
    val phase = rememberLiquidPhase()
    val description = if (openness > 0.5f || connecting) "Disconnect" else "Connect"
    Canvas(
        modifier = modifier
            .size(224.dp)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = description,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
    ) {
        drawLiquidGlass(phase.value, openness, connecting, palette)
    }
}

@Composable
private fun rememberLiquidPhase(): State<Float> {
    val context = LocalContext.current
    val animationsDisabled = remember {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
    if (animationsDisabled) return remember { mutableStateOf(0.35f) }
    val transition = rememberInfiniteTransition(label = "liquidGlass")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "liquidPhase",
    )
}

private fun DrawScope.drawLiquidGlass(
    phase: Float,
    openness: Float,
    connecting: Boolean,
    palette: Palette,
) {
    val side = size.minDimension
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = side * 0.465f
    val active = openness.coerceIn(0f, 1f)
    val pulse = if (connecting) 0.5f + 0.5f * sin(phase * 2.4f) else if (active > 0.5f) 1f else 0.30f

    val (molten, deep, hot, rimCool) = when (palette.theme) {
        AppTheme.HANA -> listOf(Color(0xFFFF5428), Color(0xFF650B0A), Color(0xFFFFC078), Color(0xFFB7B6D7))
        AppTheme.SHAPA -> listOf(Color(0xFF16A6B6), Color(0xFF07304B), Color(0xFFB5F8E8), Color(0xFF8DAFCB))
        AppTheme.SARA -> listOf(Color(0xFFFFC026), Color(0xFF6D3108), Color(0xFFFFFFA0), Color(0xFFB9C9D7))
        AppTheme.AYTAN -> listOf(Color(0xFF91A9C3), Color(0xFF263B56), Color(0xFFFFFFFF), Color(0xFFDCE7F4))
    }

    // Restrained contact shadow: the object, not the whole screen, owns the light.
    drawCircle(
        brush = Brush.radialGradient(
            0f to molten.copy(alpha = 0.13f * pulse),
            0.58f to deep.copy(alpha = 0.07f * pulse),
            1f to Color.Transparent,
            center = c,
            radius = r * 1.28f,
        ),
        radius = r * 1.28f,
        center = c,
    )

    // Thick smoked-glass body.
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color(0xFF050507),
            0.57f to Color(0xFF101116),
            0.82f to Color(0xFF242630),
            0.94f to Color(0xFF090A10),
            1f to Color(0xFF020204),
            center = Offset(c.x - r * 0.28f, c.y - r * 0.38f),
            radius = r * 1.55f,
        ),
        radius = r,
        center = c,
    )

    val glassClip = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c.x-r, c.y-r, c.x+r, c.y+r)) }
    val coreRadius = r * (0.67f + 0.025f * active)
    clipPath(glassClip) {
        // Molten core: layered light, dark liquid folds and a bright internal source.
        drawCircle(
            brush = Brush.radialGradient(
                0f to hot.copy(alpha = 0.98f * pulse),
                0.23f to molten.copy(alpha = 0.98f * pulse),
                0.62f to deep.copy(alpha = 0.96f * pulse),
                0.88f to Color(0xFF170807),
                1f to Color.Transparent,
                center = Offset(c.x - coreRadius * 0.08f, c.y - coreRadius * 0.10f),
                radius = coreRadius,
            ),
            radius = coreRadius,
            center = c,
        )

        // Asymmetric molten folds. Each ribbon bends through the core like a viscous
        // current; their paths are intentionally offset and irregular rather than concentric.
        for (i in 0..3) {
            val drift = phase * (if (i % 2 == 0) 0.10f else -0.075f)
            val offsetX = sin(drift + i * 1.7f) * coreRadius * 0.12f
            val offsetY = cos(drift * 0.8f + i) * coreRadius * 0.10f
            val ribbon = Path().apply {
                moveTo(c.x - coreRadius * 0.82f + offsetX, c.y - coreRadius * (0.38f - i * 0.06f) + offsetY)
                cubicTo(
                    c.x - coreRadius * 0.30f, c.y - coreRadius * (0.88f - i * 0.08f) + offsetY,
                    c.x + coreRadius * 0.10f, c.y - coreRadius * (0.10f + i * 0.10f),
                    c.x + coreRadius * 0.80f - offsetX, c.y - coreRadius * (0.50f - i * 0.04f),
                )
                cubicTo(
                    c.x + coreRadius * 0.42f, c.y + coreRadius * (0.12f + i * 0.12f),
                    c.x - coreRadius * 0.08f, c.y + coreRadius * (0.78f - i * 0.08f) + offsetY,
                    c.x - coreRadius * 0.82f + offsetX, c.y + coreRadius * (0.24f + i * 0.06f),
                )
                close()
            }
            drawPath(
                ribbon,
                brush = Brush.linearGradient(
                    0f to hot.copy(alpha = (0.18f + 0.10f * pulse)),
                    0.42f to molten.copy(alpha = (0.62f * pulse)),
                    1f to deep.copy(alpha = 0.22f * pulse),
                    start = Offset(c.x - coreRadius, c.y - coreRadius),
                    end = Offset(c.x + coreRadius, c.y + coreRadius),
                ),
            )
            drawPath(
                ribbon,
                color = hot.copy(alpha = 0.30f * pulse),
                style = Stroke(width = side * 0.006f, cap = StrokeCap.Round),
            )
        }

        // Broken liquid highlights follow different curves, creating layered flow rather
        // than repeated horizontal bands.
        val currentOne = Path().apply {
            moveTo(c.x - coreRadius * 0.78f, c.y + coreRadius * 0.12f)
            cubicTo(
                c.x - coreRadius * 0.38f, c.y - coreRadius * 0.52f,
                c.x + coreRadius * 0.02f, c.y + coreRadius * 0.48f,
                c.x + coreRadius * 0.72f, c.y - coreRadius * 0.22f,
            )
        }
        val currentTwo = Path().apply {
            moveTo(c.x - coreRadius * 0.62f, c.y - coreRadius * 0.54f)
            cubicTo(
                c.x - coreRadius * 0.12f, c.y - coreRadius * 0.08f,
                c.x + coreRadius * 0.22f, c.y - coreRadius * 0.72f,
                c.x + coreRadius * 0.66f, c.y - coreRadius * 0.34f,
            )
        }
        drawPath(currentOne, color = hot.copy(alpha = 0.52f * pulse), style = Stroke(width = side * 0.010f, cap = StrokeCap.Round))
        drawPath(currentTwo, color = Color.White.copy(alpha = 0.20f * pulse), style = Stroke(width = side * 0.004f, cap = StrokeCap.Round))

        // Hot nucleus, intentionally small so the core retains depth rather than becoming a flat disc.
        drawCircle(
            brush = Brush.radialGradient(
                0f to Color.White.copy(alpha = 0.92f * pulse),
                0.24f to hot.copy(alpha = 0.90f * pulse),
                1f to Color.Transparent,
                center = Offset(c.x - coreRadius * 0.10f, c.y + coreRadius * 0.08f),
                radius = coreRadius * 0.25f,
            ),
            radius = coreRadius * 0.25f,
            center = Offset(c.x - coreRadius * 0.10f, c.y + coreRadius * 0.08f),
        )

        // Glass thickness and smoked reflections over the energy.
        drawCircle(
            brush = Brush.radialGradient(
                0f to Color.Transparent,
                0.66f to Color(0xFF050609).copy(alpha = 0.04f),
                0.84f to Color(0xFF030408).copy(alpha = 0.62f),
                1f to Color(0xFF020205).copy(alpha = 0.94f),
                center = c,
                radius = r,
            ),
            radius = r,
            center = c,
        )
    }

    // Cool, narrow specular rim and a few asymmetric glass reflections.
    drawCircle(
        color = rimCool.copy(alpha = 0.72f),
        radius = r,
        center = c,
        style = Stroke(width = side * 0.008f),
    )
    drawCircle(
        brush = Brush.sweepGradient(
            0f to Color.Transparent,
            0.12f to Color.White.copy(alpha = 0.76f),
            0.24f to rimCool.copy(alpha = 0.28f),
            0.48f to Color.Transparent,
            0.72f to Color.Transparent,
            0.88f to rimCool.copy(alpha = 0.42f),
            1f to Color.Transparent,
            center = c,
        ),
        radius = r * 0.985f,
        center = c,
        style = Stroke(width = side * 0.013f),
    )

    val reflection = Path().apply {
        moveTo(c.x - r * 0.58f, c.y - r * 0.48f)
        cubicTo(c.x - r * 0.22f, c.y - r * 0.78f, c.x + r * 0.25f, c.y - r * 0.76f, c.x + r * 0.57f, c.y - r * 0.48f)
    }
    drawPath(reflection, Color.White.copy(alpha = 0.18f), style = Stroke(width = side * 0.012f, cap = StrokeCap.Round))
    drawArc(
        color = rimCool.copy(alpha = 0.45f),
        startAngle = 108f,
        sweepAngle = 48f,
        useCenter = false,
        topLeft = Offset(c.x-r*0.91f, c.y-r*0.91f),
        size = androidx.compose.ui.geometry.Size(r*1.82f, r*1.82f),
        style = Stroke(width = side * 0.009f, cap = StrokeCap.Round),
    )
}
