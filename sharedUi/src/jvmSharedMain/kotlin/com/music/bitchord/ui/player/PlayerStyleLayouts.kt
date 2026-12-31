package com.music.bitchord.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.PLAYER_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.PlayerBackgroundMode
import com.music.bitchord.data.settings.PlayerLayoutStyle
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.ui.components.ExplicitBadge
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.MoonwaveIcons
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

// ---- Expressive Artwork Shapes ----

enum class ExpressiveArtShape {
    SQUIRCLE,
    SCALLOP,
    CLOVER,
    BURST,
    ARCH,
}

fun expressiveShapeForSong(songKey: String, styleSeed: Int): ExpressiveArtShape {
    val pool = ExpressiveArtShape.entries
    val hash = abs(songKey.hashCode() * 265443576 + styleSeed * 159733467)
    return pool[hash % pool.size]
}

fun shapeForExpressiveKind(kind: ExpressiveArtShape): Shape = when (kind) {
    ExpressiveArtShape.SQUIRCLE -> RoundedCornerShape(28.dp)
    ExpressiveArtShape.ARCH -> ArchArtShape
    ExpressiveArtShape.SCALLOP -> ScallopArtShape
    ExpressiveArtShape.CLOVER -> CloverArtShape
    ExpressiveArtShape.BURST -> BurstArtShape
}

val ScallopArtShape: Shape = polarShape(lobes = 12, depth = 0.085f, steps = 180)
val CloverArtShape: Shape = polarShape(lobes = 4, depth = 0.145f, steps = 160)
val BurstArtShape: Shape = polarShape(lobes = 16, depth = 0.095f, steps = 192)
val ArchArtShape: Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val bottomR = min(w, h) * 0.12f
    val topArchH = w * 0.5f
    moveTo(0f, topArchH)
    cubicTo(0f, topArchH * 0.2f, w * 0.2f, 0f, w * 0.5f, 0f)
    cubicTo(w * 0.8f, 0f, w, topArchH * 0.2f, w, topArchH)
    lineTo(w, h - bottomR)
    quadraticTo(w, h, w - bottomR, h)
    lineTo(bottomR, h)
    quadraticTo(0f, h, 0f, h - bottomR)
    close()
}

private fun polarShape(lobes: Int, depth: Float, steps: Int): Shape = GenericShape { size, _ ->
    val cx = size.width / 2f
    val cy = size.height / 2f
    val baseR = min(cx, cy) * (1f - depth)
    for (i in 0..steps) {
        val theta = (i.toFloat() / steps) * (2f * PI.toFloat())
        val r = baseR * (1f + depth * cos(lobes * theta))
        val x = cx + r * cos(theta)
        val y = cy + r * sin(theta)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

// ---- Player Background Layer ----

@Composable
fun PlayerCustomBackgroundOverlay(
    mode: PlayerBackgroundMode,
    animatedGradient: Boolean,
    reduceAnimation: Boolean,
    imageUrl: String?,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    if (mode == PlayerBackgroundMode.ARTWORK) return

    val context = LocalPlatformContext.current
    var paletteColors by remember(imageUrl) {
        mutableStateOf(
            listOf(
                Color(0xFF4F2D7F),
                Color(0xFF9E3A64),
                Color(0xFF1F3B5C),
            ),
        )
    }
    LaunchedEffect(imageUrl) {
        if (!imageUrl.isNullOrBlank()) {
            prefetchArtworkPalette(context, imageUrl)?.colors?.takeIf { it.isNotEmpty() }?.let {
                paletteColors = it
            }
        }
    }

    val primaryAccent by animateColorAsState(
        targetValue = paletteColors.first(),
        animationSpec = tween(700),
        label = "bgAccent1",
    )
    val secondaryAccent by animateColorAsState(
        targetValue = paletteColors.getOrElse(1) { primaryAccent },
        animationSpec = tween(700),
        label = "bgAccent2",
    )

    val phase = if (animatedGradient && !reduceAnimation && active && mode != PlayerBackgroundMode.DARK) {
        val transition = rememberInfiniteTransition(label = "bgDrift")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "bgPhase",
        )
        p
    } else {
        0.35f
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (mode) {
            PlayerBackgroundMode.DARK -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF101014), Color(0xFF060608), Color.Black),
                            ),
                        ),
                )
            }
            PlayerBackgroundMode.ACCENT -> {
                val baseDark = lerp(primaryAccent, Color(0xFF0A0A0D), 0.72f)
                val midDark = lerp(primaryAccent, Color(0xFF060608), 0.86f)
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(
                        Brush.verticalGradient(
                            listOf(baseDark, midDark, Color(0xFF050507)),
                        ),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(primaryAccent.copy(alpha = 0.36f), Color.Transparent),
                            center = Offset(size.width * (0.25f + 0.5f * phase), size.height * 0.28f),
                            radius = size.maxDimension * 0.65f,
                        ),
                        center = Offset(size.width * (0.25f + 0.5f * phase), size.height * 0.28f),
                        radius = size.maxDimension * 0.65f,
                    )
                }
            }
            PlayerBackgroundMode.GRADIENT -> {
                val topColor = lerp(primaryAccent, Color(0xFF111116), 0.56f)
                val bottomColor = lerp(secondaryAccent, Color(0xFF060609), 0.78f)
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(
                        Brush.linearGradient(
                            colors = listOf(topColor, bottomColor, Color(0xFF060608)),
                            start = Offset(size.width * (0.15f + 0.7f * phase), 0f),
                            end = Offset(size.width * (0.85f - 0.7f * phase), size.height),
                        ),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(secondaryAccent.copy(alpha = 0.28f), Color.Transparent),
                            center = Offset(size.width * (0.8f - 0.55f * phase), size.height * 0.42f),
                            radius = size.maxDimension * 0.55f,
                        ),
                        center = Offset(size.width * (0.8f - 0.55f * phase), size.height * 0.42f),
                        radius = size.maxDimension * 0.55f,
                    )
                }
            }
            PlayerBackgroundMode.ARTWORK -> Unit
        }
    }
}

// ---- Display Names ----

fun playerLayoutStyleLabel(style: PlayerLayoutStyle): String = when (style) {
    PlayerLayoutStyle.CLASSIC -> "Classic"
    PlayerLayoutStyle.ARC -> "Arc"
    PlayerLayoutStyle.ASYMMETRIC -> "Asymmetric"
    PlayerLayoutStyle.CARD -> "Card"
    PlayerLayoutStyle.DISC -> "Disc"
    PlayerLayoutStyle.FULL_BLEED -> "Fluid Blend"
    PlayerLayoutStyle.CAPSULE -> "Capsule"
    PlayerLayoutStyle.M3_WAVY -> "M3 Wavy"
    PlayerLayoutStyle.M3_SCALLOP -> "M3 Scallop"
    PlayerLayoutStyle.M3_CLOVER -> "M3 Clover"
    PlayerLayoutStyle.M3_BURST -> "M3 Burst"
    PlayerLayoutStyle.VISTA -> "Vista"
    PlayerLayoutStyle.IMMERSIVE -> "Immersive"
}

// ---- Arc Curved Tick-Mark Progress Geometry ----

internal const val ARC_PROGRESS_START_DEG = 148f
internal const val ARC_PROGRESS_SWEEP_DEG = 116f
internal const val ARC_TICK_COUNT = 46

/**
 * Pure polar hit-test and projection helper mapping a pointer [offset] relative to
 * the circular artwork [center] onto `[0f..1f]` along the lower semicircular arc
 * spanning [startAngleDeg] (`148°` lower-left) through `90°` (6 o'clock) to `32°` (lower-right).
 */
internal fun arcSeekFractionFromOffset(
    offset: Offset,
    center: Offset,
    radiusPx: Float,
    hitSlopPx: Float,
    requireHitBand: Boolean,
    startAngleDeg: Float = ARC_PROGRESS_START_DEG,
    sweepDeg: Float = ARC_PROGRESS_SWEEP_DEG,
): Float? {
    if (radiusPx <= 0f || sweepDeg <= 0f) return null
    val dx = offset.x - center.x
    val dy = offset.y - center.y
    val distance = hypot(dx, dy)
    val endAngleDeg = startAngleDeg - sweepDeg
    if (requireHitBand) {
        if (abs(distance - radiusPx) > hitSlopPx) return null
        val minY = radiusPx * sin(Math.toRadians((startAngleDeg + 14.0))).toFloat() - hitSlopPx * 0.5f
        if (dy < minY) return null
    }
    var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    if (deg < 0f) deg += 360f
    val adjusted = if (deg > 270f) deg - 360f else deg
    if (requireHitBand && (adjusted > startAngleDeg + 18f || adjusted < endAngleDeg - 18f)) {
        return null
    }
    return ((startAngleDeg - adjusted) / sweepDeg).coerceIn(0f, 1f)
}

@Composable
private fun CoordinatedSongArtwork(
    song: Song,
    artShape: Shape,
    reduceAnimation: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = song,
        contentKey = { "${it.videoId}|${it.thumbnailUrl.orEmpty()}" },
        transitionSpec = {
            if (reduceAnimation) {
                fadeIn(tween(120)) togetherWith fadeOut(tween(120))
            } else {
                (fadeIn(tween(340, easing = FastOutSlowInEasing)) +
                    scaleIn(
                        initialScale = 0.94f,
                        animationSpec = spring(
                            dampingRatio = 0.85f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )) togetherWith
                    (fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                        scaleOut(targetScale = 0.97f, animationSpec = tween(220)))
            }
        },
        label = "coordinatedArtwork",
        modifier = modifier,
    ) { target ->
        val artModel = remember(target.videoId, target.thumbnailUrl) {
            target.thumbnailUrl?.artworkAt(PLAYER_ART_PX)
        }
        AsyncImage(
            model = artModel,
            contentDescription = target.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(artShape)
                .background(Color.White.copy(alpha = 0.08f)),
        )
    }
}

// ---- Styled Portrait Player Layouts (all non-Classic styles) ----

@Composable
internal fun StyledPortraitPlayerBody(
    style: PlayerLayoutStyle,
    song: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    position: PlaybackPosition,
    durationMs: Long,
    shown: () -> Float,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    hasPrevious: Boolean,
    hasNext: Boolean,
    pastRestartPoint: Boolean,
    controlsLocked: Boolean,
    repeatMode: Int,
    shuffleEnabled: Boolean,
    autoplayEnabled: Boolean,
    likeStatus: LikeStatus,
    signedIn: Boolean,
    accountName: String?,
    hideVolumeBar: Boolean,
    hideLyricsPreview: Boolean,
    syncedLyricsEnabled: Boolean,
    displayedLyrics: List<LyricLine>,
    lyricsUnavailable: Boolean,
    lyricsLoadingText: String,
    lyricsPlayhead: LyricPlayhead?,
    volumeLevel: () -> Float,
    onVolumeChange: (Float) -> Unit,
    onVolumeChangeFinished: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenOutput: () -> Unit,
    onListenTogether: () -> Unit,
    onOpenListenTogetherMembers: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    reduceAnimation: Boolean,
    compactPreview: Boolean = false,
    topChromeInset: Dp = 0.dp,
    bottomChromeInset: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val liked = likeStatus == LikeStatus.LIKE
    val previousEnabled = !controlsLocked && (hasPrevious || pastRestartPoint)
    val nextEnabled = !controlsLocked && hasNext

    val discRotation by rememberDiscRotation(isPlaying && !reduceAnimation && style == PlayerLayoutStyle.DISC)
    val unplayedTrackOpacity by PlayerSettings.unplayedTrackOpacity.collectAsStateWithLifecycle()
    val showTotalDuration by PlayerSettings.showTotalDuration.collectAsStateWithLifecycle()

    // Spring-based artwork scale breathing synced strictly to play state (never ticks on position).
    val artworkPlayScale by animateFloatAsState(
        targetValue = when {
            reduceAnimation -> 1f
            style == PlayerLayoutStyle.FULL_BLEED -> 1f
            compactPreview -> 1f
            isPlaying -> 1f
            else -> 0.935f
        },
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "artworkPlayScale",
    )

    val paddingH = if (compactPreview) 16.dp else 24.dp

    if (style == PlayerLayoutStyle.ARC) {
        ArcPlayerBody(
            song = song,
            isPlaying = isPlaying,
            isLoading = isLoading,
            artworkPlayScale = artworkPlayScale,
            durationMs = durationMs,
            shown = shown,
            showTotalDuration = showTotalDuration,
            unplayedOpacity = unplayedTrackOpacity,
            onScrub = onScrub,
            onScrubFinished = onScrubFinished,
            previousEnabled = previousEnabled,
            nextEnabled = nextEnabled,
            onPrevious = onPrevious,
            onPlayPause = onPlayPause,
            onNext = onNext,
            liked = liked,
            canLike = signedIn || song.localUri != null,
            repeatMode = repeatMode,
            shuffleEnabled = shuffleEnabled,
            onToggleLike = onToggleLike,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onOpenLyrics = onOpenLyrics,
            onOpenQueue = onOpenQueue,
            onOpenMenu = onOpenMenu,
            onOpenOutput = onOpenOutput,
            onOpenAlbum = onOpenAlbum,
            onOpenArtist = onOpenArtist,
            reduceAnimation = reduceAnimation,
            compactPreview = compactPreview,
            paddingH = paddingH,
            topChromeInset = topChromeInset,
            bottomChromeInset = bottomChromeInset,
            modifier = modifier,
        )
        return
    }

    if (style == PlayerLayoutStyle.FULL_BLEED) {
        FluidBlendPlayerBody(
            song = song,
            isPlaying = isPlaying,
            isLoading = isLoading,
            position = position,
            durationMs = durationMs,
            shown = shown,
            onScrub = onScrub,
            onScrubFinished = onScrubFinished,
            previousEnabled = previousEnabled,
            nextEnabled = nextEnabled,
            onPrevious = onPrevious,
            onPlayPause = onPlayPause,
            onNext = onNext,
            repeatMode = repeatMode,
            shuffleEnabled = shuffleEnabled,
            autoplayEnabled = autoplayEnabled,
            liked = liked,
            canLike = signedIn || song.localUri != null,
            accountName = accountName,
            hideVolumeBar = hideVolumeBar,
            hideLyricsPreview = hideLyricsPreview,
            syncedLyricsEnabled = syncedLyricsEnabled,
            displayedLyrics = displayedLyrics,
            lyricsUnavailable = lyricsUnavailable,
            lyricsLoadingText = lyricsLoadingText,
            lyricsPlayhead = lyricsPlayhead,
            volumeLevel = volumeLevel,
            onVolumeChange = onVolumeChange,
            onVolumeChangeFinished = onVolumeChangeFinished,
            onToggleLike = onToggleLike,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onToggleAutoplay = onToggleAutoplay,
            onOpenLyrics = onOpenLyrics,
            onOpenQueue = onOpenQueue,
            onOpenMenu = onOpenMenu,
            onOpenOutput = onOpenOutput,
            onListenTogether = onListenTogether,
            onOpenListenTogetherMembers = onOpenListenTogetherMembers,
            onOpenAlbum = onOpenAlbum,
            onOpenArtist = onOpenArtist,
            reduceAnimation = reduceAnimation,
            compactPreview = compactPreview,
            paddingH = paddingH,
            bottomChromeInset = bottomChromeInset,
            modifier = modifier,
        )
        return
    }

    if (style == PlayerLayoutStyle.ASYMMETRIC) {
        // Editorial asymmetric layout: large rounded square artwork on top + lower title/vertical right controls rail
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(top = topChromeInset, bottom = bottomChromeInset)
                .padding(horizontal = paddingH),
        ) {
            Spacer(Modifier.height(if (compactPreview) 8.dp else 10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.90f)
                        .aspectRatio(1f)
                        .graphicsLayer {
                            scaleX = artworkPlayScale
                            scaleY = artworkPlayScale
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    CoordinatedSongArtwork(
                        song = song,
                        artShape = RoundedCornerShape(24.dp),
                        reduceAnimation = reduceAnimation,
                        modifier = Modifier
                            .fillMaxSize()
                            .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp)),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                AnimatedContent(
                    targetState = song,
                    contentKey = { it.videoId },
                    transitionSpec = {
                        if (reduceAnimation) {
                            fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                        } else {
                            (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 16 }) togetherWith
                                (fadeOut(tween(180)) +
                                    slideOutHorizontally(tween(180)) { -it / 16 })
                        }
                    },
                    label = "asymMeta",
                    modifier = Modifier.weight(1f),
                ) { metaSong ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (!compactPreview) {
                            PlaybackQualityLabel(song = metaSong, isLoading = isLoading)
                            Spacer(Modifier.height(6.dp))
                        }
                        Text(
                            text = metaSong.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (compactPreview) 20.sp else 26.sp,
                                letterSpacing = (-0.6).sp,
                            ),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(enabled = !metaSong.albumId.isNullOrBlank()) {
                                metaSong.albumId?.let(onOpenAlbum)
                            },
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = metaSong.artist,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = if (compactPreview) 14.sp else 16.sp,
                            ),
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable {
                                onOpenArtist(metaSong.artistId, metaSong.artist)
                            },
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                // Vertical right control column
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (signedIn || song.localUri != null) {
                        StyleGlyphButton(
                            icon = if (liked) MoonwaveIcons.StarFilled else MoonwaveIcons.Star,
                            active = liked,
                            onClick = {
                                haptics.play(if (liked) Haptic.ToggleOff else Haptic.ToggleOn)
                                onToggleLike()
                            },
                        )
                    }
                    StyleGlyphButton(
                        icon = Icons.Rounded.SkipPrevious,
                        enabled = previousEnabled,
                        onClick = {
                            haptics.play(Haptic.SkipPrevious)
                            onPrevious()
                        },
                    )
                    StylePlayCircle(
                        isPlaying = isPlaying,
                        isLoading = isLoading,
                        size = if (compactPreview) 46.dp else 56.dp,
                        onClick = {
                            haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                            onPlayPause()
                        },
                    )
                    StyleGlyphButton(
                        icon = Icons.Rounded.SkipNext,
                        enabled = nextEnabled,
                        onClick = {
                            haptics.play(Haptic.SkipNext)
                            onNext()
                        },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            if (!compactPreview) {
                PlayerScrubber(
                    shown = shown,
                    durationMs = durationMs,
                    loading = false,
                    mixing = false,
                    transitionWindow = null,
                    onScrub = onScrub,
                    onScrubFinished = onScrubFinished,
                    isPlaying = isPlaying,
                    songKey = song.videoId,
                ) {}
                Spacer(Modifier.height(8.dp))
                PlayerActionRow(
                    lyricsOpen = false,
                    queueOpen = false,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    autoplayEnabled = autoplayEnabled,
                    onToggleLyrics = onOpenLyrics,
                    onToggleQueue = onOpenQueue,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onToggleAutoplay = onToggleAutoplay,
                    onOpenOutput = onOpenOutput,
                    onListenTogether = onListenTogether,
                    onOpenListenTogetherMembers = onOpenListenTogetherMembers,
                )
                Spacer(Modifier.height(14.dp))
            } else {
                CompactLinearProgress(
                    shown = shown,
                    durationMs = durationMs,
                    isPlaying = isPlaying,
                    songKey = song.videoId,
                    onScrub = onScrub,
                )
                Spacer(Modifier.height(10.dp))
            }
        }
        return
    }

    // Choose shape based on style for Card / Disc / Capsule / M3 Expressive / Vista / Immersive layouts
    val artShape: Shape = when (style) {
        PlayerLayoutStyle.DISC -> CircleShape
        PlayerLayoutStyle.CAPSULE -> RoundedCornerShape(36.dp)
        PlayerLayoutStyle.M3_WAVY -> shapeForExpressiveKind(expressiveShapeForSong(song.videoId, style.ordinal))
        PlayerLayoutStyle.M3_SCALLOP -> ScallopArtShape
        PlayerLayoutStyle.M3_CLOVER -> CloverArtShape
        PlayerLayoutStyle.M3_BURST -> BurstArtShape
        PlayerLayoutStyle.CARD -> RoundedCornerShape(22.dp)
        PlayerLayoutStyle.VISTA, PlayerLayoutStyle.IMMERSIVE -> RoundedCornerShape(26.dp)
        else -> RoundedCornerShape(18.dp)
    }

    // Centered / Card / Disc / M3 Expressive / Vista / Immersive layouts
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topChromeInset, bottom = bottomChromeInset)
            .padding(horizontal = paddingH),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if ((style == PlayerLayoutStyle.VISTA || style == PlayerLayoutStyle.IMMERSIVE) && !compactPreview) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    PlaybackQualityLabel(song = song, isLoading = isLoading)
                }
            }
        }

        // Artwork hero region
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (style == PlayerLayoutStyle.CARD) 0.86f else 0.84f)
                    .aspectRatio(1f)
                    .graphicsLayer {
                        scaleX = artworkPlayScale
                        scaleY = artworkPlayScale
                    }
                    .then(
                        if (style == PlayerLayoutStyle.CARD) {
                            Modifier
                                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(26.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(26.dp))
                                .padding(8.dp)
                        } else if (style == PlayerLayoutStyle.IMMERSIVE) {
                            Modifier.shadow(28.dp, artShape, clip = false)
                        } else Modifier,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                CoordinatedSongArtwork(
                    song = song,
                    artShape = artShape,
                    reduceAnimation = reduceAnimation,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (style == PlayerLayoutStyle.DISC) {
                                rotationZ = discRotation
                            }
                        }
                        .then(
                            if (style.isM3Expressive || style == PlayerLayoutStyle.VISTA) {
                                Modifier.border(1.dp, Color.White.copy(alpha = 0.16f), artShape)
                            } else Modifier,
                        ),
                )
                if (style == PlayerLayoutStyle.DISC) {
                    // Center spindle hole for vinyl Disc style
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.72f))
                            .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                    )
                }
            }
        }

        // Metadata + controls block
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(
                    targetState = song,
                    contentKey = { it.videoId },
                    transitionSpec = {
                        if (reduceAnimation) {
                            fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                        } else {
                            (fadeIn(tween(280, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 16 }) togetherWith
                                (fadeOut(tween(160)) +
                                    slideOutHorizontally(tween(160)) { -it / 16 })
                        }
                    },
                    label = "centeredMeta",
                    modifier = Modifier.weight(1f),
                ) { metaSong ->
                    Column(Modifier.fillMaxWidth()) {
                        MarqueeText(
                            text = metaSong.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = if (compactPreview) 17.sp else 21.sp,
                            ),
                            color = Color.White,
                            enabled = !compactPreview,
                            leading = if (metaSong.isExplicit == true) {
                                { ExplicitBadge(color = Color.White.copy(alpha = 0.65f)) }
                            } else null,
                            modifier = Modifier.clickable(enabled = !metaSong.albumId.isNullOrBlank()) {
                                metaSong.albumId?.let(onOpenAlbum)
                            },
                        )
                        Text(
                            text = metaSong.artist,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = if (compactPreview) 13.sp else 16.sp,
                            ),
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable {
                                onOpenArtist(metaSong.artistId, metaSong.artist)
                            },
                        )
                    }
                }
                if (signedIn || song.localUri != null) {
                    Spacer(Modifier.width(8.dp))
                    StyleGlyphButton(
                        icon = if (liked) MoonwaveIcons.StarFilled else MoonwaveIcons.Star,
                        active = liked,
                        onClick = {
                            haptics.play(if (liked) Haptic.ToggleOff else Haptic.ToggleOn)
                            onToggleLike()
                        },
                    )
                }
                if (!compactPreview) {
                    Spacer(Modifier.width(6.dp))
                    StyleGlyphButton(
                        icon = Icons.Rounded.MoreVert,
                        onClick = onOpenMenu,
                    )
                }
            }

            if (!compactPreview && syncedLyricsEnabled && !hideLyricsPreview && lyricsPlayhead != null) {
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(26.dp), contentAlignment = Alignment.CenterStart) {
                    CurrentLyricStrip(
                        lines = displayedLyrics,
                        trackKey = song.videoId,
                        playhead = lyricsPlayhead,
                        isPlaying = isPlaying && position.advancing,
                        durationMs = durationMs,
                        lyricsUnavailable = lyricsUnavailable,
                        loadingText = lyricsLoadingText,
                        onClick = onOpenLyrics,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            if (!compactPreview) {
                PlayerScrubber(
                    shown = shown,
                    durationMs = durationMs,
                    loading = false,
                    mixing = false,
                    transitionWindow = null,
                    onScrub = onScrub,
                    onScrubFinished = onScrubFinished,
                    isPlaying = isPlaying,
                    songKey = song.videoId,
                ) {
                    if (style != PlayerLayoutStyle.VISTA && style != PlayerLayoutStyle.IMMERSIVE) {
                        PlaybackQualityLabel(
                            song = song,
                            isLoading = isLoading,
                            modifier = Modifier.align(Alignment.Center).padding(horizontal = 8.dp),
                        )
                    }
                }
            } else {
                CompactLinearProgress(
                    shown = shown,
                    durationMs = durationMs,
                    isPlaying = isPlaying,
                    songKey = song.videoId,
                    onScrub = onScrub,
                )
            }

            Spacer(Modifier.height(if (compactPreview) 10.dp else 14.dp))

            // Transport controls: M3 expressive styles use pill-morph play button
            if (style.isM3Expressive || style == PlayerLayoutStyle.CAPSULE) {
                val playShapeRadius by animateDpAsState(
                    targetValue = if (isPlaying) 18.dp else 32.dp,
                    animationSpec = tween(220),
                    label = "m3PlayMorph",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (compactPreview) 40.dp else 48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(enabled = previousEnabled) {
                                haptics.play(Haptic.SkipPrevious)
                                onPrevious()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(Res.string.widget_previous),
                            tint = Color.White.copy(alpha = if (previousEnabled) 1f else 0.35f),
                            modifier = Modifier.size(if (compactPreview) 22.dp else 26.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(if (compactPreview) 66.dp else 88.dp)
                            .height(if (compactPreview) 46.dp else 60.dp)
                            .clip(RoundedCornerShape(playShapeRadius))
                            .background(Color.White)
                            .clickable {
                                haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                                onPlayPause()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(24.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                                tint = Color.Black,
                                modifier = Modifier.size(if (compactPreview) 28.dp else 34.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(if (compactPreview) 40.dp else 48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(enabled = nextEnabled) {
                                haptics.play(Haptic.SkipNext)
                                onNext()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = stringResource(Res.string.widget_next),
                            tint = Color.White.copy(alpha = if (nextEnabled) 1f else 0.35f),
                            modifier = Modifier.size(if (compactPreview) 22.dp else 26.dp),
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StyleGlyphButton(
                        icon = Icons.Rounded.SkipPrevious,
                        enabled = previousEnabled,
                        size = if (compactPreview) 40.dp else 48.dp,
                        onClick = {
                            haptics.play(Haptic.SkipPrevious)
                            onPrevious()
                        },
                    )
                    StylePlayCircle(
                        isPlaying = isPlaying,
                        isLoading = isLoading,
                        size = if (compactPreview) 50.dp else 66.dp,
                        onClick = {
                            haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                            onPlayPause()
                        },
                    )
                    StyleGlyphButton(
                        icon = Icons.Rounded.SkipNext,
                        enabled = nextEnabled,
                        size = if (compactPreview) 40.dp else 48.dp,
                        onClick = {
                            haptics.play(Haptic.SkipNext)
                            onNext()
                        },
                    )
                }
            }

            if (!compactPreview) {
                if (!hideVolumeBar) {
                    Spacer(Modifier.height(12.dp))
                    VolumeRow(
                        value = volumeLevel,
                        onValueChange = onVolumeChange,
                        onValueChangeFinished = onVolumeChangeFinished,
                    )
                }
                Spacer(Modifier.height(10.dp))
                PlayerActionRow(
                    lyricsOpen = false,
                    queueOpen = false,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    autoplayEnabled = autoplayEnabled,
                    onToggleLyrics = onOpenLyrics,
                    onToggleQueue = onOpenQueue,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onToggleAutoplay = onToggleAutoplay,
                    onOpenOutput = onOpenOutput,
                    onListenTogether = onListenTogether,
                    onOpenListenTogetherMembers = onOpenListenTogetherMembers,
                )
                Spacer(Modifier.height(14.dp))
                OutputCaption(
                    accountName = accountName,
                    onOpenOutput = onOpenOutput,
                    onOpenMembers = onOpenListenTogetherMembers,
                )
                Spacer(Modifier.height(14.dp))
            } else {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        MoonwaveIcons.LyricsQuote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp).clickable(onClick = onOpenLyrics),
                    )
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = null,
                        tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(16.dp).clickable(onClick = onToggleShuffle),
                    )
                    Icon(
                        if (repeatMode == 1) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = null,
                        tint = if (repeatMode != 0) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(16.dp).clickable(onClick = onCycleRepeat),
                    )
                    Icon(
                        MoonwaveIcons.Queue,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp).clickable(onClick = onOpenQueue),
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

// ---- Full-Screen Interactive Player Style Gallery Overlay ----

@Composable
fun PlayerStyleGalleryOverlay(
    initialStyle: PlayerLayoutStyle,
    currentSong: Song?,
    isPlaying: Boolean,
    isLoading: Boolean,
    position: PlaybackPosition,
    durationMs: Long,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    likeStatus: LikeStatus,
    onToggleLike: () -> Unit,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onApply: (PlayerLayoutStyle) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val styles = remember { PlayerLayoutStyle.entries }
    val initialIndex = remember(initialStyle) { styles.indexOf(initialStyle).coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = initialIndex) { styles.size }
    val currentStyle = styles[pagerState.currentPage]
    val haptics = rememberHaptics()
    val previewSong = remember(currentSong) {
        currentSong ?: Song(
            videoId = "preview",
            title = "VYPR MUSIC Audio",
            artist = "Select a track to control live playback",
            thumbnailUrl = null,
            durationText = "3:24",
            fromAutoplay = false,
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0C))
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Header: Back · <Style Name> Style
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                )
            }
            Text(
                text = "${playerLayoutStyleLabel(currentStyle)} Style",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.size(40.dp))
        }

        Spacer(Modifier.height(16.dp))

        // Live Interactive Pager of Player Style Cards
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 42.dp),
            pageSpacing = 14.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { page ->
            val pageStyle = styles[page]
            val selected = page == pagerState.currentPage
            val scale by animateFloatAsState(
                targetValue = if (selected) 1f else 0.92f,
                animationSpec = tween(220),
                label = "galleryScale",
            )
            val cardAlpha by animateFloatAsState(
                targetValue = if (selected) 1f else 0.62f,
                animationSpec = tween(220),
                label = "galleryAlpha",
            )
            val cardShape = RoundedCornerShape(28.dp)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        alpha = cardAlpha
                    }
                    .clip(cardShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF3E1919), Color(0xFF1A0D0E), Color(0xFF0E0E11)),
                        ),
                    )
                    .border(
                        width = if (pageStyle == initialStyle) 2.dp else 1.dp,
                        color = if (pageStyle == initialStyle) Color.White else Color.White.copy(alpha = 0.16f),
                        shape = cardShape,
                    ),
            ) {
                StyledPortraitPlayerBody(
                    style = pageStyle,
                    song = previewSong,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    position = position,
                    durationMs = durationMs,
                    shown = {
                        if (durationMs > 0L) (position.positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0.35f
                    },
                    onScrub = onSeekFraction,
                    onScrubFinished = {},
                    onPrevious = onPrevious,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    hasPrevious = currentSong != null,
                    hasNext = currentSong != null,
                    pastRestartPoint = position.positionMs > 3000L,
                    controlsLocked = currentSong == null,
                    repeatMode = repeatMode,
                    shuffleEnabled = shuffleEnabled,
                    autoplayEnabled = false,
                    likeStatus = likeStatus,
                    signedIn = true,
                    accountName = null,
                    hideVolumeBar = true,
                    hideLyricsPreview = true,
                    syncedLyricsEnabled = false,
                    displayedLyrics = emptyList(),
                    lyricsUnavailable = true,
                    lyricsLoadingText = "",
                    lyricsPlayhead = null,
                    volumeLevel = { 1f },
                    onVolumeChange = {},
                    onVolumeChangeFinished = {},
                    onToggleLike = onToggleLike,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onToggleAutoplay = {},
                    onOpenLyrics = onOpenLyrics,
                    onOpenQueue = onOpenQueue,
                    onOpenMenu = {},
                    onOpenOutput = {},
                    onListenTogether = {},
                    onOpenListenTogetherMembers = {},
                    onOpenAlbum = {},
                    onOpenArtist = { _, _ -> },
                    reduceAnimation = false,
                    compactPreview = true,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Dots indicator
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            styles.forEachIndexed { idx, _ ->
                val isCurrent = idx == pagerState.currentPage
                val dotW by animateDpAsState(
                    targetValue = if (isCurrent) 16.dp else 6.dp,
                    animationSpec = tween(200),
                    label = "dotW",
                )
                Box(
                    modifier = Modifier
                        .width(dotW)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (isCurrent) Color.White else Color.White.copy(alpha = 0.25f)),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Prominent Save / Apply pill button
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White)
                .clickable {
                    haptics.play(Haptic.Select)
                    onApply(currentStyle)
                }
                .padding(horizontal = 28.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Save",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.Black,
            )
        }
    }
}

// ---- Arc Player Layout (Curved Radial Tick-Mark Arc + Concentric Circular Art) ----

@Composable
private fun ArcPlayerBody(
    song: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    artworkPlayScale: Float,
    durationMs: Long,
    shown: () -> Float,
    showTotalDuration: Boolean,
    unplayedOpacity: Float,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    liked: Boolean,
    canLike: Boolean,
    repeatMode: Int,
    shuffleEnabled: Boolean,
    onToggleLike: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenOutput: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    reduceAnimation: Boolean,
    compactPreview: Boolean,
    paddingH: Dp,
    topChromeInset: Dp,
    bottomChromeInset: Dp,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val latestOnScrub by rememberUpdatedState(onScrub)
    val latestOnScrubFinished by rememberUpdatedState(onScrubFinished)
    val progressStyle by PlayerSettings.progressBarStyle.collectAsStateWithLifecycle()
    val waveEnabled by PlayerSettings.waveStylesEnabled.collectAsStateWithLifecycle()
    val wavePhaseState = remember { mutableFloatStateOf(0f) }
    val animateArcWave = waveEnabled && isPlaying && !reduceAnimation && !compactPreview
    LaunchedEffect(animateArcWave, progressStyle) {
        if (!animateArcWave) return@LaunchedEffect
        var lastNs = androidx.compose.runtime.withFrameNanos { it }
        while (true) {
            val nowNs = androidx.compose.runtime.withFrameNanos { it }
            val dtSec = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNs = nowNs
            wavePhaseState.floatValue = (wavePhaseState.floatValue + dtSec * 4.4f) % (2f * PI.toFloat() * 16f)
        }
    }
    val currentProgress = shown().coerceIn(0f, 1f)
    val elapsedMs = (currentProgress * durationMs).toLong().coerceAtLeast(0L)
    val elapsedLabel = formatTime(elapsedMs)
    val rightLabel = if (showTotalDuration && durationMs > 0L) {
        formatTime(durationMs)
    } else if (durationMs > 0L) {
        formatTime((durationMs - elapsedMs).coerceAtLeast(0L))
    } else {
        "0:00"
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Subtle bottom scrim so bottom-left white typography and right rail read cleanly over bright covers
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        0.75f to Color.Black.copy(alpha = 0.28f),
                        1.0f to Color.Black.copy(alpha = 0.56f),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = (topChromeInset - 14.dp).coerceAtLeast(0.dp), bottom = bottomChromeInset)
                .padding(horizontal = paddingH),
        ) {
            // Top hero region: large circular artwork + concentric lower radial tick-mark arc + outer timestamps
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val arcRingSpace = if (compactPreview) 22.dp else 30.dp
                val topOffset = if (compactPreview) 4.dp else 6.dp
                val artDiameter = minOf(
                    maxWidth - arcRingSpace * 2.2f,
                    maxHeight - topOffset - arcRingSpace * 1.35f,
                ).coerceAtLeast(if (compactPreview) 84.dp else 140.dp)

                val centerX = with(density) { (maxWidth / 2f).toPx() }
                val artRadiusPx = with(density) { (artDiameter / 2f).toPx() }
                val centerY = with(density) { topOffset.toPx() } + artRadiusPx
                val arcGapPx = with(density) { (if (compactPreview) 6.dp else 11.dp).toPx() }
                val tickLenPx = with(density) { (if (compactPreview) 5.5.dp else 9.dp).toPx() }
                val arcMidRadiusPx = artRadiusPx * artworkPlayScale + arcGapPx + tickLenPx * 0.5f
                val hitSlopPx = with(density) { 36.dp.toPx() }
                val labelOrbitPx = artRadiusPx * artworkPlayScale + arcGapPx + tickLenPx + with(density) {
                    (if (compactPreview) 11.dp else 15.dp).toPx()
                }

                // Concentric Circular Artwork near top center
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = topOffset)
                        .size(artDiameter)
                        .graphicsLayer {
                            scaleX = artworkPlayScale
                            scaleY = artworkPlayScale
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    CoordinatedSongArtwork(
                        song = song,
                        artShape = CircleShape,
                        reduceAnimation = reduceAnimation,
                        modifier = Modifier
                            .fillMaxSize()
                            .border(0.8.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                    )
                }

                // Curved Tick-Mark Progress Arc + Seek Thumb Pill + Touch/Drag Seeking
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (compactPreview) {
                                Modifier
                            } else {
                                Modifier.pointerInput(centerX, centerY, arcMidRadiusPx, hitSlopPx) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val initial = arcSeekFractionFromOffset(
                                            offset = down.position,
                                            center = Offset(centerX, centerY),
                                            radiusPx = arcMidRadiusPx,
                                            hitSlopPx = hitSlopPx,
                                            requireHitBand = true,
                                        ) ?: return@awaitEachGesture
                                        down.consume()
                                        haptics.play(Haptic.Tick)
                                        latestOnScrub(initial)
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) {
                                                change.consume()
                                                break
                                            }
                                            if (change.positionChanged()) {
                                                change.consume()
                                                val updated = arcSeekFractionFromOffset(
                                                    offset = change.position,
                                                    center = Offset(centerX, centerY),
                                                    radiusPx = arcMidRadiusPx,
                                                    hitSlopPx = hitSlopPx,
                                                    requireHitBand = false,
                                                )
                                                if (updated != null) {
                                                    latestOnScrub(updated)
                                                }
                                            }
                                        }
                                        latestOnScrubFinished()
                                    }
                                }
                            },
                        ),
                ) {
                    val innerR = artRadiusPx * artworkPlayScale + arcGapPx
                    val outerR = innerR + tickLenPx
                    drawArcStyledProgress(
                        style = progressStyle,
                        centerX = centerX,
                        centerY = centerY,
                        innerR = innerR,
                        outerR = outerR,
                        startDeg = ARC_PROGRESS_START_DEG,
                        sweepDeg = ARC_PROGRESS_SWEEP_DEG,
                        fraction = currentProgress,
                        phase = wavePhaseState.floatValue,
                        waveEnabled = waveEnabled,
                        unplayedOpacity = unplayedOpacity,
                        seedKey = song.videoId,
                        compactPreview = compactPreview,
                        playedColor = MoonwaveProgressAccent,
                        unplayedBaseColor = Color.White,
                        thumbColor = Color.White,
                    )
                }

                // Elapsed and Remaining/Total timestamps positioned cleanly outside the arc tips
                if (!compactPreview) {
                    val leftRad = Math.toRadians((ARC_PROGRESS_START_DEG + 10f).toDouble())
                    val rightRad = Math.toRadians((ARC_PROGRESS_START_DEG - ARC_PROGRESS_SWEEP_DEG - 10f).toDouble())
                    val leftX = centerX + cos(leftRad).toFloat() * labelOrbitPx
                    val leftY = centerY + sin(leftRad).toFloat() * labelOrbitPx
                    val rightX = centerX + cos(rightRad).toFloat() * labelOrbitPx
                    val rightY = centerY + sin(rightRad).toFloat() * labelOrbitPx

                    Text(
                        text = elapsedLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.4.sp,
                        ),
                        color = Color.White.copy(alpha = 0.85f),
                        softWrap = false,
                        maxLines = 1,
                        modifier = Modifier
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                layout(0, 0) {
                                    placeable.placeRelative(
                                        (leftX - placeable.width / 2f).roundToInt(),
                                        (leftY - placeable.height / 2f).roundToInt(),
                                    )
                                }
                            }
                            .graphicsLayer { rotationZ = 40f },
                    )
                    Text(
                        text = rightLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.4.sp,
                        ),
                        color = Color.White.copy(alpha = 0.85f),
                        softWrap = false,
                        maxLines = 1,
                        modifier = Modifier
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                layout(0, 0) {
                                    placeable.placeRelative(
                                        (rightX - placeable.width / 2f).roundToInt(),
                                        (rightY - placeable.height / 2f).roundToInt(),
                                    )
                                }
                            }
                            .graphicsLayer { rotationZ = -40f },
                    )
                }
            }

            Spacer(Modifier.height(if (compactPreview) 6.dp else 10.dp))

            // Bottom Section: Bold Title + Artist + Quality Pill (bottom-left) & Vertical Rail (bottom-right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = song,
                        contentKey = { it.videoId },
                        transitionSpec = {
                            if (reduceAnimation) {
                                fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                            } else {
                                (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 16 }) togetherWith
                                    (fadeOut(tween(180)) +
                                        slideOutHorizontally(tween(180)) { -it / 16 })
                            }
                        },
                        label = "arcMeta",
                    ) { metaSong ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = metaSong.title,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = if (compactPreview) 19.sp else 28.sp,
                                    lineHeight = if (compactPreview) 22.sp else 32.sp,
                                    letterSpacing = (-0.6).sp,
                                ),
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable(enabled = !metaSong.albumId.isNullOrBlank()) {
                                    metaSong.albumId?.let(onOpenAlbum)
                                },
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = metaSong.artist,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = if (compactPreview) 13.sp else 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable {
                                    onOpenArtist(metaSong.artistId, metaSong.artist)
                                },
                            )
                        }
                    }
                    if (!compactPreview) {
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            PlaybackQualityLabel(song = song, isLoading = isLoading)
                        }
                        Spacer(Modifier.height(12.dp))
                        // Secondary quick actions keeping shuffle, repeat, audio output & menu 1-tap reachable
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StyleGlyphButton(
                                icon = Icons.Rounded.Shuffle,
                                active = shuffleEnabled,
                                size = 36.dp,
                                onClick = {
                                    haptics.play(Haptic.ToggleOn)
                                    onToggleShuffle()
                                },
                            )
                            StyleGlyphButton(
                                icon = if (repeatMode == 1) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                active = repeatMode != 0,
                                size = 36.dp,
                                onClick = {
                                    haptics.play(Haptic.ToggleOn)
                                    onCycleRepeat()
                                },
                            )
                            StyleGlyphButton(
                                icon = Icons.Rounded.Headphones,
                                size = 36.dp,
                                onClick = onOpenOutput,
                            )
                            StyleGlyphButton(
                                icon = Icons.Rounded.MoreHoriz,
                                size = 36.dp,
                                onClick = onOpenMenu,
                            )
                        }
                    }
                }

                Spacer(Modifier.width(12.dp))

                // Right vertical control rail matching Reference Image 2
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (compactPreview) 5.dp else 10.dp),
                ) {
                    if (!compactPreview) {
                        StyleGlyphButton(
                            icon = Icons.Rounded.KeyboardArrowUp,
                            size = 38.dp,
                            onClick = onOpenLyrics,
                        )
                    }
                    if (canLike) {
                        StyleGlyphButton(
                            icon = if (liked) MoonwaveIcons.StarFilled else MoonwaveIcons.Star,
                            active = liked,
                            size = if (compactPreview) 34.dp else 40.dp,
                            onClick = {
                                haptics.play(if (liked) Haptic.ToggleOff else Haptic.ToggleOn)
                                onToggleLike()
                            },
                        )
                    }
                    StyleGlyphButton(
                        icon = Icons.Rounded.SkipPrevious,
                        enabled = previousEnabled,
                        size = if (compactPreview) 34.dp else 42.dp,
                        onClick = {
                            haptics.play(Haptic.SkipPrevious)
                            onPrevious()
                        },
                    )
                    StylePlayCircle(
                        isPlaying = isPlaying,
                        isLoading = isLoading,
                        size = if (compactPreview) 42.dp else 54.dp,
                        onClick = {
                            haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                            onPlayPause()
                        },
                    )
                    StyleGlyphButton(
                        icon = Icons.Rounded.SkipNext,
                        enabled = nextEnabled,
                        size = if (compactPreview) 34.dp else 42.dp,
                        onClick = {
                            haptics.play(Haptic.SkipNext)
                            onNext()
                        },
                    )
                    if (!compactPreview) {
                        StyleGlyphButton(
                            icon = MoonwaveIcons.Queue,
                            size = 38.dp,
                            onClick = onOpenQueue,
                        )
                    }
                }
            }

            Spacer(Modifier.height(if (compactPreview) 10.dp else 16.dp))
        }
    }
}

// ---- Fluid Blend (Edge-to-Edge Full-Screen Artwork) Player Layout ----

@Composable
private fun FluidBlendPlayerBody(
    song: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    position: PlaybackPosition,
    durationMs: Long,
    shown: () -> Float,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    repeatMode: Int,
    shuffleEnabled: Boolean,
    autoplayEnabled: Boolean,
    liked: Boolean,
    canLike: Boolean,
    accountName: String?,
    hideVolumeBar: Boolean,
    hideLyricsPreview: Boolean,
    syncedLyricsEnabled: Boolean,
    displayedLyrics: List<LyricLine>,
    lyricsUnavailable: Boolean,
    lyricsLoadingText: String,
    lyricsPlayhead: LyricPlayhead?,
    volumeLevel: () -> Float,
    onVolumeChange: (Float) -> Unit,
    onVolumeChangeFinished: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenOutput: () -> Unit,
    onListenTogether: () -> Unit,
    onOpenListenTogetherMembers: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    reduceAnimation: Boolean,
    compactPreview: Boolean,
    paddingH: Dp,
    bottomChromeInset: Dp,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    Box(modifier = modifier.fillMaxSize()) {
        // Edge-to-edge top hero artwork extending behind the status bar and blending seamlessly down into backdrop
        CoordinatedSongArtwork(
            song = song,
            artShape = RoundedCornerShape(0.dp),
            reduceAnimation = reduceAnimation,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(if (compactPreview) 0.56f else 0.62f)
                .align(Alignment.TopCenter)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Black,
                            0.56f to Color.Black,
                            0.84f to Color.Black.copy(alpha = 0.34f),
                            1.0f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        )

        // Contrast scrim ensuring crisp readability of title, waveform bar, and controls over vibrant covers
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.40f to Color.Transparent,
                        0.66f to Color.Black.copy(alpha = 0.34f),
                        1.0f to Color.Black.copy(alpha = 0.64f),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = PLAYER_MAX_WIDTH)
                .fillMaxWidth()
                .padding(horizontal = paddingH)
                .padding(bottom = bottomChromeInset),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(
                    targetState = song,
                    contentKey = { it.videoId },
                    transitionSpec = {
                        if (reduceAnimation) {
                            fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                        } else {
                            (fadeIn(tween(280, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 16 }) togetherWith
                                (fadeOut(tween(160)) +
                                    slideOutHorizontally(tween(160)) { -it / 16 })
                        }
                    },
                    label = "fluidMeta",
                    modifier = Modifier.weight(1f),
                ) { metaSong ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        MarqueeText(
                            text = metaSong.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = if (compactPreview) 17.sp else 22.sp,
                            ),
                            color = Color.White,
                            enabled = !compactPreview,
                            leading = if (metaSong.isExplicit == true) {
                                { ExplicitBadge(color = Color.White.copy(alpha = 0.65f)) }
                            } else null,
                            modifier = Modifier.clickable(enabled = !metaSong.albumId.isNullOrBlank()) {
                                metaSong.albumId?.let(onOpenAlbum)
                            },
                        )
                        Text(
                            text = metaSong.artist,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = if (compactPreview) 13.sp else 16.sp,
                            ),
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable {
                                onOpenArtist(metaSong.artistId, metaSong.artist)
                            },
                        )
                    }
                }
                if (canLike) {
                    Spacer(Modifier.width(8.dp))
                    StyleGlyphButton(
                        icon = if (liked) MoonwaveIcons.StarFilled else MoonwaveIcons.Star,
                        active = liked,
                        size = if (compactPreview) 36.dp else 40.dp,
                        onClick = {
                            haptics.play(if (liked) Haptic.ToggleOff else Haptic.ToggleOn)
                            onToggleLike()
                        },
                    )
                }
                if (!compactPreview) {
                    Spacer(Modifier.width(8.dp))
                    StyleGlyphButton(
                        icon = Icons.Rounded.MoreHoriz,
                        size = 40.dp,
                        onClick = onOpenMenu,
                    )
                }
            }

            if (!compactPreview && syncedLyricsEnabled && !hideLyricsPreview && lyricsPlayhead != null) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    CurrentLyricStrip(
                        lines = displayedLyrics,
                        trackKey = song.videoId,
                        playhead = lyricsPlayhead,
                        isPlaying = isPlaying && position.advancing,
                        durationMs = durationMs,
                        lyricsUnavailable = lyricsUnavailable,
                        loadingText = lyricsLoadingText,
                        onClick = onOpenLyrics,
                    )
                }
            }

            Spacer(Modifier.height(if (compactPreview) 8.dp else 10.dp))

            if (!compactPreview) {
                PlayerScrubber(
                    shown = shown,
                    durationMs = durationMs,
                    loading = false,
                    mixing = false,
                    transitionWindow = null,
                    onScrub = onScrub,
                    onScrubFinished = onScrubFinished,
                    isPlaying = isPlaying,
                    songKey = song.videoId,
                ) {
                    PlaybackQualityLabel(
                        song = song,
                        isLoading = isLoading,
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 8.dp),
                    )
                }
            } else {
                CompactLinearProgress(
                    shown = shown,
                    durationMs = durationMs,
                    isPlaying = isPlaying,
                    songKey = song.videoId,
                    onScrub = onScrub,
                )
            }

            Spacer(Modifier.height(if (compactPreview) 10.dp else 16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StyleGlyphButton(
                    icon = Icons.Rounded.SkipPrevious,
                    enabled = previousEnabled,
                    size = if (compactPreview) 40.dp else 52.dp,
                    onClick = {
                        haptics.play(Haptic.SkipPrevious)
                        onPrevious()
                    },
                )
                StylePlayCircle(
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    size = if (compactPreview) 50.dp else 68.dp,
                    onClick = {
                        haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                        onPlayPause()
                    },
                )
                StyleGlyphButton(
                    icon = Icons.Rounded.SkipNext,
                    enabled = nextEnabled,
                    size = if (compactPreview) 40.dp else 52.dp,
                    onClick = {
                        haptics.play(Haptic.SkipNext)
                        onNext()
                    },
                )
            }

            if (!compactPreview) {
                if (!hideVolumeBar) {
                    Spacer(Modifier.height(12.dp))
                    VolumeRow(
                        value = volumeLevel,
                        onValueChange = onVolumeChange,
                        onValueChangeFinished = onVolumeChangeFinished,
                    )
                }
                Spacer(Modifier.height(14.dp))
                PlayerActionRow(
                    lyricsOpen = false,
                    queueOpen = false,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    autoplayEnabled = autoplayEnabled,
                    onToggleLyrics = onOpenLyrics,
                    onToggleQueue = onOpenQueue,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onToggleAutoplay = onToggleAutoplay,
                    onOpenOutput = onOpenOutput,
                    onListenTogether = onListenTogether,
                    onOpenListenTogetherMembers = onOpenListenTogetherMembers,
                )
                Spacer(Modifier.height(14.dp))
                OutputCaption(
                    accountName = accountName,
                    onOpenOutput = onOpenOutput,
                    onOpenMembers = onOpenListenTogetherMembers,
                )
                Spacer(Modifier.height(14.dp))
            } else {
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

// ---- Helper Composable Primitives ----

@Composable
private fun rememberDiscRotation(spinning: Boolean): androidx.compose.runtime.State<Float> {
    val angle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(spinning) {
        if (!spinning) return@LaunchedEffect
        var last = androidx.compose.runtime.withFrameNanos { it }
        while (spinning) {
            val now = androidx.compose.runtime.withFrameNanos { it }
            val dtSec = (now - last) / 1_000_000_000f
            last = now
            angle.floatValue = (angle.floatValue + dtSec * 24f) % 360f
        }
    }
    return angle
}

@Composable
private fun StylePlayCircle(
    isPlaying: Boolean,
    isLoading: Boolean,
    size: Dp,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "playPressScale",
    )
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(Color.White)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = isLoading to isPlaying,
            transitionSpec = {
                (scaleIn(initialScale = 0.72f, animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)) +
                    fadeIn(tween(150))) togetherWith
                    (scaleOut(targetScale = 0.72f, animationSpec = tween(120)) + fadeOut(tween(120)))
            },
            label = "playIconMorph",
        ) { (loading, playing) ->
            if (loading) {
                CircularProgressIndicator(
                    color = Color.Black,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(size * 0.44f),
                )
            } else {
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "Pause" else "Play",
                    tint = Color.Black,
                    modifier = Modifier.size(size * 0.56f),
                )
            }
        }
    }
}

@Composable
private fun StyleGlyphButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    active: Boolean = false,
    size: Dp = 42.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "glyphPressScale",
    )
    val bgColor by animateColorAsState(
        targetValue = if (active) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f),
        animationSpec = tween(180),
        label = "glyphBg",
    )
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f),
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

@Composable
private fun CompactLinearProgress(
    shown: () -> Float,
    durationMs: Long,
    isPlaying: Boolean,
    songKey: String,
    onScrub: (Float) -> Unit,
) {
    val progressStyle by PlayerSettings.progressBarStyle.collectAsStateWithLifecycle()
    val waveEnabled by PlayerSettings.waveStylesEnabled.collectAsStateWithLifecycle()
    val unplayedOpacity by PlayerSettings.unplayedTrackOpacity.collectAsStateWithLifecycle()
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val p = shown().coerceIn(0f, 1f)
    Column(Modifier.fillMaxWidth()) {
        StyledProgressTrack(
            value = shown,
            style = progressStyle,
            waveEnabled = waveEnabled,
            unplayedOpacity = unplayedOpacity,
            isPlaying = isPlaying,
            reduceAnimation = reduceAnimation,
            onValueChange = onScrub,
            seedKey = songKey,
            durationMs = durationMs,
            compact = true,
        )
        Spacer(Modifier.height(2.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = formatCompactMs((p * durationMs).toLong()),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f),
            )
            Text(
                text = formatCompactMs(durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f),
            )
        }
    }
}

private fun formatCompactMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "$min:${sec.toString().padStart(2, '0')}"
}

// ---- Styled Lyrics & Queue Overlay Chrome (keeps custom PlayerLayoutStyle active!) ----

@Composable
internal fun StyledPanelTrackHeader(
    style: PlayerLayoutStyle,
    song: Song,
    panelTitle: String,
    liked: Boolean,
    canLike: Boolean,
    reduceAnimation: Boolean,
    onBack: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val thumbShape: Shape = when (style) {
        PlayerLayoutStyle.ARC, PlayerLayoutStyle.DISC -> CircleShape
        PlayerLayoutStyle.CAPSULE -> RoundedCornerShape(18.dp)
        PlayerLayoutStyle.M3_SCALLOP -> ScallopArtShape
        PlayerLayoutStyle.M3_CLOVER -> CloverArtShape
        PlayerLayoutStyle.M3_BURST -> BurstArtShape
        PlayerLayoutStyle.M3_WAVY -> shapeForExpressiveKind(expressiveShapeForSong(song.videoId, style.ordinal))
        else -> RoundedCornerShape(12.dp)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            CoordinatedSongArtwork(
                song = song,
                artShape = thumbShape,
                reduceAnimation = reduceAnimation,
                modifier = Modifier
                    .fillMaxSize()
                    .border(0.8.dp, Color.White.copy(alpha = 0.16f), thumbShape),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(enabled = !song.albumId.isNullOrBlank()) {
                    song.albumId?.let(onOpenAlbum)
                },
            )
            Text(
                text = "${song.artist} · $panelTitle",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable {
                    onOpenArtist(song.artistId, song.artist)
                },
            )
        }
        if (canLike) {
            Spacer(Modifier.width(8.dp))
            StyleGlyphButton(
                icon = if (liked) MoonwaveIcons.StarFilled else MoonwaveIcons.Star,
                active = liked,
                size = 38.dp,
                onClick = {
                    haptics.play(if (liked) Haptic.ToggleOff else Haptic.ToggleOn)
                    onToggleLike()
                },
            )
        }
        Spacer(Modifier.width(6.dp))
        StyleGlyphButton(
            icon = Icons.Rounded.MoreHoriz,
            size = 38.dp,
            onClick = onOpenMenu,
        )
        Spacer(Modifier.width(6.dp))
        StyleGlyphButton(
            icon = Icons.Rounded.KeyboardArrowDown,
            size = 38.dp,
            onClick = onBack,
        )
    }
}

@Composable
internal fun StyledPanelTransportRow(
    style: PlayerLayoutStyle,
    isPlaying: Boolean,
    isLoading: Boolean,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    if (style.isM3Expressive || style == PlayerLayoutStyle.CAPSULE) {
        val playShapeRadius by animateDpAsState(
            targetValue = if (isPlaying) 18.dp else 30.dp,
            animationSpec = tween(220),
            label = "panelM3PlayMorph",
        )
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(enabled = previousEnabled) {
                        haptics.play(Haptic.SkipPrevious)
                        onPrevious()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = if (previousEnabled) 1f else 0.35f),
                    modifier = Modifier.size(25.dp),
                )
            }
            Box(
                modifier = Modifier
                    .height(60.dp)
                    .width(if (isPlaying) 88.dp else 66.dp)
                    .clip(RoundedCornerShape(playShapeRadius))
                    .background(Color.White)
                    .clickable {
                        haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                        onPlayPause()
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.Black,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(24.dp),
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(enabled = nextEnabled) {
                        haptics.play(Haptic.SkipNext)
                        onNext()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = if (nextEnabled) 1f else 0.35f),
                    modifier = Modifier.size(25.dp),
                )
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StyleGlyphButton(
                icon = Icons.Rounded.SkipPrevious,
                enabled = previousEnabled,
                size = 48.dp,
                onClick = {
                    haptics.play(Haptic.SkipPrevious)
                    onPrevious()
                },
            )
            StylePlayCircle(
                isPlaying = isPlaying,
                isLoading = isLoading,
                size = 62.dp,
                onClick = {
                    haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                    onPlayPause()
                },
            )
            StyleGlyphButton(
                icon = Icons.Rounded.SkipNext,
                enabled = nextEnabled,
                size = 48.dp,
                onClick = {
                    haptics.play(Haptic.SkipNext)
                    onNext()
                },
            )
        }
    }
}
