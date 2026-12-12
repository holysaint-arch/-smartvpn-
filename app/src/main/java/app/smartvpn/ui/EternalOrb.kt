package app.smartvpn.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.ImageDecoder
import android.os.Build
import android.view.View
import android.widget.ImageView
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * ETERNAL's centerpiece: a smoky glass sphere, played from a pre-rendered transparent animation
 * (assets/orb/orb_<theme>.webp), with a halo, drifting specks and a ring of orbiting particles drawn around it.
 *
 * The animation files were made from the supplied orb video: the steady stretch, held at a constant size,
 * looped with a cross-fade, black turned into transparency and the colors mapped to each theme.
 *
 * [level] is the real connection state: 0.1 off, 0.6 connecting, 1 connected. It fades smoothly.
 * Motion runs only while [animate] is true. Disconnected, the sphere is a dim still picture and nothing
 * redraws, so it uses no battery. On Android 8 (no animated image support) the first frame is shown instead.
 * In light mode the sphere sits on a dark disc so it reads on a pale page.
 */
@Composable
fun EternalOrb(
    level: Float,
    animate: Boolean,
    palette: Palette,
    description: String,
    onClick: () -> Unit,
    orbSize: Dp,
    modifier: Modifier = Modifier,
) {
    val lit by animateFloatAsState(
        level.coerceIn(0f, 1f),
        tween(1600, easing = FastOutSlowInEasing),
        label = "orbLit",
    )

    // Seconds of motion for the particles. Wraps at 7200 s; every period below divides it, so there is no jump.
    var phase by remember { mutableStateOf(0f) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        var last = androidx.compose.runtime.withFrameNanos { it }
        while (true) {
            val now = androidx.compose.runtime.withFrameNanos { it }
            phase = (phase + (now - last) / 1_000_000_000f) % 7200f
            last = now
        }
    }

    val context = LocalContext.current
    val assetPath = "orb/orb_${palette.theme.name.lowercase(Locale.US)}.webp"
    val sphere by produceState<Drawable?>(initialValue = null, assetPath) {
        value = withContext(Dispatchers.IO) { loadOrbDrawable(context, assetPath) }
    }

    Box(modifier = modifier.size(orbSize), contentAlignment = Alignment.Center) {
        val loaded = sphere != null
        Canvas(modifier = Modifier.matchParentSize()) { drawBehind(lit, phase, palette, loaded) }

        sphere?.let { drawable ->
            AndroidView(
                modifier = Modifier
                    .size(orbSize * SPHERE_IMAGE_FRACTION)
                    .graphicsLayer {
                        val breathe = if (animate) 0.012f * sin(2f * PI.toFloat() * phase / 4f) else 0f
                        alpha = 0.28f + 0.72f * lit
                        scaleX = 0.95f + 0.05f * lit + breathe
                        scaleY = 0.95f + 0.05f * lit + breathe
                    },
                factory = { ctx ->
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }
                },
                update = { view ->
                    if (view.drawable !== drawable) view.setImageDrawable(drawable)
                    setAnimating(drawable, animate)
                },
            )
        }

        Canvas(modifier = Modifier.matchParentSize()) { drawInFront(lit, phase, palette) }

        // One transparent layer on top takes the taps, so the tap works whatever the views below do.
        Box(
            modifier = Modifier
                .matchParentSize()
                .semantics { contentDescription = description }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                ),
        )
    }
}

// ------------------------------------------------------------------ Loading and playing the animation

/** In the animation files the sphere's diameter is 80% of the image, and it should be about 62% of the orb area. */
private const val SPHERE_IMAGE_FRACTION = 0.775f

/** The sphere's radius as a fraction of the orb area. */
private const val SPHERE_RADIUS = 0.31f

private fun loadOrbDrawable(context: Context, path: String): Drawable? = try {
    if (Build.VERSION.SDK_INT >= 28) {
        decodeAnimated(context, path)
    } else {
        context.assets.open(path).use { BitmapFactory.decodeStream(it) }
            ?.let { BitmapDrawable(context.resources, it) }
    }
} catch (e: Throwable) {
    null
}

@RequiresApi(28)
private fun decodeAnimated(context: Context, path: String): Drawable {
    val drawable = ImageDecoder.decodeDrawable(ImageDecoder.createSource(context.assets, path))
    if (drawable is AnimatedImageDrawable) drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
    return drawable
}

private fun setAnimating(drawable: Drawable, run: Boolean) {
    if (Build.VERSION.SDK_INT >= 28) setAnimating28(drawable, run)
}

@RequiresApi(28)
private fun setAnimating28(drawable: Drawable, run: Boolean) {
    if (drawable !is AnimatedImageDrawable) return
    if (run) {
        if (!drawable.isRunning) drawable.start()
    } else if (drawable.isRunning) {
        drawable.stop()
    }
}

// ------------------------------------------------------------------ Fixed random layout (same on every frame)

private class Particle(val t0: Float, val jitter: Float, val size: Float, val speed: Float, val alpha: Float)

private class Speck(val x: Float, val y: Float, val size: Float, val phase: Float)

private val ringParticles: List<Particle> = Random(7).let { r ->
    List(72) {
        Particle(
            t0 = r.nextFloat(),
            jitter = (r.nextFloat() - 0.5f) * 0.07f,
            size = 0.6f + r.nextFloat() * 1.5f,
            speed = 0.8f + r.nextFloat() * 0.4f,
            alpha = 0.35f + r.nextFloat() * 0.65f,
        )
    }
}

private val specks: List<Speck> = Random(11).let { r ->
    List(26) { Speck(r.nextFloat(), r.nextFloat(), 0.5f + r.nextFloat() * 1.0f, r.nextFloat()) }
}

// ------------------------------------------------------------------ Drawing around the sphere

/** Halo, specks, the dark disc under the sphere (light mode) and the far half of the particle ring. */
private fun DrawScope.drawBehind(lit: Float, phase: Float, p: Palette, sphereLoaded: Boolean) {
    val s = size.minDimension
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = s * SPHERE_RADIUS
    val dim = 0.18f + 0.82f * lit
    val breathe = 1f + 0.03f * sin(2f * PI.toFloat() * phase / 4f)

    val haloR = r * 1.75f * breathe
    drawCircle(
        brush = Brush.radialGradient(
            0f to p.orbHalo.copy(alpha = 0.34f * dim),
            0.6f to p.orbHalo.copy(alpha = 0.10f * dim),
            1f to Color.Transparent,
            center = c,
            radius = haloR,
        ),
        radius = haloR,
        center = c,
    )

    for (sp in specks) {
        val tw = 0.2f + 0.6f * abs(sin(2f * PI.toFloat() * (phase / 8f + sp.phase)))
        drawCircle(
            color = p.orbSpark.copy(alpha = (tw * lit * 0.8f).coerceIn(0f, 1f)),
            radius = sp.size * 1.dp.toPx(),
            center = Offset(c.x + (sp.x - 0.5f) * s, c.y + (sp.y - 0.5f) * s),
        )
    }

    // The animation is light on dark. In light mode it needs a dark glass disc under it.
    if (p.isLight) drawCircle(color = p.orbBase.copy(alpha = 0.96f), radius = r * 0.97f, center = c)
    // If the animation could not be loaded, a plain dim disc keeps the layout from looking broken.
    if (!sphereLoaded && !p.isLight) drawCircle(color = p.orbDeep.copy(alpha = 0.6f), radius = r * 0.9f, center = c)

    drawRing(c, r, phase, lit, p, front = false)
}

private fun DrawScope.drawInFront(lit: Float, phase: Float, p: Palette) {
    val s = size.minDimension
    val c = Offset(size.width / 2f, size.height / 2f)
    drawRing(c, s * SPHERE_RADIUS, phase, lit, p, front = true)
}

private fun DrawScope.drawRing(c: Offset, r: Float, phase: Float, lit: Float, p: Palette, front: Boolean) {
    val a = r * 1.6f
    val b = r * 0.5f
    val tilt = -18f * PI.toFloat() / 180f
    val ct = cos(tilt)
    val st = sin(tilt)
    val tau = 2f * PI.toFloat()

    if (front) {
        // the thin orbit line, drawn once with the near half
        rotate(degrees = -18f, pivot = c) {
            drawOval(
                color = p.orbSpark.copy(alpha = 0.16f * (0.2f + 0.8f * lit)),
                topLeft = Offset(c.x - a, c.y - b),
                size = Size(a * 2f, b * 2f),
                style = Stroke(width = 0.8.dp.toPx()),
            )
        }
    }

    for (pt in ringParticles) {
        val angle = tau * (pt.t0 + phase * pt.speed / 60f)
        val ex = (a * (1f + pt.jitter)) * cos(angle)
        val ey = (b * (1f + pt.jitter * 2f)) * sin(angle)
        val isFront = ey >= 0f
        if (isFront != front) continue
        val x = c.x + ex * ct - ey * st
        val y = c.y + ex * st + ey * ct
        val fade = if (front) 1f else 0.55f
        drawCircle(
            color = p.orbSpark.copy(alpha = (pt.alpha * (0.2f + 0.8f * lit) * fade).coerceIn(0f, 1f)),
            radius = pt.size * 1.dp.toPx(),
            center = Offset(x, y),
        )
    }
}
