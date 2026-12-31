package com.music.bitchord.ui.intro

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/**
 * Process-scoped cold-launch tracker so the intro plays ONCE per cold start,
 * resumes cleanly from its saved elapsed progress across rotation, and never
 * replays on navigation or return from background.
 */
object VyprIntroState {
    private var savedElapsedSec: Float = 0f
    private var startElapsedMs: Long = -1L
    private var finished: Boolean = false

    fun shouldShow(): Boolean = !finished

    fun savedElapsedSeconds(): Float = savedElapsedSec

    fun saveElapsedSeconds(elapsedSec: Float) {
        if (elapsedSec > savedElapsedSec) savedElapsedSec = elapsedSec
    }

    fun getOrCreateStartElapsedMs(nowMs: Long = android.os.SystemClock.elapsedRealtime()): Long {
        if (startElapsedMs < 0L) {
            startElapsedMs = nowMs
        }
        return startElapsedMs
    }

    fun markFinished() {
        finished = true
    }
}

private val GlassBody = Color(0xFF0F1116)
private val BlueGlow = Color(0xFF1E7AFF)
private val BrandText = Color(0xFFECEEF2)

// Timeline constants (seconds)
private const val DOT_START = 0.04f
private const val DOT_END = 0.32f
private const val ICON_START = 0.22f
private const val ICON_SPRING_END = 0.80f
private const val EDGE_START = 0.22f
private const val EDGE_END = 1.25f
private const val NAME_START = 0.56f
private const val NAME_END = 1.00f
private const val SHEEN_START = 0.62f
private const val SHEEN_END = 1.38f
private const val EXIT_START = 1.45f
private const val NAME_FADE_END = 1.75f
private const val EXIT_END = 1.90f

// Reduced-motion timeline (still logo for 0.5s, then fade)
private const val REDUCED_HOLD_END = 0.50f
private const val REDUCED_EXIT_END = 0.78f

private fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = clamp01((x - edge0) / (edge1 - edge0))
    return t * t * (3f - 2f * t)
}

private fun easeOutCubic(t: Float): Float {
    val u = 1f - clamp01(t)
    return 1f - u * u * u
}

/** Exact spring requested: s(x) = 1 - e^(-9x)(cos 9.5x + 0.55 sin 9.5x), x = t - 0.22 */
private fun iconSpringScale(t: Float): Float {
    if (t <= ICON_START) return 0f
    val x = (t - ICON_START).coerceAtLeast(0f)
    if (t >= EXIT_START) {
        val exitP = easeOutCubic((t - EXIT_START) / (EXIT_END - EXIT_START))
        return 1f + 1.5f * exitP // 1.0 -> 2.5
    }
    val raw = 1f - exp(-9f * x) * (cos(9.5f * x) + 0.55f * sin(9.5f * x))
    return if (t >= ICON_SPRING_END) {
        val settled = 1f - exp(-9f * (ICON_SPRING_END - ICON_START)) * (
            cos(9.5f * (ICON_SPRING_END - ICON_START)) +
                0.55f * sin(9.5f * (ICON_SPRING_END - ICON_START))
            )
        val settleBlend = clamp01((t - ICON_SPRING_END) / 0.14f)
        settled + (1f - settled) * settleBlend
    } else {
        raw.coerceAtLeast(0f)
    }
}

/** Superellipse squircle path (|x/a|^n + |y/b|^n = 1, n = 4.6). */
private fun buildSuperellipsePath(sizePx: Float, n: Float = 4.6f, segments: Int = 128): Path {
    val path = Path()
    val half = sizePx / 2f
    val expVal = 2f / n
    for (i in 0..segments) {
        val theta = (i.toFloat() / segments) * (2f * PI.toFloat())
        val ct = cos(theta)
        val st = sin(theta)
        val x = half + sign(ct) * abs(ct).pow(expVal) * half
        val y = half + sign(st) * abs(st).pow(expVal) * half
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/**
 * Caches quantized RenderEffect blur instances (API 31+) so animations never allocate
 * a new native RenderEffect/Shader object on every frame.
 */
private class CachedBlurEffect {
    private var lastBucket: Int = -1
    private var cached: ComposeRenderEffect? = null

    fun get(radiusPx: Float): ComposeRenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || radiusPx < 0.75f) {
            lastBucket = 0
            cached = null
            return null
        }
        val bucket = (radiusPx / 2f).roundToInt().coerceAtLeast(1)
        if (bucket != lastBucket) {
            lastBucket = bucket
            val r = bucket * 2f
            cached = RenderEffect
                .createBlurEffect(r, r, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
        return cached
    }
}

/**
 * High-FPS VYPR MUSIC dark-glass launch intro overlay drawn above the live Compose home screen.
 *
 * Key smoothness optimizations:
 * - Clamped frame-delta clock (max 40ms/frame) so cold-launch shader/home spikes never skip the intro.
 * - Zero per-frame recomposition (all motion read inside draw / graphicsLayer lambdas).
 * - Pre-rendered blurred drop shadow drawable (`vypr_intro_snake_shadow.png`) instead of a live GPU blur.
 * - Cached/quantized RenderEffect blur steps (skipped completely below Android 12).
 */
@Composable
fun VyprLaunchIntroOverlay(
    modifier: Modifier = Modifier,
) {
    var visible by remember { mutableStateOf(VyprIntroState.shouldShow()) }
    if (!visible) return

    val context = LocalContext.current
    val animationsDisabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    val timeState: MutableFloatState = remember {
        mutableFloatStateOf(VyprIntroState.savedElapsedSeconds())
    }
    val iconBlurCache = remember { CachedBlurEffect() }
    val nameBlurCache = remember { CachedBlurEffect() }
    val endSec = if (animationsDisabled) REDUCED_EXIT_END else EXIT_END

    DisposableEffect(Unit) {
        onDispose {
            VyprIntroState.saveElapsedSeconds(timeState.floatValue)
        }
    }

    LaunchedEffect(animationsDisabled) {
        // Wait for the very first frame to commit before advancing the clock
        // so frame 0 renders cleanly at t = 0.00s instead of jumping past the start.
        var lastNs = withFrameNanos { it }
        while (true) {
            val nowNs = withFrameNanos { it }
            val dtSec = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.04f)
            lastNs = nowNs
            val next = timeState.floatValue + dtSec
            timeState.floatValue = next
            VyprIntroState.saveElapsedSeconds(next)
            if (next >= endSec) {
                VyprIntroState.markFinished()
                visible = false
                break
            }
        }
    }

    // Block taps ONLY until 1.45s (or 0.50s when animations are off); never recomposes per frame.
    val blockUntil = if (animationsDisabled) REDUCED_HOLD_END else EXIT_START
    val blockingTaps by remember {
        derivedStateOf { timeState.floatValue < blockUntil }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (blockingTaps) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false).consume()
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                                if (event.changes.none { it.pressed }) break
                            }
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        val density = LocalDensity.current
        val fullW = constraints.maxWidth.toFloat()
        val fullH = constraints.maxHeight.toFloat()
        val shorterSide = minOf(fullW, fullH)
        val iconSizePx = shorterSide * 0.36f
        val iconSizeDp = with(density) { iconSizePx.toDp() }
        val snakeSizeDp = iconSizeDp * 0.86f
        val iconCenterY = fullH * 0.455f
        val nameCenterY = maxOf(
            fullH * 0.585f,
            iconCenterY + iconSizePx / 2f + with(density) { 24.dp.toPx() },
        )

        val squirclePath = remember(iconSizePx) {
            buildSuperellipsePath(iconSizePx, n = 4.6f)
        }

        // Solid black backdrop that fades smoothly from 1.45s..1.90s revealing real home underneath
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val t = timeState.floatValue
                    alpha = if (animationsDisabled) {
                        1f - smoothstep(REDUCED_HOLD_END, REDUCED_EXIT_END, t)
                    } else {
                        1f - smoothstep(EXIT_START, EXIT_END, t)
                    }
                }
                .background(Color.Black),
        )

        // Subtle dark blue ambient glow behind the icon (cached brush, no neon, no particles)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val t = timeState.floatValue
                    alpha = if (animationsDisabled) {
                        1f - smoothstep(REDUCED_HOLD_END, REDUCED_EXIT_END, t)
                    } else {
                        val enter = smoothstep(ICON_START, 0.72f, t)
                        val exit = 1f - smoothstep(EXIT_START, EXIT_END, t)
                        enter * exit
                    }
                }
                .drawWithCache {
                    val glowRadius = iconSizePx * 1.45f
                    val glowBrush = Brush.radialGradient(
                        0.0f to BlueGlow.copy(alpha = 0.22f),
                        0.45f to BlueGlow.copy(alpha = 0.09f),
                        1.0f to Color.Transparent,
                        center = Offset(fullW / 2f, iconCenterY),
                        radius = glowRadius,
                    )
                    onDrawBehind {
                        drawCircle(
                            brush = glowBrush,
                            radius = glowRadius,
                            center = Offset(fullW / 2f, iconCenterY),
                        )
                    }
                },
        )

        // 0.04s - 0.32s: tiny white point appears and fades
        if (!animationsDisabled) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val t = timeState.floatValue
                        alpha = if (t < DOT_START || t > DOT_END) {
                            0f
                        } else {
                            val p = (t - DOT_START) / (DOT_END - DOT_START)
                            sin(p * PI.toFloat()).coerceIn(0f, 1f)
                        }
                    },
            ) {
                drawCircle(
                    color = Color.White,
                    radius = 2.5.dp.toPx(),
                    center = Offset(fullW / 2f, iconCenterY),
                )
            }
        }

        // Dark glass squircle icon + unmodified #C6FF00 snake asset
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset {
                    IntOffset(
                        x = ((fullW - iconSizePx) / 2f).roundToInt(),
                        y = (iconCenterY - iconSizePx / 2f).roundToInt(),
                    )
                }
                .size(iconSizeDp)
                .graphicsLayer {
                    val t = timeState.floatValue
                    if (animationsDisabled) {
                        val a = 1f - smoothstep(REDUCED_HOLD_END, REDUCED_EXIT_END, t)
                        alpha = a
                        scaleX = 1f
                        scaleY = 1f
                        renderEffect = null
                    } else {
                        val s = iconSpringScale(t)
                        scaleX = s
                        scaleY = s
                        val fadeIn = smoothstep(ICON_START, ICON_START + 0.14f, t)
                        val fadeOut = 1f - smoothstep(EXIT_START, EXIT_END, t)
                        alpha = fadeIn * fadeOut
                        renderEffect = if (t > EXIT_START) {
                            val bp = smoothstep(EXIT_START, EXIT_END, t)
                            iconBlurCache.get(bp * 18f)
                        } else {
                            null
                        }
                    }
                }
                .drawWithCache {
                    val bodyBrush = Brush.verticalGradient(
                        0.0f to Color(0xFF171B24),
                        0.28f to GlassBody,
                        1.0f to Color(0xFF0A0C10),
                    )
                    val innerBlueBrush = Brush.radialGradient(
                        0.0f to BlueGlow.copy(alpha = 0.0f),
                        0.68f to BlueGlow.copy(alpha = 0.04f),
                        1.0f to BlueGlow.copy(alpha = 0.24f),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.width * 0.62f,
                    )
                    val topHighlightBrush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.14f),
                        0.22f to Color.White.copy(alpha = 0.03f),
                        0.45f to Color.Transparent,
                    )
                    val edgeSweepBrush = Brush.sweepGradient(
                        0.00f to Color.White.copy(alpha = 0.12f),
                        0.12f to Color.White.copy(alpha = 0.62f), // bottom-right bright
                        0.28f to BlueGlow.copy(alpha = 0.45f),
                        0.45f to Color.White.copy(alpha = 0.10f),
                        0.62f to Color.White.copy(alpha = 0.72f), // top-left bright
                        0.78f to BlueGlow.copy(alpha = 0.50f),
                        1.00f to Color.White.copy(alpha = 0.12f),
                        center = Offset(size.width / 2f, size.height / 2f),
                    )
                    val edgeStroke = Stroke(width = 2.4.dp.toPx())

                    onDrawBehind {
                        val t = timeState.floatValue
                        drawPath(path = squirclePath, brush = bodyBrush)
                        clipPath(squirclePath) {
                            drawRect(brush = topHighlightBrush)
                            drawRect(brush = innerBlueBrush)
                            val edgeProgress = if (animationsDisabled) {
                                1f
                            } else {
                                easeOutCubic((t - EDGE_START) / (EDGE_END - EDGE_START))
                            }
                            val edgeAngle = -149f * (1f - edgeProgress)
                            rotate(degrees = edgeAngle, pivot = Offset(size.width / 2f, size.height / 2f)) {
                                drawPath(
                                    path = squirclePath,
                                    brush = edgeSweepBrush,
                                    style = edgeStroke,
                                )
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            // Pre-blurred soft drop shadow (zero live GPU blur pass per frame)
            Image(
                painter = painterResource(R.drawable.vypr_intro_snake_shadow),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(snakeSizeDp)
                    .offset(y = 3.dp),
            )
            // Original unmodified #C6FF00 snake PNG (86% of icon width, zero distortion/recolor)
            Image(
                painter = painterResource(R.drawable.vypr_intro_snake),
                contentDescription = "VYPR MUSIC",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(snakeSizeDp),
            )

            // 0.62s - 1.38s: single soft diagonal reflection crossing the glass (11% peak)
            if (!animationsDisabled) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val t = timeState.floatValue
                    if (t in SHEEN_START..SHEEN_END) {
                        val p = clamp01((t - SHEEN_START) / (SHEEN_END - SHEEN_START))
                        val alphaPeak = 0.11f * sin(p * PI.toFloat())
                        val sweepX = -size.width * 0.8f + p * size.width * 2.6f
                        clipPath(squirclePath) {
                            rotate(degrees = -28f, pivot = Offset(size.width / 2f, size.height / 2f)) {
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0.0f to Color.Transparent,
                                        0.5f to Color.White.copy(alpha = alphaPeak),
                                        1.0f to Color.Transparent,
                                        startX = sweepX - size.width * 0.28f,
                                        endX = sweepX + size.width * 0.28f,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }

        // "VYPR MUSIC": medium weight, ~21sp, letter spacing 0.21em, #ECEEF2, center at 58.5% height
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset {
                    IntOffset(
                        x = 0,
                        y = (nameCenterY - 14.dp.toPx()).roundToInt(),
                    )
                }
                .graphicsLayer {
                    val t = timeState.floatValue
                    if (animationsDisabled) {
                        alpha = 1f - smoothstep(REDUCED_HOLD_END, REDUCED_EXIT_END, t)
                        translationY = 0f
                        renderEffect = null
                    } else {
                        val inP = easeOutCubic((t - NAME_START) / (NAME_END - NAME_START))
                        val outAlpha = 1f - smoothstep(EXIT_START, NAME_FADE_END, t)
                        alpha = inP * outAlpha
                        translationY = (1f - inP) * 13.dp.toPx()
                        renderEffect = if (inP < 0.99f) {
                            nameBlurCache.get((1f - inP) * 10f)
                        } else {
                            null
                        }
                    }
                },
        ) {
            Text(
                text = "VYPR MUSIC",
                color = BrandText,
                fontSize = 21.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.21.em,
                maxLines = 1,
            )
        }
    }
}
