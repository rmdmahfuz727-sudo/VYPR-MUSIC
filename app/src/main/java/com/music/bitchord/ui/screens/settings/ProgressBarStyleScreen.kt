package com.music.bitchord.ui.screens.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.ProgressBarStyle
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.MoonwaveProgressAccent
import com.music.bitchord.ui.player.MoonwaveProgressAccentSurface
import com.music.bitchord.ui.player.ProgressStyleGlyph
import com.music.bitchord.ui.player.StyledProgressTrack
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Native Jetpack Compose recreation of LooperMusic 3.3.5's Progress Bar Style
 * screen (`progress_bar_style_sheet`):
 * - Selected style badge + "Reset to defaults"
 * - Live interactive preview synchronized to MOONWAVE's real playback engine
 * - "Wave styles" toggle ("Draw the played part of the bar as a moving wave")
 * - Responsive 3-column grid of all 15 progress designs
 * - "Unplayed track opacity" slider with live percentage
 */
@Composable
fun ProgressBarStyleScreen(
    contentPadding: PaddingValues,
    currentSong: Song?,
    isPlaying: Boolean,
    position: PlaybackPosition,
    durationMs: Long,
    onPlayPause: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedStyle by AppSettings.progressBarStyle.collectAsStateWithLifecycle()
    val waveEnabled by AppSettings.waveStylesEnabled.collectAsStateWithLifecycle()
    val unplayedOpacity by AppSettings.unplayedTrackOpacity.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    val scrollState = rememberScrollState()

    var confirmReset by remember { mutableStateOf(false) }

    // Fallback preview clock only when no track is loaded in the player yet;
    // whenever currentSong != null, 100% driven by real player state & seek!
    val hasRealTrack = currentSong != null && durationMs > 0L
    var fallbackPlaying by remember { mutableStateOf(true) }
    var fallbackFraction by remember { mutableFloatStateOf(0.36f) }
    var draggingPreview by remember { mutableStateOf(false) }
    var scrubPreviewFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(hasRealTrack, fallbackPlaying) {
        if (hasRealTrack || !fallbackPlaying) return@LaunchedEffect
        while (true) {
            delay(100L)
            fallbackFraction = (fallbackFraction + 0.001f).let { if (it >= 0.98f) 0.12f else it }
        }
    }

    val effectivePlaying = if (hasRealTrack) isPlaying else fallbackPlaying
    val effectiveDurationMs = if (hasRealTrack) durationMs else 204_000L // 03:24
    val shownFraction: () -> Float = {
        when {
            draggingPreview -> scrubPreviewFraction
            hasRealTrack -> (position.positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
            else -> fallbackFraction
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SettingsTokens.pageBackground())
            .verticalScroll(scrollState)
            .padding(contentPadding)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(6.dp))

        // Header card: selected style glyph + title/subtitle + Reset to defaults
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MoonwaveProgressAccentSurface)
                    .border(1.dp, MoonwaveProgressAccent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                ProgressStyleGlyph(style = selectedStyle, tint = MoonwaveProgressAccent)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.progress_bar_style),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = selectedStyle.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SettingsTokens.mutedText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(SettingsTokens.elevatedContainer())
                    .clickable {
                        haptics.play(Haptic.Tap)
                        confirmReset = true
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = MoonwaveProgressAccent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.reset_to_defaults),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MoonwaveProgressAccent,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Live Interactive Preview Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .editorialCardSurface(shape = RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            if (currentSong != null) {
                Text(
                    text = "${currentSong.title} · ${currentSong.artist}",
                    style = MaterialTheme.typography.labelMedium,
                    color = SettingsTokens.mutedText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    StyledProgressTrack(
                        value = shownFraction,
                        style = selectedStyle,
                        waveEnabled = waveEnabled,
                        unplayedOpacity = unplayedOpacity,
                        isPlaying = effectivePlaying,
                        reduceAnimation = reduceAnimation,
                        seedKey = currentSong?.videoId ?: selectedStyle.name,
                        durationMs = effectiveDurationMs,
                        onValueChange = { f ->
                            draggingPreview = true
                            scrubPreviewFraction = f
                            if (hasRealTrack) {
                                onSeekFraction(f)
                            } else {
                                fallbackFraction = f
                            }
                        },
                        onValueChangeFinished = {
                            draggingPreview = false
                        },
                    )
                    Spacer(Modifier.height(4.dp))
                    val fNow = shownFraction().coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatProgressClock((fNow * effectiveDurationMs).toLong()),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                        )
                        Text(
                            text = formatProgressClock(effectiveDurationMs),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = SettingsTokens.mutedText(),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SettingsTokens.elevatedContainer())
                        .clickable {
                            haptics.play(if (effectivePlaying) Haptic.Pause else Haptic.Resume)
                            if (hasRealTrack) {
                                onPlayPause()
                            } else {
                                fallbackPlaying = !fallbackPlaying
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (effectivePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (effectivePlaying) R.string.pause else R.string.play),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Wave Styles Switch Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .editorialCardSurface(shape = RoundedCornerShape(18.dp))
                .clickable {
                    val next = !waveEnabled
                    haptics.play(if (next) Haptic.ToggleOn else Haptic.ToggleOff)
                    AppSettings.setWaveStylesEnabled(next)
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.wave_styles),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.wave_styles_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = SettingsTokens.mutedText(),
                )
            }
            Spacer(Modifier.width(12.dp))
            IosSwitch(
                checked = waveEnabled,
                onCheckedChange = AppSettings::setWaveStylesEnabled,
            )
        }

        Spacer(Modifier.height(14.dp))

        // Responsive 3-column grid of all 15 ProgressBarStyle options
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cols = if (maxWidth < 300.dp) 2 else 3
            val rows = remember(cols) { ProgressBarStyle.entries.chunked(cols) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowItems.forEach { style ->
                            ProgressStyleGridCard(
                                style = style,
                                selected = style == selectedStyle,
                                reduceAnimation = reduceAnimation,
                                onClick = {
                                    haptics.play(Haptic.Select)
                                    AppSettings.setProgressBarStyle(style)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(cols - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Unplayed Track Opacity Slider Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .editorialCardSurface(shape = RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.unplayed_track_opacity),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${(unplayedOpacity * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MoonwaveProgressAccent,
                )
            }
            Spacer(Modifier.height(6.dp))
            Slider(
                value = unplayedOpacity,
                onValueChange = { AppSettings.setUnplayedTrackOpacity(it) },
                valueRange = ProgressBarStyle.MIN_UNPLAYED_OPACITY..ProgressBarStyle.MAX_UNPLAYED_OPACITY,
                colors = SliderDefaults.colors(
                    thumbColor = MoonwaveProgressAccent,
                    activeTrackColor = MoonwaveProgressAccent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                ),
            )
        }

        Spacer(Modifier.height(36.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.reset_to_defaults)) },
            text = { Text(stringResource(R.string.reset_progress_defaults_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    AppSettings.resetProgressBarDefaults()
                    confirmReset = false
                }) {
                    Text(stringResource(R.string.reset_to_defaults), color = MoonwaveProgressAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun ProgressStyleGridCard(
    style: ProgressBarStyle,
    selected: Boolean,
    reduceAnimation: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (selected || reduceAnimation) 1f else 0.985f,
        animationSpec = tween(160),
        label = "styleTileScale",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) MoonwaveProgressAccentSurface else SettingsTokens.cardContainer(),
        animationSpec = tween(180),
        label = "styleTileBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MoonwaveProgressAccent else Color.White.copy(alpha = 0.08f),
        animationSpec = tween(180),
        label = "styleTileBorder",
    )
    val inkColor by animateColorAsState(
        targetValue = if (selected) MoonwaveProgressAccent else MaterialTheme.colorScheme.onBackground,
        animationSpec = tween(180),
        label = "styleTileInk",
    )
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(82.dp)
            .clip(shape)
            .background(bgColor)
            .border(width = if (selected) 1.5.dp else 0.7.dp, color = borderColor, shape = shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
            ProgressStyleGlyph(style = style, tint = inkColor)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = style.displayName,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp,
            ),
            color = inkColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatProgressClock(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "${min.toString().padStart(2, '0')}:${sec.toString().padStart(2, '0')}"
}
