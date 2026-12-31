package com.music.bitchord.ui.screens.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.navigation.AppRoute
import com.music.bitchord.ui.screens.SettingsCategory
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal val SettingsGridCardCornerRadius = 20.dp
private val SettingsGridCardShape = RoundedCornerShape(SettingsGridCardCornerRadius)
private val SettingsGridCardColor = Color(0xFF171718)
private val SettingsSectionLabelColor = Color(0xFFAEAEB2)
private val SettingsCardHeight = 108.dp
private val SettingsGridGap = 10.dp

@Composable
internal fun SettingsGridContent(
    recommendations: List<SettingsRecommendation>,
    reduceAnimation: Boolean,
    onOpenSection: (SettingsCategory) -> Unit,
    onOpenDestination: (SettingDestination) -> Unit,
    onOpenRoute: (AppRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        if (recommendations.isNotEmpty()) {
            SettingsStaggeredBlock(index = 0, reduceAnimation = reduceAnimation) {
                Column(Modifier.fillMaxWidth()) {
                    SettingsGridSectionTitle(
                        text = stringResource(R.string.recommended_for_you),
                        topPadding = 2.dp,
                    )
                    GridRecommendationsCard(
                        recommendations = recommendations,
                        onOpenDestination = onOpenDestination,
                    )
                }
            }
        }

        // Audio & Playback
        SettingsStaggeredBlock(index = 1, reduceAnimation = reduceAnimation) {
            Column(Modifier.fillMaxWidth()) {
                SettingsGridSectionTitle(
                    text = stringResource(R.string.settings_grid_section_audio),
                    topPadding = if (recommendations.isNotEmpty()) 22.dp else 2.dp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SettingsGridGap),
                ) {
                    SettingsGridCard(
                        title = stringResource(SettingsCategory.AUDIO_LAB.title),
                        icon = SettingsCategory.AUDIO_LAB.icon,
                        reduceAnimation = reduceAnimation,
                        onClick = { onOpenSection(SettingsCategory.AUDIO_LAB) },
                        modifier = Modifier.weight(1f),
                        artwork = { AudioLabCardArtwork() },
                    )
                    SettingsGridCard(
                        title = stringResource(SettingsCategory.PLAYBACK.title),
                        icon = SettingsCategory.PLAYBACK.icon,
                        reduceAnimation = reduceAnimation,
                        onClick = { onOpenSection(SettingsCategory.PLAYBACK) },
                        modifier = Modifier.weight(1f),
                        artwork = { PlaybackCardArtwork() },
                    )
                }
            }
        }

        // App Behaviour and looks
        SettingsStaggeredBlock(index = 2, reduceAnimation = reduceAnimation) {
            Column(Modifier.fillMaxWidth()) {
                SettingsGridSectionTitle(
                    text = stringResource(R.string.settings_grid_section_behaviour_looks),
                )
                Column(verticalArrangement = Arrangement.spacedBy(SettingsGridGap)) {
                    SettingsGridCard(
                        title = stringResource(SettingsCategory.CUSTOMIZATION.title),
                        icon = SettingsCategory.CUSTOMIZATION.icon,
                        reduceAnimation = reduceAnimation,
                        onClick = { onOpenSection(SettingsCategory.CUSTOMIZATION) },
                        modifier = Modifier.fillMaxWidth(),
                        artwork = { CustomisationsCardArtwork() },
                    )
                    SettingsGridCard(
                        title = stringResource(SettingsCategory.NOW_PLAYING.title),
                        icon = SettingsCategory.NOW_PLAYING.icon,
                        reduceAnimation = reduceAnimation,
                        onClick = { onOpenSection(SettingsCategory.NOW_PLAYING) },
                        modifier = Modifier.fillMaxWidth(),
                        artwork = { NowPlayingCardArtwork() },
                    )
                }
            }
        }

        // Integrations & modules
        SettingsStaggeredBlock(index = 3, reduceAnimation = reduceAnimation) {
            Column(Modifier.fillMaxWidth()) {
                SettingsGridSectionTitle(
                    text = stringResource(R.string.settings_grid_section_integrations_module),
                )
                Column(verticalArrangement = Arrangement.spacedBy(SettingsGridGap)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SettingsGridGap),
                    ) {
                        SettingsGridCard(
                            title = stringResource(SettingsCategory.INTEGRATIONS.title),
                            icon = SettingsCategory.INTEGRATIONS.icon,
                            reduceAnimation = reduceAnimation,
                            onClick = { onOpenSection(SettingsCategory.INTEGRATIONS) },
                            modifier = Modifier.weight(1f),
                            artwork = { IntegrationsCardArtwork() },
                        )
                        SettingsGridCard(
                            title = stringResource(SettingsCategory.MODULES.title),
                            icon = SettingsCategory.MODULES.icon,
                            reduceAnimation = reduceAnimation,
                            onClick = { onOpenSection(SettingsCategory.MODULES) },
                            modifier = Modifier.weight(1f),
                            artwork = { ModuleManagerCardArtwork() },
                        )
                    }
                    SettingsGridCard(
                        title = stringResource(SettingsCategory.DEVICE_INTEGRATION.title),
                        icon = SettingsCategory.DEVICE_INTEGRATION.icon,
                        reduceAnimation = reduceAnimation,
                        onClick = { onOpenSection(SettingsCategory.DEVICE_INTEGRATION) },
                        modifier = Modifier.fillMaxWidth(),
                        artwork = { DeviceIntegrationCardArtwork() },
                    )
                }
            }
        }

        // Storage (About & Support Us intentionally removed from Settings)
        SettingsStaggeredBlock(index = 4, reduceAnimation = reduceAnimation) {
            Column(Modifier.fillMaxWidth()) {
                SettingsGridSectionTitle(
                    text = stringResource(R.string.settings_grid_section_app_usage),
                )
                SettingsGridCard(
                    title = stringResource(SettingsCategory.STORAGE.title),
                    icon = SettingsCategory.STORAGE.icon,
                    reduceAnimation = reduceAnimation,
                    onClick = { onOpenSection(SettingsCategory.STORAGE) },
                    modifier = Modifier.fillMaxWidth(),
                    artwork = { StorageCardArtwork() },
                )
            }
        }
    }
}

@Composable
private fun SettingsStaggeredBlock(
    index: Int,
    reduceAnimation: Boolean,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(if (reduceAnimation) 1f else 0f) }
    LaunchedEffect(reduceAnimation) {
        if (reduceAnimation) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        delay(index * 16L)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        )
    }
    Box(
        modifier = Modifier.graphicsLayer {
            val v = progress.value
            alpha = v
            translationY = (1f - v) * 10.dp.toPx()
        },
    ) {
        content()
    }
}

@Composable
private fun SettingsGridSectionTitle(
    text: String,
    topPadding: Dp = 22.dp,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 18.sp,
        ),
        color = if (SettingsTokens.isDark()) SettingsSectionLabelColor else SettingsTokens.mutedText(),
        modifier = Modifier.padding(top = topPadding, bottom = 10.dp),
    )
}

@Composable
private fun GridRecommendationsCard(
    recommendations: List<SettingsRecommendation>,
    onOpenDestination: (SettingDestination) -> Unit,
) {
    val bg = if (SettingsTokens.isDark()) SettingsGridCardColor else SettingsTokens.cardContainer()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SettingsGridCardShape)
            .background(bg),
    ) {
        recommendations.forEachIndexed { index, recommendation ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(0.8.dp)
                        .background(SettingsTokens.hairline()),
                )
            }
            val breadcrumb = when (val dest = recommendation.destination) {
                is SettingDestination.Section -> stringResource(dest.category.title)
                is SettingDestination.Choice -> stringResource(dest.choice.title)
                is SettingDestination.Route -> stringResource(R.string.settings)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenDestination(recommendation.destination) }
                    .padding(horizontal = 18.dp, vertical = 15.dp),
            ) {
                Icon(
                    imageVector = recommendation.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.height(7.dp))
                Text(
                    text = stringResource(recommendation.titleRes),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "settings/${breadcrumb.lowercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Normal,
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                    ),
                    color = SettingsTokens.mutedText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun SettingsGridCard(
    title: String,
    icon: ImageVector,
    reduceAnimation: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    artwork: @Composable BoxScope.() -> Unit,
) {
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }
    val dark = SettingsTokens.isDark()
    val bgColor = if (dark) SettingsGridCardColor else SettingsTokens.cardContainer()
    Box(
        modifier = modifier
            .pressBounce(interaction, reduceAnimation, pressedScale = 0.968f)
            .height(SettingsCardHeight)
            .clip(SettingsGridCardShape)
            .background(bgColor)
            .border(
                width = 0.5.dp,
                color = if (dark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f),
                shape = SettingsGridCardShape,
            )
            .clickable(interactionSource = interaction, indication = null) {
                haptics.play(Haptic.Tap)
                onClick()
            },
    ) {
        artwork()
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 16.dp, bottom = 15.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.5.sp,
                    lineHeight = 18.sp,
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.94f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun SettingsViewSwitcher(
    isGridView: Boolean,
    onSelectGrid: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val pillWidth = 116.dp
    val pillHeight = 42.dp
    val innerPad = 4.dp
    val segmentWidth = (pillWidth - innerPad * 2) / 2
    val pillShape = remember { RoundedCornerShape(21.dp) }
    val thumbShape = remember { RoundedCornerShape(17.dp) }

    val slideFraction = animateFloatAsState(
        targetValue = if (isGridView) 0f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "settingsViewPill",
    )

    val gridDesc = stringResource(R.string.settings_view_grid)
    val listDesc = stringResource(R.string.settings_view_list)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        SettingsGridSectionTitle(
            text = stringResource(R.string.settings_view_label),
            topPadding = 24.dp,
        )
        Box(
            modifier = Modifier
                .size(width = pillWidth, height = pillHeight)
                .clip(pillShape)
                .background(if (SettingsTokens.isDark()) Color(0xFF232325) else SettingsTokens.cardContainer()),
        ) {
            Box(
                modifier = Modifier
                    .padding(innerPad)
                    .size(width = segmentWidth, height = pillHeight - innerPad * 2)
                    .graphicsLayer {
                        translationX = slideFraction.value * size.width
                    }
                    .clip(thumbShape)
                    .background(if (SettingsTokens.isDark()) Color(0xFF3E3E42) else SettingsTokens.elevatedContainer()),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(1.dp)
                    .height(16.dp)
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.20f)),
            )
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            contentDescription = gridDesc
                            selected = isGridView
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                        ) {
                            if (!isGridView) haptics.play(Haptic.Tap)
                            onSelectGrid(true)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridView,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isGridView) 0.95f else 0.55f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            contentDescription = listDesc
                            selected = !isGridView
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                        ) {
                            if (isGridView) haptics.play(Haptic.Tap)
                            onSelectGrid(false)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = if (!isGridView) 0.95f else 0.55f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

// --- Cached decorative vector artworks (zero per-frame allocations) ---

@Composable
private fun BoxScope.AudioLabCardArtwork() {
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val barColor = Color(0xFF42623B)
                val barW = 16.dp.toPx()
                val corner = CornerRadius(barW / 2f, barW / 2f)
                val gap = 22.dp.toPx()
                val baseX = size.width * 0.72f
                val pivot = Offset(size.width * 0.78f, size.height * 0.28f)
                onDrawBehind {
                    rotate(degrees = 20f, pivot = pivot) {
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(baseX - gap, -22.dp.toPx()),
                            size = Size(barW, 72.dp.toPx()),
                            cornerRadius = corner,
                        )
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(baseX, -24.dp.toPx()),
                            size = Size(barW, 102.dp.toPx()),
                            cornerRadius = corner,
                        )
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(baseX + gap, -18.dp.toPx()),
                            size = Size(barW, 74.dp.toPx()),
                            cornerRadius = corner,
                        )
                    }
                }
            },
    )
}

@Composable
private fun BoxScope.AudioQualityCardArtwork() {
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val accent = Color(0xFF334957)
                val muted = Color(0xFF263540)
                val barW = 7.dp.toPx()
                val gap = 12.dp.toPx()
                val corner = CornerRadius(barW / 2f, barW / 2f)
                val heights = floatArrayOf(0.26f, 0.48f, 0.72f, 0.42f, 0.86f, 0.62f, 0.34f, 0.56f, 0.30f)
                val startX = size.width - (heights.size * gap) - 18.dp.toPx()
                val midY = size.height * 0.5f
                onDrawBehind {
                    heights.forEachIndexed { index, frac ->
                        val h = size.height * frac
                        drawRoundRect(
                            color = if (index % 2 == 0) accent else muted,
                            topLeft = Offset(startX + index * gap, midY - h / 2f),
                            size = Size(barW, h),
                            cornerRadius = corner,
                        )
                    }
                }
            },
    )
}

@Composable
private fun BoxScope.PlaybackCardArtwork() {
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val color = Color(0xFF342E42)
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(w * 0.64f, h * 0.28f)
                    lineTo(w * 1.06f, h * 0.38f)
                    lineTo(w * 0.80f, h * 1.06f)
                    close()
                }
                onDrawBehind {
                    drawPath(path, color = color)
                }
            },
    )
}

@Composable
private fun BoxScope.CustomisationsCardArtwork() {
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val discColor = Color(0xFF23252C)
                val topWashColor = Color(0xFF243B27)
                val redDot = Color(0xFF7B4145)
                val greenDot = Color(0xFF396C3B)
                val blueDot = Color(0xFF34357A)
                val w = size.width
                val h = size.height
                val discCenter = Offset(w * 0.84f, h * 0.34f)
                val discRadius = h * 0.86f
                val washCenter = Offset(w * 0.90f, h * 0.06f)
                val washRadius = h * 0.42f
                val dotR = 11.5.dp.toPx()
                onDrawBehind {
                    drawCircle(color = discColor, radius = discRadius, center = discCenter)
                    drawCircle(color = topWashColor, radius = washRadius, center = washCenter)
                    drawCircle(color = redDot, radius = dotR, center = Offset(w * 0.72f, h * 0.35f))
                    drawCircle(color = greenDot, radius = dotR, center = Offset(w * 0.80f, h * 0.62f))
                    drawCircle(color = blueDot, radius = dotR, center = Offset(w * 0.91f, h * 0.65f))
                }
            },
    )
}

@Composable
private fun BoxScope.NowPlayingCardArtwork() {
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val color = Color(0xFF1A5056)
                val boxSize = 84.dp.toPx()
                val radius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                val topLeft = Offset(size.width * 0.62f, -20.dp.toPx())
                val pivot = Offset(topLeft.x + boxSize / 2f, topLeft.y + boxSize / 2f)
                onDrawBehind {
                    rotate(degrees = 12f, pivot = pivot) {
                        drawRoundRect(
                            color = color,
                            topLeft = topLeft,
                            size = Size(boxSize, boxSize),
                            cornerRadius = radius,
                        )
                    }
                }
            },
    )
}

@Composable
private fun BoxScope.ProgressStyleCardArtwork() {
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val color = Color(0xFF1F5424)
                val stroke = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(w * 0.78f, -10.dp.toPx())
                    lineTo(w * 0.70f, h * 0.32f)
                    lineTo(w * 1.06f, h * 0.44f)
                    moveTo(w * 0.72f, h * 0.30f)
                    lineTo(w * 1.08f, -6.dp.toPx())
                }
                onDrawBehind {
                    drawPath(path, color = color, style = stroke)
                }
            },
    )
}

@Composable
private fun BoxScope.SecurityCardArtwork() {
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val shieldColor = Color(0xFF5A3F21)
                val cx = size.width * 0.84f
                val cy = size.height * 0.72f
                val sw = 44.dp.toPx()
                val sh = 50.dp.toPx()
                val shieldPath = Path().apply {
                    moveTo(cx, cy - sh * 0.56f)
                    lineTo(cx + sw * 0.52f, cy - sh * 0.34f)
                    lineTo(cx + sw * 0.46f, cy + sh * 0.20f)
                    quadraticTo(cx + sw * 0.32f, cy + sh * 0.48f, cx, cy + sh * 0.62f)
                    quadraticTo(cx - sw * 0.32f, cy + sh * 0.48f, cx - sw * 0.46f, cy + sh * 0.20f)
                    lineTo(cx - sw * 0.52f, cy - sh * 0.34f)
                    close()
                }
                onDrawBehind {
                    rotate(degrees = -12f, pivot = Offset(cx, cy)) {
                        drawPath(shieldPath, color = shieldColor)
                        drawCircle(
                            color = SettingsGridCardColor,
                            radius = 6.dp.toPx(),
                            center = Offset(cx, cy + 2.dp.toPx()),
                        )
                    }
                }
            },
    )
}

@Composable
private fun BoxScope.IntegrationsCardArtwork() {
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val color = Color(0xFF414E34)
                val stroke = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val cx = size.width * 0.78f
                val cy = size.height * 0.25f
                val ringR = 20.dp.toPx()
                val dotR = 7.dp.toPx()
                val stemPath = Path().apply {
                    moveTo(cx, cy - ringR)
                    lineTo(cx + 3.dp.toPx(), -14.dp.toPx())
                    moveTo(cx - 14.dp.toPx(), -6.dp.toPx())
                    lineTo(cx - 14.dp.toPx(), 12.dp.toPx())
                    moveTo(cx + ringR, cy - 3.dp.toPx())
                    lineTo(size.width + 12.dp.toPx(), cy - 10.dp.toPx())
                }
                onDrawBehind {
                    drawCircle(color = color, radius = ringR, center = Offset(cx, cy), style = stroke)
                    drawCircle(color = color, radius = dotR, center = Offset(cx, cy))
                    drawPath(stemPath, color = color, style = stroke)
                }
            },
    )
}

@Composable
private fun BoxScope.ModuleManagerCardArtwork() {
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val color = Color(0xFF474952)
                val cx = size.width * 0.74f
                val cy = size.height * 0.26f
                val r = 21.dp.toPx()
                val dx = r * 0.88f
                val dy = r * 0.50f
                val topFace = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + dx, cy - dy)
                    lineTo(cx, cy)
                    lineTo(cx - dx, cy - dy)
                    close()
                }
                val leftFace = Path().apply {
                    moveTo(cx - dx, cy - dy)
                    lineTo(cx, cy)
                    lineTo(cx, cy + r)
                    lineTo(cx - dx, cy + dy)
                    close()
                }
                val rightFace = Path().apply {
                    moveTo(cx + dx, cy - dy)
                    lineTo(cx, cy)
                    lineTo(cx, cy + r)
                    lineTo(cx + dx, cy + dy)
                    close()
                }
                val seamStroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val arcStroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                val arcRect = Rect(
                    left = cx - 44.dp.toPx(),
                    top = cy - 42.dp.toPx(),
                    right = cx + 44.dp.toPx(),
                    bottom = cy + 44.dp.toPx(),
                )
                onDrawBehind {
                    drawArc(
                        color = color.copy(alpha = 0.75f),
                        startAngle = -70f,
                        sweepAngle = 125f,
                        useCenter = false,
                        topLeft = arcRect.topLeft,
                        size = arcRect.size,
                        style = arcStroke,
                    )
                    drawPath(topFace, color = color)
                    drawPath(leftFace, color = color.copy(alpha = 0.82f))
                    drawPath(rightFace, color = color.copy(alpha = 0.65f))
                    drawPath(topFace, color = SettingsGridCardColor, style = seamStroke)
                }
            },
    )
}

@Composable
private fun BoxScope.DeviceIntegrationCardArtwork() {
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val strokeColor = Color(0xFF2E323D)
                val stroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val w = size.width
                val h = size.height
                onDrawBehind {
                    drawRoundRect(
                        color = strokeColor,
                        topLeft = Offset(w * 0.64f, -10.dp.toPx()),
                        size = Size(64.dp.toPx(), 46.dp.toPx()),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = stroke,
                    )
                    drawRoundRect(
                        color = strokeColor,
                        topLeft = Offset(w * 0.78f, h * 0.36f),
                        size = Size(44.dp.toPx(), 54.dp.toPx()),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = stroke,
                    )
                }
            },
    )
}

@Composable
private fun BoxScope.StorageCardArtwork() {
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val color = Color(0xFF3A4154)
                val w = size.width
                val barW = 72.dp.toPx()
                val barH = 11.dp.toPx()
                val corner = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                val pivot = Offset(w * 0.82f, size.height * 0.35f)
                onDrawBehind {
                    rotate(degrees = -14f, pivot = pivot) {
                        for (i in 0..3) {
                            drawRoundRect(
                                color = color.copy(alpha = 1f - i * 0.14f),
                                topLeft = Offset(w * 0.62f, 12.dp.toPx() + i * 17.dp.toPx()),
                                size = Size(barW, barH),
                                cornerRadius = corner,
                            )
                        }
                    }
                }
            },
    )
}
