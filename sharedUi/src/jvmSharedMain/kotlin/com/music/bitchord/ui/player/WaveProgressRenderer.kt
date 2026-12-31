package com.music.bitchord.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.settings.ProgressBarStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

val MoonwaveProgressAccent = Color(0xFFFF6B2C)
val MoonwaveProgressAccentSurface = Color(0xFF28150C)

/**
 * Shared interactive progress bar renderer for all 15 reconstructed
 * LooperMusic 3.3.5 progress styles (`Classic` through `Meadow`), with
 * real playback-driven wave phase animation, configurable unplayed track
 * opacity, tap-to-seek, drag scrubbing, and optional Automix window markers.
 */
@Composable
fun StyledProgressTrack(
    value: () -> Float,
    style: ProgressBarStyle,
    waveEnabled: Boolean,
    unplayedOpacity: Float,
    isPlaying: Boolean,
    reduceAnimation: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    seedKey: String = "",
    durationMs: Long = 0L,
    playedColor: Color = MoonwaveProgressAccent,
    unplayedBaseColor: Color = Color.White,
    thumbColor: Color = Color.White,
    transitionWindow: ClosedFloatingPointRange<Float>? = null,
    markerColor: Color = Color.White.copy(alpha = 0.5f),
    compact: Boolean = false,
    interactive: Boolean = true,
) {
    var dragging by remember { mutableStateOf(false) }
    var pointerVerticalPull by remember { mutableFloatStateOf(0f) }

    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)

    val phaseState = remember { mutableFloatStateOf(0f) }
    val animateWave = waveEnabled && isPlaying && !reduceAnimation
    LaunchedEffect(animateWave, style) {
        if (!animateWave) return@LaunchedEffect
        var lastNs = withFrameNanos { it }
        while (true) {
            val nowNs = withFrameNanos { it }
            val dtSec = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNs = nowNs
            // Wave travels right-to-left seamlessly along the track while playing.
            phaseState.floatValue = (phaseState.floatValue + dtSec * 4.4f) % (2f * PI.toFloat() * 16f)
        }
    }

    val waveStrength by animateFloatAsState(
        targetValue = if (waveEnabled) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "waveStrength",
    )
    val bowPullAnimated by animateFloatAsState(
        targetValue = if (dragging) pointerVerticalPull else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "bowPull",
    )
    val thumbScale by animateDpAsState(
        targetValue = when {
            compact -> 5.dp
            dragging -> 8.dp
            else -> 6.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "thumbRadius",
    )

    // Pre-allocated scratch Paths reused across frames (zero per-frame Path allocation).
    val scratchPath = remember { Path() }
    val scratchSecondaryPath = remember { Path() }
    val seedHash = remember(seedKey) {
        if (seedKey.isEmpty()) 0x51A7F9 else seedKey.hashCode()
    }

    val containerHeight = if (compact) 22.dp else 34.dp
    val canvasHeight = if (compact) 18.dp else 28.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(containerHeight)
            .then(
                if (!interactive) Modifier
                else Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        dragging = true
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val cy = size.height / 2f
                        pointerVerticalPull = ((down.position.y - cy) / cy).coerceIn(-1f, 1f)
                        latestOnChange((down.position.x / w).coerceIn(0f, 1f))

                        while (true) {
                            val event = awaitPointerEvent()
                            val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!pointer.pressed) {
                                pointer.consume()
                                break
                            }
                            if (pointer.positionChanged()) {
                                pointerVerticalPull = ((pointer.position.y - cy) / cy).coerceIn(-1f, 1f)
                                latestOnChange((pointer.position.x / w).coerceIn(0f, 1f))
                                pointer.consume()
                            }
                        }

                        dragging = false
                        pointerVerticalPull = 0f
                        latestOnFinished?.invoke()
                    }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(canvasHeight),
        ) {
            val fraction = value().coerceIn(0f, 1f)
            val opacity = unplayedOpacity.coerceIn(0.05f, 1.0f)
            val unplayedColor = unplayedBaseColor.copy(alpha = opacity)
            val phase = phaseState.floatValue
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val padX = if (compact) 4.dp.toPx() else 6.dp.toPx()
            val usableW = (w - padX * 2f).coerceAtLeast(1f)
            val progressX = padX + usableW * fraction
            val cy = h / 2f
            val thumbR = thumbScale.toPx()

            // Optional Automix upcoming transition window highlight under tracks
            transitionWindow?.let { win ->
                val sx = padX + usableW * win.start.coerceIn(0f, 1f)
                val ex = padX + usableW * win.endInclusive.coerceIn(0f, 1f)
                if (ex > sx) {
                    drawRoundRect(
                        color = markerColor.copy(alpha = 0.22f),
                        topLeft = Offset(sx, cy - 3.dp.toPx()),
                        size = Size(ex - sx, 6.dp.toPx()),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                    )
                }
            }

            when (style) {
                ProgressBarStyle.CLASSIC -> drawClassic(
                    padX, usableW, cy, progressX, fraction, phase, waveStrength,
                    dragging, compact, playedColor, unplayedColor, thumbColor, thumbR, scratchPath,
                )
                ProgressBarStyle.WAVEFORM -> drawWaveform(
                    padX, usableW, h, cy, progressX, phase, waveStrength, isPlaying,
                    seedHash, compact, playedColor, unplayedColor, thumbColor,
                )
                ProgressBarStyle.RHYTHM_WAVE -> drawRhythmWave(
                    padX, usableW, h, cy, progressX, phase, waveStrength,
                    seedHash, compact, playedColor, unplayedColor, thumbColor, thumbR, scratchPath,
                )
                ProgressBarStyle.SCALLOP -> drawScallop(
                    padX, usableW, h, cy, progressX, phase, waveStrength,
                    compact, playedColor, unplayedColor, thumbColor, thumbR, scratchPath, scratchSecondaryPath,
                )
                ProgressBarStyle.MORSE -> drawMorse(
                    padX, usableW, cy, progressX, phase, waveStrength,
                    seedHash, compact, playedColor, unplayedColor, thumbColor, thumbR,
                )
                ProgressBarStyle.STRETCH_PILL -> drawStretchPill(
                    padX, usableW, cy, progressX, phase, waveStrength, dragging,
                    compact, playedColor, unplayedColor, thumbColor, thumbR,
                )
                ProgressBarStyle.BOWED_STRING -> drawBowedString(
                    padX, usableW, h, cy, progressX, phase, waveStrength, bowPullAnimated,
                    compact, playedColor, unplayedColor, thumbColor, thumbR, scratchPath,
                )
                ProgressBarStyle.MARBLE -> drawMarble(
                    padX, usableW, h, cy, progressX, fraction, phase, waveStrength,
                    compact, playedColor, unplayedColor, thumbColor, thumbR, scratchPath, scratchSecondaryPath,
                )
                ProgressBarStyle.CONSTELLATION -> drawConstellation(
                    padX, usableW, h, cy, progressX, phase, waveStrength,
                    seedHash, compact, playedColor, unplayedColor, thumbColor, scratchPath,
                )
                ProgressBarStyle.TIDE -> drawTide(
                    padX, usableW, h, cy, progressX, phase, waveStrength,
                    compact, playedColor, unplayedColor, scratchPath,
                )
                ProgressBarStyle.CHAPTERS -> drawChapters(
                    padX, usableW, h, cy, progressX, phase, waveStrength,
                    durationMs, compact, playedColor, unplayedColor, thumbColor,
                )
                ProgressBarStyle.SKYLINE -> drawSkyline(
                    padX, usableW, h, progressX, phase, waveStrength,
                    seedHash, compact, playedColor, unplayedColor, thumbColor,
                )
                ProgressBarStyle.ZIP -> drawZip(
                    padX, usableW, h, cy, progressX, phase, waveStrength,
                    compact, playedColor, unplayedColor, thumbColor, scratchPath,
                )
                ProgressBarStyle.SLINKY -> drawSlinky(
                    padX, usableW, h, cy, progressX, phase, waveStrength,
                    compact, playedColor, unplayedColor, thumbColor, thumbR,
                )
                ProgressBarStyle.MEADOW -> drawMeadow(
                    padX, usableW, h, progressX, phase, waveStrength,
                    seedHash, compact, playedColor, unplayedColor, thumbColor,
                )
            }
        }
    }
}

// ---- Deterministic PRNG & helpers ----

private fun seededFloat(seed: Int, index: Int): Float {
    var x = seed xor (index * 0x45d9f3b)
    x = ((x ushr 16) xor x) * 0x45d9f3b
    x = ((x ushr 16) xor x) * 0x45d9f3b
    x = (x ushr 16) xor x
    return ((x and 0xFFFF) / 65535f)
}

private fun DrawScope.drawGlowCircleThumb(
    center: Offset,
    radius: Float,
    playedColor: Color,
    thumbColor: Color,
    ringStroke: Boolean = false,
) {
    drawCircle(color = playedColor.copy(alpha = 0.28f), radius = radius * 1.45f, center = center)
    if (ringStroke) {
        drawCircle(color = playedColor, radius = radius, center = center)
        drawCircle(color = Color(0xFF141416), radius = radius * 0.68f, center = center)
        drawCircle(color = thumbColor, radius = radius * 0.42f, center = center)
    } else {
        drawCircle(color = playedColor, radius = radius, center = center)
        drawCircle(color = thumbColor, radius = radius * 0.64f, center = center)
    }
}

// ---- 1. Classic ----

private fun DrawScope.drawClassic(
    padX: Float,
    usableW: Float,
    cy: Float,
    progressX: Float,
    fraction: Float,
    phase: Float,
    waveStrength: Float,
    dragging: Boolean,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    thumbColor: Color,
    thumbR: Float,
    path: Path,
) {
    val trackStroke = (if (compact) 3.dp else if (dragging) 4.5.dp else 3.5.dp).toPx()
    val endX = padX + usableW
    if (progressX < endX) {
        drawLine(
            color = unplayedColor,
            start = Offset(max(padX, progressX), cy),
            end = Offset(endX, cy),
            strokeWidth = trackStroke,
            cap = StrokeCap.Round,
        )
    }
    val playedLen = (progressX - padX).coerceAtLeast(0f)
    if (playedLen > 0.5f) {
        if (waveStrength > 0.02f) {
            path.reset()
            val amp = (if (compact) 2.5.dp else 3.8.dp).toPx() * waveStrength
            val waveLenPx = (if (compact) 18.dp else 24.dp).toPx()
            val steps = (playedLen / 3f).toInt().coerceIn(8, 120)
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = padX + playedLen * t
                val edgeFade = min(1f, min((x - padX) / 14f, (progressX - x) / 14f))
                val y = cy + sin((x / waveLenPx) * 2f * PI.toFloat() - phase) * amp * edgeFade
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = playedColor,
                style = Stroke(width = trackStroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        } else {
            drawLine(
                color = playedColor,
                start = Offset(padX, cy),
                end = Offset(progressX, cy),
                strokeWidth = trackStroke,
                cap = StrokeCap.Round,
            )
        }
    }
    if (fraction >= 0f) {
        drawGlowCircleThumb(Offset(progressX, cy), thumbR, playedColor, thumbColor)
    }
}

// ---- 2. Waveform ----

private fun DrawScope.drawWaveform(
    padX: Float,
    usableW: Float,
    h: Float,
    cy: Float,
    progressX: Float,
    phase: Float,
    waveStrength: Float,
    isPlaying: Boolean,
    seed: Int,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    thumbColor: Color,
) {
    val barCount = if (compact) 30 else 46
    val step = usableW / barCount
    val barW = (step * 0.48f).coerceAtLeast(1.8.dp.toPx())
    val minH = (if (compact) 3.dp else 4.dp).toPx()
    val maxH = h * 0.86f
    for (i in 0 until barCount) {
        val x = padX + step * (i + 0.5f)
        val baseRatio = 0.25f + 0.75f * abs(sin(i * 0.55f + seededFloat(seed, i) * 3.1f))
        val played = x <= progressX
        val mod = if (played && waveStrength > 0.02f && isPlaying) {
            1f + 0.22f * waveStrength * sin(phase * 1.4f - i * 0.5f)
        } else {
            1f
        }
        val barH = (minH + (maxH - minH) * baseRatio * mod).coerceIn(minH, h)
        drawRoundRect(
            color = if (played) playedColor else unplayedColor,
            topLeft = Offset(x - barW / 2f, cy - barH / 2f),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(barW / 2f),
        )
    }
    val thumbH = h * 0.85f
    drawRoundRect(
        color = thumbColor,
        topLeft = Offset(progressX - 1.5.dp.toPx(), cy - thumbH / 2f),
        size = Size(3.dp.toPx(), thumbH),
        cornerRadius = CornerRadius(1.5.dp.toPx()),
    )
}

// ---- 3. Rhythm Wave ----

private fun DrawScope.drawRhythmWave(
    padX: Float,
    usableW: Float,
    h: Float,
    cy: Float,
    progressX: Float,
    phase: Float,
    waveStrength: Float,
    seed: Int,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    thumbColor: Color,
    thumbR: Float,
    path: Path,
) {
    val endX = padX + usableW
    val trackStroke = (if (compact) 2.5.dp else 3.2.dp).toPx()
    if (progressX < endX) {
        drawLine(
            color = unplayedColor,
            start = Offset(progressX, cy),
            end = Offset(endX, cy),
            strokeWidth = trackStroke,
            cap = StrokeCap.Round,
        )
    }
    val playedLen = (progressX - padX).coerceAtLeast(0f)
    if (playedLen > 0.5f) {
        path.reset()
        val maxAmp = (h * 0.36f) * (0.35f + 0.65f * waveStrength)
        val steps = (playedLen / 2.5f).toInt().coerceIn(10, 140)
        val seedOffset = seededFloat(seed, 3) * 6f
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val x = padX + playedLen * t
            val u = (x - padX) / usableW
            val envelope = 0.45f + 0.55f * abs(sin(u * PI.toFloat() * 3.2f + seedOffset))
            val edgeFade = min(1f, min((x - padX) / 14f, (progressX - x) / 12f))
            val carrier = sin(u * 26f - phase * 1.15f)
            val harmonic = 0.3f * sin(u * 46f - phase * 1.7f)
            val y = cy + (carrier + harmonic) * maxAmp * envelope * edgeFade
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = playedColor,
            style = Stroke(width = trackStroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
    drawGlowCircleThumb(Offset(progressX, cy), thumbR, playedColor, thumbColor)
}

// ---- 4. Scallop ----

private fun DrawScope.drawScallop(
    padX: Float,
    usableW: Float,
    h: Float,
    cy: Float,
    progressX: Float,
    phase: Float,
    waveStrength: Float,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    thumbColor: Color,
    thumbR: Float,
    pathA: Path,
    pathB: Path,
) {
    val endX = padX + usableW
    val strokeW = (if (compact) 2.2.dp else 2.8.dp).toPx()
    if (progressX < endX) {
        drawLine(
            color = unplayedColor,
            start = Offset(progressX, cy),
            end = Offset(endX, cy),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
    }
    val playedLen = (progressX - padX).coerceAtLeast(0f)
    if (playedLen > 0.5f) {
        pathA.reset()
        pathB.reset()
        val amp = (h * 0.28f) * (0.4f + 0.6f * waveStrength)
        val waveLenPx = (if (compact) 20.dp else 28.dp).toPx()
        val steps = (playedLen / 2.5f).toInt().coerceIn(10, 140)
        for (i in 0..steps) {
            val x = padX + playedLen * (i.toFloat() / steps)
            val fade = min(1f, min((x - padX) / 14f, (progressX - x) / 10f))
            val dy = sin((x / waveLenPx) * 2f * PI.toFloat() - phase) * amp * fade
            if (i == 0) {
                pathA.moveTo(x, cy + dy)
                pathB.moveTo(x, cy - dy)
            } else {
                pathA.lineTo(x, cy + dy)
                pathB.lineTo(x, cy - dy)
            }
        }
        drawPath(pathB, color = playedColor.copy(alpha = 0.42f), style = Stroke(strokeW, cap = StrokeCap.Round))
        drawPath(pathA, color = playedColor, style = Stroke(strokeW, cap = StrokeCap.Round))
    }
    drawGlowCircleThumb(Offset(progressX, cy), thumbR, playedColor, thumbColor)
}

// ---- 5. Morse ----

private fun DrawScope.drawMorse(
    padX: Float,
    usableW: Float,
    cy: Float,
    progressX: Float,
    phase: Float,
    waveStrength: Float,
    seed: Int,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    thumbColor: Color,
    thumbR: Float,
) {
    val dotW = (if (compact) 3.5.dp else 4.2.dp).toPx()
    val dashW = (if (compact) 10.dp else 13.5.dp).toPx()
    val gap = (if (compact) 3.5.dp else 4.5.dp).toPx()
    val pillH = (if (compact) 3.dp else 4.dp).toPx()
    val bobAmp = (if (compact) 1.5.dp else 2.8.dp).toPx() * waveStrength

    var x = padX
    var idx = 0
    val endX = padX + usableW
    while (x < endX - dotW) {
        val isDash = seededFloat(seed, idx) > 0.48f
        val segW = min(if (isDash) dashW else dotW, endX - x)
        val center = x + segW / 2f
        val played = center <= progressX
        val dy = if (played && waveStrength > 0.02f) sin(phase - idx * 0.7f) * bobAmp else 0f
        drawRoundRect(
            color = if (played) playedColor else unplayedColor,
            topLeft = Offset(x, cy + dy - pillH / 2f),
            size = Size(segW, pillH),
            cornerRadius = CornerRadius(pillH / 2f),
        )
        x += segW + gap
        idx++
    }
    drawGlowCircleThumb(Offset(progressX, cy), thumbR, playedColor, thumbColor)
}

// ---- 6. Stretch Pill ----

private fun DrawScope.drawStretchPill(
    padX: Float,
    usableW: Float,
    cy: Float,
    progressX: Float,
    phase: Float,
    waveStrength: Float,
    dragging: Boolean,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    thumbColor: Color,
    thumbR: Float,
) {
    val baseH = (if (compact) 5.5.dp else 7.5.dp).toPx()
    val endX = padX + usableW
    drawRoundRect(
        color = unplayedColor,
        topLeft = Offset(padX, cy - baseH * 0.42f),
        size = Size(usableW, baseH * 0.84f),
        cornerRadius = CornerRadius(baseH / 2f),
    )
    val playedW = (progressX - padX).coerceAtLeast(0f)
    if (playedW > 0.5f) {
        val breathe = 1f + (if (dragging) 0.22f else 0.14f * waveStrength * (0.5f + 0.5f * sin(phase * 1.4f)))
        val playedH = baseH * breathe
        drawRoundRect(
            color = playedColor,
            topLeft = Offset(padX, cy - playedH / 2f),
            size = Size(playedW, playedH),
            cornerRadius = CornerRadius(playedH / 2f),
        )
    }
    drawCircle(color = thumbColor, radius = thumbR * 0.9f, center = Offset(progressX, cy))
}

// ---- 7. Bowed String ----

private fun DrawScope.drawBowedString(
    padX: Float,
    usableW: Float,
    h: Float,
    cy: Float,
    progressX: Float,
    phase: Float,
    waveStrength: Float,
    bowPull: Float,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    thumbColor: Color,
    thumbR: Float,
    path: Path,
) {
    val endX = padX + usableW
    val strokeW = (if (compact) 2.dp else 2.6.dp).toPx()
    val maxSag = h * 0.36f
    val autoBow = if (waveStrength > 0.02f) sin(phase * 1.8f) * (h * 0.20f) * waveStrength else 0f
    val pullY = cy + (bowPull * maxSag + autoBow * (1f - abs(bowPull) * 0.5f)).coerceIn(-maxSag, maxSag)

    // Unplayed string straight to end
    if (progressX < endX) {
        drawLine(
            color = unplayedColor,
            start = Offset(progressX, pullY),
            end = Offset(endX, cy),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
    }
    // Played vibrating bow curve from left anchor to thumb
    if (progressX > padX) {
        path.reset()
        path.moveTo(padX, cy)
        val ctrlX = (padX + progressX) * 0.5f
        val ctrlY = cy + (pullY - cy) * 1.35f + sin(phase * 2.4f) * 2.dp.toPx() * waveStrength
        path.quadraticTo(ctrlX, ctrlY, progressX, pullY)
        drawPath(path, color = playedColor, style = Stroke(strokeW, cap = StrokeCap.Round))
    }
    drawGlowCircleThumb(Offset(progressX, pullY), thumbR * 1.05f, playedColor, thumbColor, ringStroke = true)
}

// ---- 8. Marble ----

private fun marbleCurveY(u: Float, cy: Float, amp: Float, phase: Float, waveStrength: Float): Float {
    val terrain = sin(u * PI.toFloat() * 4.5f) * 0.55f +
        cos(u * PI.toFloat() * 9.0f + 0.8f) * 0.30f +
        sin(u * PI.toFloat() * 14f) * 0.15f
    val ripple = if (waveStrength > 0.02f) sin(u * 20f - phase) * 0.18f * waveStrength else 0f
    return cy + (terrain + ripple) * amp
}

private fun DrawScope.drawMarble(
    padX: Float,
    usableW: Float,
    h: Float,
    cy: Float,
    progressX: Float,
    fraction: Float,
    phase: Float,
    waveStrength: Float,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    thumbColor: Color,
    thumbR: Float,
    playedPath: Path,
    unplayedPath: Path,
) {
    val strokeW = (if (compact) 2.2.dp else 3.dp).toPx()
    val amp = h * 0.30f
    val steps = 110
    val splitStep = (fraction * steps).toInt().coerceIn(0, steps)

    playedPath.reset()
    unplayedPath.reset()
    for (i in 0..steps) {
        val u = i.toFloat() / steps
        val x = padX + usableW * u
        val y = marbleCurveY(u, cy, amp, phase, waveStrength)
        if (i <= splitStep) {
            if (i == 0) playedPath.moveTo(x, y) else playedPath.lineTo(x, y)
        }
        if (i >= splitStep) {
            if (i == splitStep) unplayedPath.moveTo(x, y) else unplayedPath.lineTo(x, y)
        }
    }
    if (fraction < 1f) {
        drawPath(unplayedPath, color = unplayedColor, style = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    if (fraction > 0f) {
        drawPath(playedPath, color = playedColor, style = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    val marbleY = marbleCurveY(fraction, cy, amp, phase, waveStrength)
    drawGlowCircleThumb(Offset(progressX, marbleY), thumbR * 1.1f, playedColor, thumbColor, ringStroke = true)
}

// ---- 9. Constellation ----

private fun DrawScope.drawConstellation(
    padX: Float,
    usableW: Float,
    h: Float,
    cy: Float,
    progressX: Float,
    phase: Float,
    waveStrength: Float,
    seed: Int,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    thumbColor: Color,
    path: Path,
) {
    val starCount = if (compact) 8 else 11
    val amp = h * 0.30f
    val lineW = (if (compact) 1.4.dp else 1.8.dp).toPx()

    var prevX = padX
    var prevY = cy
    for (i in 0 until starCount) {
        val u = i.toFloat() / (starCount - 1)
        val x = padX + usableW * u
        val offsetSign = if (i % 2 == 0) -1f else 1f
        val twinkle = if (waveStrength > 0.02f) sin(phase * 1.2f - i * 0.8f) * 1.8.dp.toPx() * waveStrength else 0f
        val y = if (i == 0 || i == starCount - 1) cy else cy + offsetSign * (0.35f + 0.65f * seededFloat(seed, i + 7)) * amp + twinkle
        val played = x <= progressX
        if (i > 0) {
            drawLine(
                color = if (played) playedColor.copy(alpha = 0.72f) else unplayedColor,
                start = Offset(prevX, prevY),
                end = Offset(x, y),
                strokeWidth = lineW,
            )
        }
        val starSize = (if (played) (if (compact) 4.5.dp else 5.8.dp) else (if (compact) 3.dp else 3.8.dp)).toPx()
        drawSparkleStar(
            center = Offset(x, y),
            radius = starSize,
            color = if (played) playedColor else unplayedColor,
            path = path,
        )
        prevX = x
        prevY = y
    }
    drawSparkleStar(Offset(progressX, cy), (if (compact) 5.5.dp else 7.dp).toPx(), thumbColor, path)
}

private fun DrawScope.drawSparkleStar(center: Offset, radius: Float, color: Color, path: Path) {
    path.reset()
    val inner = radius * 0.32f
    path.moveTo(center.x, center.y - radius)
    path.lineTo(center.x + inner, center.y - inner)
    path.lineTo(center.x + radius, center.y)
    path.lineTo(center.x + inner, center.y + inner)
    path.lineTo(center.x, center.y + radius)
    path.lineTo(center.x - inner, center.y + inner)
    path.lineTo(center.x - radius, center.y)
    path.lineTo(center.x - inner, center.y - inner)
    path.close()
    drawPath(path, color = color)
}

// ---- 10. Tide ----

private fun DrawScope.drawTide(
    padX: Float,
    usableW: Float,
    h: Float,
    cy: Float,
    progressX: Float,
    phase: Float,
    waveStrength: Float,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    clipRoundPath: Path,
) {
    val barH = (if (compact) 9.dp else 13.dp).toPx()
    val top = cy - barH / 2f
    val r = barH / 2f
    clipRoundPath.reset()
    clipRoundPath.addRoundRect(RoundRect(Rect(padX, top, padX + usableW, top + barH), CornerRadius(r)))

    drawRoundRect(
        color = unplayedColor,
        topLeft = Offset(padX, top),
        size = Size(usableW, barH),
        cornerRadius = CornerRadius(r),
    )

    val playedW = (progressX - padX).coerceAtLeast(0f)
    if (playedW > 0.5f) {
        clipPath(clipRoundPath) {
            val slosh = if (waveStrength > 0.02f) sin(phase * 1.5f) * 2.dp.toPx() * waveStrength else 0f
            drawRect(
                color = playedColor,
                topLeft = Offset(padX, top + slosh.coerceAtLeast(0f) * 0.25f),
                size = Size(playedW, barH),
            )
            // Soft liquid wave rim at leading edge
            drawCircle(
                color = playedColor.copy(alpha = 0.85f),
                radius = barH * 0.55f,
                center = Offset(progressX - 1.dp.toPx(), cy + slosh * 0.6f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = barH * 0.26f,
                center = Offset(progressX - 1.5.dp.toPx(), cy + slosh * 0.4f),
            )
        }
    }
}

// ---- 11. Chapters ----

private fun DrawScope.drawChapters(
    padX: Float,
    usableW: Float,
    h: Float,
    cy: Float,
    progressX: Float,
    phase: Float,
    waveStrength: Float,
    durationMs: Long,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    thumbColor: Color,
) {
    val count = when {
        durationMs > 300_000L -> 7
        durationMs > 180_000L -> 6
        else -> 5
    }
    val gap = (if (compact) 3.dp else 4.dp).toPx()
    val segW = ((usableW - gap * (count - 1)) / count).coerceAtLeast(4f)
    val segH = (if (compact) 5.dp else 7.dp).toPx()
    val corner = CornerRadius(segH / 2f)

    for (i in 0 until count) {
        val sx = padX + i * (segW + gap)
        val ex = sx + segW
        val shimmer = if (waveStrength > 0.02f) 1f + 0.14f * waveStrength * sin(phase - i * 0.8f) else 1f
        val effectiveH = segH * shimmer
        drawRoundRect(
            color = unplayedColor,
            topLeft = Offset(sx, cy - segH / 2f),
            size = Size(segW, segH),
            cornerRadius = corner,
        )
        if (progressX > sx) {
            val fillW = min(segW, progressX - sx)
            clipRect(left = sx, top = 0f, right = sx + fillW, bottom = h) {
                drawRoundRect(
                    color = playedColor,
                    topLeft = Offset(sx, cy - effectiveH / 2f),
                    size = Size(segW, effectiveH),
                    cornerRadius = corner,
                )
            }
        }
    }

    val thumbW = (if (compact) 3.dp else 4.dp).toPx()
    val thumbH = h * 0.82f
    drawRoundRect(
        color = thumbColor,
        topLeft = Offset(progressX - thumbW / 2f, cy - thumbH / 2f),
        size = Size(thumbW, thumbH),
        cornerRadius = CornerRadius(thumbW / 2f),
    )
}

// ---- 12. Skyline ----

private fun DrawScope.drawSkyline(
    padX: Float,
    usableW: Float,
    h: Float,
    progressX: Float,
    phase: Float,
    waveStrength: Float,
    seed: Int,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    thumbColor: Color,
) {
    val count = if (compact) 16 else 24
    val gap = 1.5.dp.toPx()
    val step = usableW / count
    val bldgW = (step - gap).coerceAtLeast(3f)
    val baseY = h * 0.90f
    val minH = (if (compact) 4.dp else 5.dp).toPx()
    val maxH = h * 0.78f

    for (i in 0 until count) {
        val bx = padX + i * step
        val rawH = 0.2f + 0.8f * seededFloat(seed, i + 17)
        val played = bx + bldgW * 0.5f <= progressX
        val pulse = if (played && waveStrength > 0.02f) 1f + 0.14f * waveStrength * sin(phase - i * 0.45f) else 1f
        val bh = (minH + (maxH - minH) * rawH * pulse).coerceAtMost(baseY)
        val top = baseY - bh
        drawRoundRect(
            color = if (played) playedColor else unplayedColor,
            topLeft = Offset(bx, top),
            size = Size(bldgW, bh),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
        )
        // Tiny lit windows inside played buildings
        if (played && bh > 10.dp.toPx()) {
            val winSize = (bldgW * 0.24f).coerceAtLeast(1.5f)
            val cols = 2
            val rows = ((bh - 4.dp.toPx()) / (winSize * 2.1f)).toInt().coerceIn(1, 3)
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val wx = bx + bldgW * (0.25f + c * 0.38f)
                    val wy = top + 3.dp.toPx() + r * winSize * 2.0f
                    drawRect(
                        color = Color(0xFF1A0F0A).copy(alpha = 0.65f),
                        topLeft = Offset(wx, wy),
                        size = Size(winSize, winSize),
                    )
                }
            }
        }
    }
    drawRoundRect(
        color = thumbColor,
        topLeft = Offset(progressX - 1.4.dp.toPx(), h * 0.08f),
        size = Size(2.8.dp.toPx(), h * 0.86f),
        cornerRadius = CornerRadius(1.4.dp.toPx()),
    )
}

// ---- 13. Zip ----

private fun DrawScope.drawZip(
    padX: Float,
    usableW: Float,
    h: Float,
    cy: Float,
    progressX: Float,
    phase: Float,
    waveStrength: Float,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    thumbColor: Color,
    path: Path,
) {
    val teethCount = if (compact) 18 else 28
    val step = usableW / teethCount
    val toothW = (step * 0.56f).coerceAtLeast(2.dp.toPx())
    val toothH = (if (compact) 3.dp else 4.dp).toPx()
    val splayOffset = (if (compact) 4.5.dp else 6.5.dp).toPx()

    for (i in 0 until teethCount) {
        val x = padX + i * step
        val center = x + toothW / 2f
        val played = center <= progressX
        val ripple = if (played && waveStrength > 0.02f) sin(phase - i * 0.5f) * 1.5.dp.toPx() * waveStrength else 0f
        if (played) {
            val offset = if (i % 2 == 0) -toothH * 0.38f else toothH * 0.38f
            drawRoundRect(
                color = playedColor,
                topLeft = Offset(x, cy + offset + ripple - toothH / 2f),
                size = Size(toothW, toothH),
                cornerRadius = CornerRadius(1.dp.toPx()),
            )
        } else {
            val dist = ((center - progressX) / (usableW * 0.14f)).coerceIn(0.25f, 1f)
            val ySpread = splayOffset * dist
            drawRoundRect(
                color = unplayedColor,
                topLeft = Offset(x, cy - ySpread - toothH / 2f),
                size = Size(toothW, toothH * 0.85f),
                cornerRadius = CornerRadius(1.dp.toPx()),
            )
            drawRoundRect(
                color = unplayedColor,
                topLeft = Offset(x, cy + ySpread - toothH / 2f),
                size = Size(toothW, toothH * 0.85f),
                cornerRadius = CornerRadius(1.dp.toPx()),
            )
        }
    }

    // Zipper pull slider tab at progressX
    val tabW = (if (compact) 9.dp else 11.dp).toPx()
    val tabH = (if (compact) 11.dp else 14.dp).toPx()
    drawRoundRect(
        color = thumbColor,
        topLeft = Offset(progressX - tabW / 2f, cy - tabH / 2f),
        size = Size(tabW, tabH),
        cornerRadius = CornerRadius(3.dp.toPx()),
    )
    drawCircle(
        color = Color(0xFF1A1A1C),
        radius = 1.6.dp.toPx(),
        center = Offset(progressX, cy),
    )
}

// ---- 14. Slinky ----

private fun DrawScope.drawSlinky(
    padX: Float,
    usableW: Float,
    h: Float,
    cy: Float,
    progressX: Float,
    phase: Float,
    waveStrength: Float,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    thumbColor: Color,
    thumbR: Float,
) {
    val endX = padX + usableW
    val trackStroke = (if (compact) 1.8.dp else 2.2.dp).toPx()
    if (progressX < endX) {
        drawLine(
            color = unplayedColor,
            start = Offset(progressX, cy),
            end = Offset(endX, cy),
            strokeWidth = trackStroke,
            cap = StrokeCap.Round,
        )
    }

    val playedLen = (progressX - padX).coerceAtLeast(0f)
    if (playedLen > 2f) {
        val coilSpacing = (if (compact) 4.5.dp else 6.dp).toPx()
        val coilW = (if (compact) 8.dp else 11.dp).toPx()
        val coilH = h * 0.72f
        val count = (playedLen / coilSpacing).toInt().coerceAtLeast(1)
        for (i in 0 until count) {
            val cx = padX + coilSpacing * i + coilW * 0.4f
            if (cx + coilW / 2f > progressX + 2f) break
            val dy = if (waveStrength > 0.02f) sin(phase - i * 0.35f) * 2.dp.toPx() * waveStrength else 0f
            drawOval(
                color = playedColor.copy(alpha = 0.85f),
                topLeft = Offset(cx - coilW / 2f, cy + dy - coilH / 2f),
                size = Size(coilW, coilH),
                style = Stroke(width = (if (compact) 1.3.dp else 1.6.dp).toPx()),
            )
        }
    }
    drawGlowCircleThumb(Offset(progressX, cy), thumbR * 1.05f, playedColor, thumbColor, ringStroke = true)
}

// ---- 15. Meadow ----

private fun DrawScope.drawMeadow(
    padX: Float,
    usableW: Float,
    h: Float,
    progressX: Float,
    phase: Float,
    waveStrength: Float,
    seed: Int,
    compact: Boolean,
    playedColor: Color,
    unplayedColor: Color,
    thumbColor: Color,
) {
    val bladeCount = if (compact) 28 else 44
    val step = usableW / bladeCount
    val baseY = h * 0.88f
    val bladeW = (if (compact) 1.4.dp else 1.8.dp).toPx()

    for (i in 0 until bladeCount) {
        val bx = padX + step * (i + 0.5f)
        val played = bx <= progressX
        val bladeH = (if (compact) 5.dp else 6.5.dp).toPx() + (h * 0.48f) * seededFloat(seed, i + 31)
        val sway = if (played && waveStrength > 0.02f) sin(phase - i * 0.45f) * 2.8.dp.toPx() * waveStrength else 0f
        drawLine(
            color = if (played) playedColor else unplayedColor,
            start = Offset(bx, baseY),
            end = Offset(bx + sway, baseY - bladeH),
            strokeWidth = bladeW,
            cap = StrokeCap.Round,
        )
        // Sparse blooming wildflowers every ~6 blades on played grass
        if (i % 6 == 2 && i > 0) {
            val fx = bx + sway
            val fy = baseY - bladeH - 1.dp.toPx()
            drawFlowerHead(
                center = Offset(fx, fy),
                petalRadius = (if (compact) 2.2.dp else 3.dp).toPx(),
                petalColor = if (played) thumbColor else unplayedColor,
                coreColor = if (played) playedColor else unplayedColor,
            )
        }
    }
    drawFlowerHead(
        center = Offset(progressX, baseY - h * 0.46f),
        petalRadius = (if (compact) 3.4.dp else 4.5.dp).toPx(),
        petalColor = thumbColor,
        coreColor = playedColor,
    )
}

private fun DrawScope.drawFlowerHead(
    center: Offset,
    petalRadius: Float,
    petalColor: Color,
    coreColor: Color,
) {
    val offsetDist = petalRadius * 0.72f
    for (p in 0 until 5) {
        val a = (p * 72f) * (PI.toFloat() / 180f)
        drawCircle(
            color = petalColor,
            radius = petalRadius * 0.52f,
            center = Offset(center.x + cos(a) * offsetDist, center.y + sin(a) * offsetDist),
        )
    }
    drawCircle(
        color = coreColor,
        radius = petalRadius * 0.44f,
        center = center,
    )
}

// ---- Curved Arc Progress Renderer (supports ALL 15 ProgressBarStyle options in Arc layout) ----

/**
 * Draws the user's selected [ProgressBarStyle] curved along the lower circular arc around the
 * artwork in [ArcPlayerBody], honoring [waveEnabled], [phase], and [unplayedOpacity].
 */
fun DrawScope.drawArcStyledProgress(
    style: ProgressBarStyle,
    centerX: Float,
    centerY: Float,
    innerR: Float,
    outerR: Float,
    startDeg: Float,
    sweepDeg: Float,
    fraction: Float,
    phase: Float,
    waveEnabled: Boolean,
    unplayedOpacity: Float,
    seedKey: String,
    compactPreview: Boolean,
    playedColor: Color = MoonwaveProgressAccent,
    unplayedBaseColor: Color = Color.White,
    thumbColor: Color = Color.White,
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val midR = (innerR + outerR) * 0.5f
    val bandThickness = (outerR - innerR).coerceAtLeast(2f)
    val unplayedColor = unplayedBaseColor.copy(alpha = unplayedOpacity.coerceIn(0.12f, 0.85f))
    val waveAmp = if (waveEnabled) (if (compactPreview) 1.8.dp else 3.2.dp).toPx() else 0f
    val seed = seedKey.hashCode()

    fun pointAt(frac: Float, radius: Float): Offset {
        val deg = startDeg - frac * sweepDeg
        val rad = Math.toRadians(deg.toDouble())
        return Offset(
            x = centerX + cos(rad).toFloat() * radius,
            y = centerY + sin(rad).toFloat() * radius,
        )
    }

    fun arcPath(fromFrac: Float, toFrac: Float, steps: Int = 64, radiusOffset: (Float) -> Float = { 0f }): Path {
        val path = Path()
        val f0 = fromFrac.coerceIn(0f, 1f)
        val f1 = toFrac.coerceIn(0f, 1f)
        if (f1 <= f0) return path
        for (i in 0..steps) {
            val f = f0 + (f1 - f0) * (i.toFloat() / steps)
            val pt = pointAt(f, midR + radiusOffset(f))
            if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
        }
        return path
    }

    when (style) {
        ProgressBarStyle.CLASSIC -> {
            // Unplayed smooth arc
            if (clamped < 1f) {
                drawPath(
                    path = arcPath(clamped, 1f, steps = 48),
                    color = unplayedColor,
                    style = Stroke(width = (if (compactPreview) 2.2.dp else 3.2.dp).toPx(), cap = StrokeCap.Round),
                )
            }
            // Played arc (gentle radial wave when Wave styles enabled)
            if (clamped > 0f) {
                drawPath(
                    path = arcPath(0f, clamped, steps = 56) { f ->
                        if (waveEnabled) sin(phase - f * 22f) * waveAmp * 0.72f else 0f
                    },
                    color = playedColor,
                    style = Stroke(width = (if (compactPreview) 2.6.dp else 3.8.dp).toPx(), cap = StrokeCap.Round),
                )
            }
            drawGlowCircleThumb(
                center = pointAt(clamped, midR),
                radius = (if (compactPreview) 4.dp else 6.dp).toPx(),
                playedColor = playedColor,
                thumbColor = thumbColor,
            )
        }

        ProgressBarStyle.WAVEFORM -> {
            val tickCount = if (compactPreview) 30 else 48
            val strokeW = (if (compactPreview) 1.7.dp else 2.6.dp).toPx()
            for (i in 0 until tickCount) {
                val frac = i.toFloat() / (tickCount - 1).coerceAtLeast(1)
                val played = frac <= clamped
                val baseH = 0.28f + 0.72f * seededFloat(seed, i)
                val pulse = if (played && waveEnabled) 0.85f + 0.25f * sin(phase - i * 0.55f) else 1f
                val half = bandThickness * 0.62f * baseH * pulse
                drawLine(
                    color = if (played) playedColor else unplayedColor,
                    start = pointAt(frac, midR - half),
                    end = pointAt(frac, midR + half),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                )
            }
            drawLine(
                color = thumbColor,
                start = pointAt(clamped, innerR - 2.dp.toPx()),
                end = pointAt(clamped, outerR + 2.dp.toPx()),
                strokeWidth = (if (compactPreview) 2.8.dp else 4.dp).toPx(),
                cap = StrokeCap.Round,
            )
        }

        ProgressBarStyle.RHYTHM_WAVE -> {
            if (clamped < 1f) {
                drawPath(
                    path = arcPath(clamped, 1f, steps = 40),
                    color = unplayedColor,
                    style = Stroke(width = (if (compactPreview) 1.8.dp else 2.4.dp).toPx(), cap = StrokeCap.Round),
                )
            }
            if (clamped > 0f) {
                val steps = if (compactPreview) 36 else 64
                val path = Path()
                for (i in 0..steps) {
                    val f = clamped * (i.toFloat() / steps)
                    val envelope = 0.45f + 0.55f * seededFloat(seed, i / 3 + 7)
                    val rOff = sin(f * 36f - phase) * bandThickness * 0.55f * envelope * (if (waveEnabled) 1f else 0.55f)
                    val pt = pointAt(f, midR + rOff)
                    if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = path,
                    color = playedColor,
                    style = Stroke(width = (if (compactPreview) 2.dp else 2.8.dp).toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            drawGlowCircleThumb(
                center = pointAt(clamped, midR),
                radius = (if (compactPreview) 3.8.dp else 5.5.dp).toPx(),
                playedColor = playedColor,
                thumbColor = thumbColor,
            )
        }

        ProgressBarStyle.SCALLOP -> {
            if (clamped < 1f) {
                drawPath(
                    path = arcPath(clamped, 1f, steps = 40),
                    color = unplayedColor,
                    style = Stroke(width = (if (compactPreview) 2.dp else 2.6.dp).toPx(), cap = StrokeCap.Round),
                )
            }
            if (clamped > 0f) {
                val amp = bandThickness * 0.42f * (if (waveEnabled) 1f else 0.65f)
                val upper = arcPath(0f, clamped, steps = 60) { f -> abs(sin(f * 26f - phase * 0.6f)) * amp }
                val lower = arcPath(0f, clamped, steps = 60) { f -> -abs(sin(f * 26f - phase * 0.6f)) * amp }
                val stroke = Stroke(width = (if (compactPreview) 1.7.dp else 2.3.dp).toPx(), cap = StrokeCap.Round)
                drawPath(upper, color = playedColor, style = stroke)
                drawPath(lower, color = playedColor.copy(alpha = 0.72f), style = stroke)
            }
            drawGlowCircleThumb(
                center = pointAt(clamped, midR),
                radius = (if (compactPreview) 3.8.dp else 5.5.dp).toPx(),
                playedColor = playedColor,
                thumbColor = thumbColor,
            )
        }

        ProgressBarStyle.MORSE -> {
            val count = if (compactPreview) 18 else 26
            val span = 1f / count
            for (i in 0 until count) {
                val startF = i * span + span * 0.16f
                val isDash = seededFloat(seed, i + 5) > 0.45f
                val endF = (startF + span * if (isDash) 0.52f else 0.12f).coerceAtMost(1f)
                val midF = (startF + endF) * 0.5f
                val played = midF <= clamped
                val rOff = if (played && waveEnabled) sin(phase - i * 0.6f) * waveAmp * 0.45f else 0f
                val c = if (played) playedColor else unplayedColor
                if (isDash) {
                    drawLine(
                        color = c,
                        start = pointAt(startF, midR + rOff),
                        end = pointAt(endF, midR + rOff),
                        strokeWidth = (if (compactPreview) 2.8.dp else 4.dp).toPx(),
                        cap = StrokeCap.Round,
                    )
                } else {
                    drawCircle(
                        color = c,
                        radius = (if (compactPreview) 1.8.dp else 2.6.dp).toPx(),
                        center = pointAt(midF, midR + rOff),
                    )
                }
            }
            drawGlowCircleThumb(
                center = pointAt(clamped, midR),
                radius = (if (compactPreview) 3.8.dp else 5.2.dp).toPx(),
                playedColor = playedColor,
                thumbColor = thumbColor,
            )
        }

        ProgressBarStyle.STRETCH_PILL -> {
            val stroke = Stroke(width = (if (compactPreview) 4.5.dp else 6.5.dp).toPx(), cap = StrokeCap.Round)
            if (clamped < 1f) {
                drawPath(arcPath(clamped, 1f, steps = 40), color = unplayedColor, style = stroke)
            }
            if (clamped > 0f) {
                drawPath(
                    path = arcPath(0f, clamped, steps = 48) { f ->
                        if (waveEnabled) sin(phase - f * 14f) * waveAmp * 0.35f else 0f
                    },
                    color = playedColor,
                    style = stroke,
                )
            }
            drawLine(
                color = thumbColor,
                start = pointAt(clamped, midR - (if (compactPreview) 4.dp else 6.dp).toPx()),
                end = pointAt(clamped, midR + (if (compactPreview) 4.dp else 6.dp).toPx()),
                strokeWidth = (if (compactPreview) 3.2.dp else 4.5.dp).toPx(),
                cap = StrokeCap.Round,
            )
        }

        ProgressBarStyle.BOWED_STRING -> {
            val stroke = Stroke(width = (if (compactPreview) 1.8.dp else 2.4.dp).toPx(), cap = StrokeCap.Round)
            if (clamped < 1f) {
                drawPath(arcPath(clamped, 1f, steps = 40), color = unplayedColor, style = stroke)
            }
            if (clamped > 0f) {
                drawPath(
                    path = arcPath(0f, clamped, steps = 56) { f ->
                        val bow = sin(f / clamped.coerceAtLeast(0.01f) * PI.toFloat())
                        val osc = if (waveEnabled) sin(phase * 1.4f - f * 18f) * waveAmp * 1.15f else 0f
                        bow * osc
                    },
                    color = playedColor,
                    style = stroke,
                )
            }
            drawGlowCircleThumb(
                center = pointAt(clamped, midR),
                radius = (if (compactPreview) 4.dp else 5.8.dp).toPx(),
                playedColor = playedColor,
                thumbColor = thumbColor,
                ringStroke = true,
            )
        }

        ProgressBarStyle.MARBLE -> {
            val count = if (compactPreview) 16 else 24
            drawPath(
                path = arcPath(0f, 1f, steps = 48),
                color = unplayedColor.copy(alpha = unplayedColor.alpha * 0.55f),
                style = Stroke(width = (if (compactPreview) 1.dp else 1.4.dp).toPx(), cap = StrokeCap.Round),
            )
            for (i in 0 until count) {
                val frac = i.toFloat() / (count - 1).coerceAtLeast(1)
                val played = frac <= clamped
                val rOff = if (played && waveEnabled) sin(phase - i * 0.45f) * waveAmp * 0.55f else 0f
                val beadR = (if (compactPreview) 2.2.dp else 3.2.dp).toPx() * if (played) 1.05f else 0.78f
                val pt = pointAt(frac, midR + rOff)
                drawCircle(color = if (played) playedColor else unplayedColor, radius = beadR, center = pt)
                if (played) {
                    drawCircle(color = thumbColor.copy(alpha = 0.55f), radius = beadR * 0.32f, center = Offset(pt.x - beadR * 0.28f, pt.y - beadR * 0.28f))
                }
            }
            drawGlowCircleThumb(
                center = pointAt(clamped, midR),
                radius = (if (compactPreview) 4.2.dp else 6.dp).toPx(),
                playedColor = playedColor,
                thumbColor = thumbColor,
            )
        }

        ProgressBarStyle.CONSTELLATION -> {
            val starCount = if (compactPreview) 10 else 15
            val pts = List(starCount) { i ->
                val f = i.toFloat() / (starCount - 1).coerceAtLeast(1)
                val jitter = (seededFloat(seed, i + 11) - 0.5f) * bandThickness * 0.9f
                val sway = if (f <= clamped && waveEnabled) sin(phase - i * 0.7f) * waveAmp * 0.4f else 0f
                f to pointAt(f, midR + jitter + sway)
            }
            val lineColor = playedColor.copy(alpha = 0.42f)
            val scratch = Path()
            for (i in 0 until pts.size - 1) {
                val (f0, p0) = pts[i]
                val (_, p1) = pts[i + 1]
                drawLine(
                    color = if (f0 <= clamped) lineColor else unplayedColor.copy(alpha = unplayedColor.alpha * 0.45f),
                    start = p0,
                    end = p1,
                    strokeWidth = (if (compactPreview) 0.9.dp else 1.2.dp).toPx(),
                )
            }
            pts.forEachIndexed { i, (f, pt) ->
                val played = f <= clamped
                val starR = (if (compactPreview) 2.5.dp else 3.6.dp).toPx() * (0.75f + 0.5f * seededFloat(seed, i + 41))
                drawSparkleStar(pt, starR, if (played) thumbColor else unplayedColor, scratch)
            }
            drawSparkleStar(pointAt(clamped, midR), (if (compactPreview) 5.dp else 7.2.dp).toPx(), playedColor, scratch)
            drawCircle(color = thumbColor, radius = (if (compactPreview) 1.8.dp else 2.6.dp).toPx(), center = pointAt(clamped, midR))
        }

        ProgressBarStyle.TIDE -> {
            if (clamped < 1f) {
                drawPath(
                    path = arcPath(clamped, 1f, steps = 40),
                    color = unplayedColor,
                    style = Stroke(width = (if (compactPreview) 3.dp else 4.dp).toPx(), cap = StrokeCap.Round),
                )
            }
            if (clamped > 0f) {
                val crestA = arcPath(0f, clamped, steps = 60) { f ->
                    if (waveEnabled) sin(phase - f * 18f) * waveAmp * 0.9f else 0f
                }
                val crestB = arcPath(0f, clamped, steps = 60) { f ->
                    if (waveEnabled) sin(phase * 0.8f - f * 12f + 1.5f) * waveAmp * 0.65f else 0f
                }
                drawPath(
                    path = crestB,
                    color = playedColor.copy(alpha = 0.42f),
                    style = Stroke(width = (if (compactPreview) 5.dp else 7.5.dp).toPx(), cap = StrokeCap.Round),
                )
                drawPath(
                    path = crestA,
                    color = playedColor,
                    style = Stroke(width = (if (compactPreview) 3.dp else 4.6.dp).toPx(), cap = StrokeCap.Round),
                )
            }
            drawGlowCircleThumb(
                center = pointAt(clamped, midR),
                radius = (if (compactPreview) 3.8.dp else 5.5.dp).toPx(),
                playedColor = playedColor,
                thumbColor = thumbColor,
            )
        }

        ProgressBarStyle.CHAPTERS -> {
            val segments = 6
            val gapFrac = 0.024f
            val segLen = (1f - gapFrac * (segments - 1)) / segments
            val stroke = Stroke(width = (if (compactPreview) 3.5.dp else 5.dp).toPx(), cap = StrokeCap.Round)
            for (s in 0 until segments) {
                val segStart = s * (segLen + gapFrac)
                val segEnd = (segStart + segLen).coerceAtMost(1f)
                drawPath(arcPath(segStart, segEnd, steps = 16), color = unplayedColor, style = stroke)
                if (clamped > segStart) {
                    val fillEnd = clamped.coerceAtMost(segEnd)
                    drawPath(
                        arcPath(segStart, fillEnd, steps = 16) { f ->
                            if (waveEnabled) sin(phase - f * 16f) * waveAmp * 0.25f else 0f
                        },
                        color = playedColor,
                        style = stroke,
                    )
                }
            }
            drawGlowCircleThumb(
                center = pointAt(clamped, midR),
                radius = (if (compactPreview) 3.8.dp else 5.5.dp).toPx(),
                playedColor = playedColor,
                thumbColor = thumbColor,
            )
        }

        ProgressBarStyle.SKYLINE -> {
            val count = if (compactPreview) 22 else 34
            val strokeW = (if (compactPreview) 2.2.dp else 3.2.dp).toPx()
            for (i in 0 until count) {
                val frac = i.toFloat() / (count - 1).coerceAtLeast(1)
                val played = frac <= clamped
                val rawH = 0.25f + 0.75f * seededFloat(seed, i + 17)
                val pulse = if (played && waveEnabled) 1f + 0.16f * sin(phase - i * 0.45f) else 1f
                val len = bandThickness * (0.45f + 0.9f * rawH) * pulse
                drawLine(
                    color = if (played) playedColor else unplayedColor,
                    start = pointAt(frac, innerR),
                    end = pointAt(frac, innerR + len),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Butt,
                )
            }
            drawLine(
                color = thumbColor,
                start = pointAt(clamped, innerR - 2.dp.toPx()),
                end = pointAt(clamped, outerR + 4.dp.toPx()),
                strokeWidth = (if (compactPreview) 2.4.dp else 3.4.dp).toPx(),
                cap = StrokeCap.Round,
            )
        }

        ProgressBarStyle.ZIP -> {
            val teeth = if (compactPreview) 22 else 32
            val toothW = (if (compactPreview) 2.dp else 2.8.dp).toPx()
            val splay = (if (compactPreview) 3.dp else 4.8.dp).toPx()
            for (i in 0 until teeth) {
                val frac = i.toFloat() / (teeth - 1).coerceAtLeast(1)
                val played = frac <= clamped
                if (played) {
                    val off = if (i % 2 == 0) -1.5.dp.toPx() else 1.5.dp.toPx()
                    val ripple = if (waveEnabled) sin(phase - i * 0.5f) * 1.1.dp.toPx() else 0f
                    val p = pointAt(frac, midR + off + ripple)
                    drawCircle(color = playedColor, radius = toothW * 0.72f, center = p)
                } else {
                    val dist = ((frac - clamped) / 0.18f).coerceIn(0.3f, 1f)
                    drawCircle(color = unplayedColor, radius = toothW * 0.58f, center = pointAt(frac, midR - splay * dist))
                    drawCircle(color = unplayedColor, radius = toothW * 0.58f, center = pointAt(frac, midR + splay * dist))
                }
            }
            drawGlowCircleThumb(
                center = pointAt(clamped, midR),
                radius = (if (compactPreview) 4.dp else 5.8.dp).toPx(),
                playedColor = playedColor,
                thumbColor = thumbColor,
            )
        }

        ProgressBarStyle.SLINKY -> {
            if (clamped < 1f) {
                drawPath(
                    path = arcPath(clamped, 1f, steps = 40),
                    color = unplayedColor,
                    style = Stroke(width = (if (compactPreview) 1.6.dp else 2.2.dp).toPx(), cap = StrokeCap.Round),
                )
            }
            val coilCount = ((if (compactPreview) 16 else 26) * clamped).toInt()
            val coilR = (if (compactPreview) 3.4.dp else 4.8.dp).toPx()
            for (i in 0 until coilCount) {
                val f = if (coilCount <= 1) 0f else (i.toFloat() / (if (compactPreview) 16 else 26))
                val rOff = if (waveEnabled) sin(phase - i * 0.4f) * waveAmp * 0.42f else 0f
                drawCircle(
                    color = playedColor.copy(alpha = 0.85f),
                    radius = coilR,
                    center = pointAt(f, midR + rOff),
                    style = Stroke(width = (if (compactPreview) 1.2.dp else 1.6.dp).toPx()),
                )
            }
            drawGlowCircleThumb(
                center = pointAt(clamped, midR),
                radius = (if (compactPreview) 3.8.dp else 5.5.dp).toPx(),
                playedColor = playedColor,
                thumbColor = thumbColor,
                ringStroke = true,
            )
        }

        ProgressBarStyle.MEADOW -> {
            val bladeCount = if (compactPreview) 26 else 42
            val bladeW = (if (compactPreview) 1.3.dp else 1.9.dp).toPx()
            for (i in 0 until bladeCount) {
                val frac = i.toFloat() / (bladeCount - 1).coerceAtLeast(1)
                val played = frac <= clamped
                val bladeLen = (if (compactPreview) 4.dp else 6.dp).toPx() + bandThickness * 0.82f * seededFloat(seed, i + 31)
                val swayFrac = if (played && waveEnabled) sin(phase - i * 0.45f) * 0.012f else 0f
                val basePt = pointAt(frac, innerR)
                val tipPt = pointAt((frac + swayFrac).coerceIn(0f, 1f), innerR + bladeLen)
                drawLine(
                    color = if (played) playedColor else unplayedColor,
                    start = basePt,
                    end = tipPt,
                    strokeWidth = bladeW,
                    cap = StrokeCap.Round,
                )
                if (i % 6 == 2 && i > 0) {
                    val flowerPt = pointAt((frac + swayFrac).coerceIn(0f, 1f), innerR + bladeLen + 1.5.dp.toPx())
                    drawFlowerHead(
                        center = flowerPt,
                        petalRadius = (if (compactPreview) 2.2.dp else 3.2.dp).toPx(),
                        petalColor = if (played) thumbColor else unplayedColor,
                        coreColor = if (played) playedColor else unplayedColor,
                    )
                }
            }
            drawFlowerHead(
                center = pointAt(clamped, midR + bandThickness * 0.25f),
                petalRadius = (if (compactPreview) 3.4.dp else 4.8.dp).toPx(),
                petalColor = thumbColor,
                coreColor = playedColor,
            )
        }
    }
}

// ---- Crisp Canvas Miniature Icon Glyph for Header & Grid Cards ----

@Composable
fun ProgressStyleGlyph(
    style: ProgressBarStyle,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cy = h / 2f
        val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (style) {
            ProgressBarStyle.CLASSIC -> {
                val p = Path().apply {
                    moveTo(w * 0.14f, cy)
                    cubicTo(w * 0.30f, cy - h * 0.28f, w * 0.42f, cy + h * 0.28f, w * 0.58f, cy)
                    cubicTo(w * 0.70f, cy - h * 0.22f, w * 0.80f, cy + h * 0.22f, w * 0.86f, cy)
                }
                drawPath(p, color = tint, style = stroke)
            }
            ProgressBarStyle.WAVEFORM -> {
                val hs = floatArrayOf(0.28f, 0.58f, 0.82f, 0.46f, 0.70f, 0.32f)
                val step = (w * 0.72f) / (hs.size - 1)
                hs.forEachIndexed { i, r ->
                    val x = w * 0.14f + i * step
                    drawLine(tint, Offset(x, cy - h * 0.4f * r), Offset(x, cy + h * 0.4f * r), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                }
            }
            ProgressBarStyle.RHYTHM_WAVE -> {
                val p = Path().apply {
                    moveTo(w * 0.12f, cy)
                    lineTo(w * 0.28f, cy)
                    lineTo(w * 0.38f, h * 0.24f)
                    lineTo(w * 0.50f, h * 0.78f)
                    lineTo(w * 0.64f, h * 0.32f)
                    lineTo(w * 0.76f, cy)
                    lineTo(w * 0.88f, cy)
                }
                drawPath(p, color = tint, style = stroke)
            }
            ProgressBarStyle.SCALLOP -> {
                val p = Path().apply {
                    moveTo(w * 0.20f, h * 0.34f)
                    quadraticTo(w * 0.76f, h * 0.18f, w * 0.78f, h * 0.52f)
                    quadraticTo(w * 0.68f, h * 0.82f, w * 0.24f, h * 0.68f)
                }
                drawPath(p, color = tint, style = stroke)
            }
            ProgressBarStyle.MORSE -> {
                val dot = 2.dp.toPx()
                for (row in 0..1) {
                    val y = cy + if (row == 0) -3.5.dp.toPx() else 3.5.dp.toPx()
                    drawCircle(tint, radius = dot * 0.65f, center = Offset(w * 0.28f, y))
                    drawRoundRect(tint, Offset(w * 0.44f, y - dot * 0.5f), Size(w * 0.30f, dot), CornerRadius(dot))
                }
            }
            ProgressBarStyle.STRETCH_PILL -> {
                drawLine(tint, Offset(w * 0.22f, cy), Offset(w * 0.78f, cy), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            }
            ProgressBarStyle.BOWED_STRING -> {
                drawLine(tint, Offset(w * 0.14f, cy), Offset(w * 0.86f, cy), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(tint, radius = 3.2.dp.toPx(), center = Offset(w * 0.50f, cy), style = Stroke(1.8.dp.toPx()))
            }
            ProgressBarStyle.MARBLE -> {
                drawCircle(tint, radius = 6.5.dp.toPx(), center = Offset(w * 0.5f, cy), style = Stroke(1.9.dp.toPx()))
                drawCircle(tint, radius = 2.2.dp.toPx(), center = Offset(w * 0.5f, cy))
            }
            ProgressBarStyle.CONSTELLATION -> {
                val p = Path()
                drawSparkleStar(Offset(w * 0.55f, cy * 0.95f), 5.5.dp.toPx(), tint, p)
                drawSparkleStar(Offset(w * 0.28f, cy * 1.25f), 2.5.dp.toPx(), tint, p)
            }
            ProgressBarStyle.TIDE -> {
                val p = Path().apply {
                    moveTo(w * 0.5f, h * 0.20f)
                    cubicTo(w * 0.75f, h * 0.48f, w * 0.78f, h * 0.78f, w * 0.5f, h * 0.80f)
                    cubicTo(w * 0.22f, h * 0.78f, w * 0.25f, h * 0.48f, w * 0.5f, h * 0.20f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
            }
            ProgressBarStyle.CHAPTERS -> {
                drawRoundRect(tint, Offset(w * 0.22f, h * 0.24f), Size(w * 0.56f, h * 0.52f), CornerRadius(3.dp.toPx()), style = stroke)
                drawLine(tint, Offset(w * 0.5f, h * 0.26f), Offset(w * 0.5f, h * 0.74f), strokeWidth = 1.6.dp.toPx())
            }
            ProgressBarStyle.SKYLINE -> {
                drawRect(tint, Offset(w * 0.20f, h * 0.44f), Size(w * 0.16f, h * 0.36f), style = stroke)
                drawRect(tint, Offset(w * 0.42f, h * 0.24f), Size(w * 0.20f, h * 0.56f), style = stroke)
                drawRect(tint, Offset(w * 0.66f, h * 0.38f), Size(w * 0.14f, h * 0.42f), style = stroke)
            }
            ProgressBarStyle.ZIP -> {
                val p = Path().apply {
                    moveTo(w * 0.38f, h * 0.32f)
                    lineTo(w * 0.20f, cy)
                    lineTo(w * 0.38f, h * 0.68f)
                    moveTo(w * 0.62f, h * 0.32f)
                    lineTo(w * 0.80f, cy)
                    lineTo(w * 0.62f, h * 0.68f)
                }
                drawPath(p, color = tint, style = stroke)
            }
            ProgressBarStyle.SLINKY -> {
                for (i in 0..2) {
                    val x = w * (0.34f + i * 0.16f)
                    drawOval(
                        color = tint,
                        topLeft = Offset(x - 4.dp.toPx(), h * 0.26f),
                        size = Size(8.dp.toPx(), h * 0.48f),
                        style = Stroke(1.6.dp.toPx()),
                    )
                }
            }
            ProgressBarStyle.MEADOW -> {
                drawLine(tint, Offset(w * 0.5f, h * 0.44f), Offset(w * 0.5f, h * 0.80f), strokeWidth = 1.9.dp.toPx(), cap = StrokeCap.Round)
                drawFlowerHead(Offset(w * 0.5f, h * 0.38f), 4.dp.toPx(), tint, tint)
            }
        }
    }
}
