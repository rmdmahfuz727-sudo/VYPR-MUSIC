package com.music.bitchord.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Upgrade
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.halilibo.richtext.markdown.Markdown
import com.halilibo.richtext.ui.RichTextStyle
import com.halilibo.richtext.ui.material3.RichText
import com.music.bitchord.BuildConfig
import com.music.bitchord.R
import com.music.bitchord.data.AppUpdateChecker
import com.music.bitchord.data.settings.AppSettings
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** UIAlertController's own metrics: fixed narrow width, 14pt corner, 44pt rows. */
internal val ALERT_WIDTH = 270.dp
internal val ALERT_CORNER = 14.dp
internal val ACTION_HEIGHT = 44.dp

/**
 * The dim behind the alert. Flat on purpose — the glass is the card, and
 * blurring the wallpaper *behind* it too leaves nothing for the card to be
 * frosted against, which is what made this read as a grey box before.
 */
internal val SCRIM_COLOR = Color.Black.copy(alpha = 0.28f)

private val DOWNLOAD_ROW_HEIGHT = 4.dp

/** How much of the card's height the release notes are allowed to fill before scrolling. */
private val NOTES_MAX_HEIGHT = 220.dp

/**
 * Once-per-launch nudge that a newer build is on GitHub Releases — the top
 * bar's [Icons.Rounded.Upgrade][androidx.compose.material.icons.rounded.Upgrade]
 * icon is the quiet, always-there version of this; this is the one-time,
 * hard-to-miss version shown the moment the check comes back.
 *
 * Shaped like an iOS system alert, which is the same lineage as the rest of the
 * app's Apple Music styling: frosted card, hairline rules, full-width actions
 * stacked under the message rather than a Material button pair in the corner.
 *
 * The update round trip happens here rather than in a browser: Download pulls
 * the release's APK into the app cache (progress fills the hairline under the
 * message), then Install hands it to the system installer. Where the release
 * carries no APK at all, the actions fall back to opening the releases page.
 *
 * Sits over the whole app as an overlay rather than an Android [Dialog][androidx.compose.ui.window.Dialog]
 * so its glass can sample the same [HazeState] the rest of the app's frosted
 * surfaces use, the way [FrostedTopBar] and [MiniPlayer] already do.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun UpdateAvailableDialog(
    version: String,
    notes: String?,
    hazeState: HazeState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenReleasePage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val state by AppUpdateChecker.download.collectAsStateWithLifecycle()
    val shape = RoundedCornerShape(ALERT_CORNER)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SCRIM_COLOR)
            // Tapping the scrim reads the same as Remind Me Later — nothing
            // about this update is mandatory, so backing out of it should be as
            // easy as getting into it. Mid-download it only closes the sheet;
            // the download keeps going and the top-bar icon reopens this.
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(ALERT_WIDTH)
                .clip(shape)
                .then(
                    if (reduceDynamicBlur) {
                        Modifier.background(MaterialTheme.colorScheme.surface)
                    } else {
                        Modifier.optimizedHazeEffect(
                            state = hazeState,
                            style = HazeMaterials.regular(MaterialTheme.colorScheme.surface),
                        )
                    },
                )
                // Swallows the tap before it reaches the scrim behind, so
                // touching the card itself never dismisses it.
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 19.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.software_update),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.W600,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = when (state) {
                        is AppUpdateChecker.DownloadState.Downloading ->
                            stringResource(R.string.update_downloading_body, version)
                        is AppUpdateChecker.DownloadState.Ready ->
                            stringResource(R.string.update_ready_body, version)
                        is AppUpdateChecker.DownloadState.Failed ->
                            stringResource(R.string.update_failed_body, version)
                        else ->
                            stringResource(R.string.update_available_body, version)
                    },
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                // The download's progress, drawn as a thin fill across a
                // hairline track — same weight as [AlertRule], so it reads as
                // part of the card rather than a widget bolted onto it.
                val downloading = state as? AppUpdateChecker.DownloadState.Downloading
                if (downloading != null || state is AppUpdateChecker.DownloadState.Failed) {
                    Box(
                        Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth()
                            .height(DOWNLOAD_ROW_HEIGHT)
                            .clip(RoundedCornerShape(DOWNLOAD_ROW_HEIGHT / 2))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
                    ) {
                        if (downloading != null && downloading.fraction > 0f) {
                            Box(
                                Modifier
                                    .fillMaxWidth(downloading.fraction)
                                    .height(DOWNLOAD_ROW_HEIGHT)
                                    .clip(RoundedCornerShape(DOWNLOAD_ROW_HEIGHT / 2))
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                    }
                }
                if (state is AppUpdateChecker.DownloadState.Failed) {
                    Text(
                        text = (state as AppUpdateChecker.DownloadState.Failed).message,
                        modifier = Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }

                // The release's own notes, rendered as Markdown rather than
                // dumped as raw text — GitHub release bodies lean on headings,
                // bullet lists and bold for the changelog, and those are the
                // whole point of reading this before installing.
                if (!notes.isNullOrBlank()) {
                    AlertRule(modifier = Modifier.padding(top = 12.dp))
                    Text(
                        text = stringResource(R.string.whats_new),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.W600,
                        ),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        textAlign = TextAlign.Start,
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .heightIn(max = NOTES_MAX_HEIGHT)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        // RichText's Material3 Text leans on LocalContentColor,
                        // which nothing here provides — this card is a plain
                        // Column.background(...), not a Surface, so without
                        // this the notes render at LocalContentColor's black
                        // default regardless of theme.
                        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                            RichText(style = RichTextStyle.Default) {
                                Markdown(notes)
                            }
                        }
                    }
                }
            }

            AlertRule()
            when (state) {
                is AppUpdateChecker.DownloadState.Downloading -> {
                    AlertAction(label = stringResource(R.string.cancel), emphasised = false, onClick = onCancelDownload)
                }
                is AppUpdateChecker.DownloadState.Ready -> {
                    AlertAction(label = stringResource(R.string.install_now), emphasised = true, onClick = onInstall)
                    AlertRule()
                    AlertAction(label = stringResource(R.string.later), emphasised = false, onClick = onDismiss)
                }
                is AppUpdateChecker.DownloadState.Failed -> {
                    AlertAction(label = stringResource(R.string.try_again), emphasised = true, onClick = onDownload)
                    AlertRule()
                    AlertAction(label = stringResource(R.string.open_releases_page), emphasised = false, onClick = onOpenReleasePage)
                }
                else -> {
                    AlertAction(label = stringResource(R.string.download_now), emphasised = true, onClick = onDownload)
                    AlertRule()
                    AlertAction(label = stringResource(R.string.remind_me_later), emphasised = false, onClick = onDismiss)
                }
            }
        }
    }
}

/**
 * Full-bleed action row. Tinted rather than filled, so the two read as equals
 * in weight and only the font differentiates the default action — the alert's
 * whole point is that neither choice is a trap.
 *
 * [destructive] is the one exception to that: an action that deletes something
 * is red in this lineage, because the point there *is* to break the symmetry.
 * It stays a plain row rather than a filled button, so it reads as a warning
 * and not as the thing to press.
 */
@Composable
internal fun AlertAction(
    label: String,
    emphasised: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ACTION_HEIGHT)
            // iOS washes the whole row instead of drawing a ripple inside it.
            .background(
                if (pressed) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f) else Color.Transparent,
            )
            .clickable(
                enabled = enabled,
                indication = null,
                interactionSource = interactionSource,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 17.sp,
                fontWeight = if (emphasised) FontWeight.W600 else FontWeight.W400,
            ),
            color = (if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                .copy(alpha = if (enabled) 1f else 0.4f),
        )
    }
}

/**
 * Polished modal bottom sheet replacing the tiny legacy update alert, modeled after
 * the reference Check-for-Updates interaction over the dimmed About screen.
 * Handles Checking, AlreadyLatest, UpdateAvailable (with download + verified SHA-256 +
 * Android package installer flow), and Failed with Retry.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateCheckBottomSheet(
    checkState: AppUpdateChecker.CheckState,
    downloadState: AppUpdateChecker.DownloadState,
    onDismiss: () -> Unit,
    onRetryCheck: () -> Unit,
    onDownload: (AppUpdateChecker.UpdateInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenReleasePage: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var showBuildDetails by remember { mutableStateOf(false) }

    val smoothDismiss: () -> Unit = {
        scope.launch {
            runCatching { sheetState.hide() }
            onDismiss()
        }
    }

    val effectiveReleaseUrl = when (checkState) {
        is AppUpdateChecker.CheckState.AlreadyLatest ->
            checkState.releaseUrl ?: AppUpdateChecker.RELEASES_PAGE_URL
        is AppUpdateChecker.CheckState.UpdateAvailable -> checkState.info.releaseUrl
        is AppUpdateChecker.CheckState.Failed -> checkState.fallbackReleaseUrl
        else -> AppUpdateChecker.RELEASES_PAGE_URL
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Color(0xFF141417),
        contentColor = Color.White,
        scrimColor = Color.Black.copy(alpha = 0.66f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 18.dp),
        ) {
            // Top Status Row: Animated Status Badge + Headline/Version + Info Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(
                    targetState = when (checkState) {
                        is AppUpdateChecker.CheckState.Checking, AppUpdateChecker.CheckState.Idle -> 0
                        is AppUpdateChecker.CheckState.AlreadyLatest -> 1
                        is AppUpdateChecker.CheckState.UpdateAvailable -> 2
                        is AppUpdateChecker.CheckState.Failed -> 3
                    },
                    transitionSpec = {
                        (scaleIn(initialScale = 0.8f, animationSpec = tween(220)) +
                            fadeIn(tween(220))) togetherWith
                            (scaleOut(targetScale = 0.8f, animationSpec = tween(160)) + fadeOut(tween(160)))
                    },
                    label = "updateStatusBadge",
                ) { bucket ->
                    val (bgTint, iconTint) = when (bucket) {
                        1 -> Color(0xFF1E3317) to Color(0xFF8BE23E)
                        2 -> Color(0xFF331B0E) to Color(0xFFFF6B2C)
                        3 -> Color(0xFF36191A) to Color(0xFFFF6B6B)
                        else -> Color(0xFF232429) to Color.White
                    }
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(bgTint)
                            .border(0.6.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (bucket) {
                            0 -> CircularProgressIndicator(
                                color = iconTint,
                                strokeWidth = 2.4.dp,
                                modifier = Modifier.size(22.dp),
                            )
                            1 -> Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(25.dp),
                            )
                            2 -> Icon(
                                imageVector = Icons.Rounded.Upgrade,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(26.dp),
                            )
                            else -> Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(25.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    val statusLabel = when (checkState) {
                        is AppUpdateChecker.CheckState.Checking, AppUpdateChecker.CheckState.Idle ->
                            stringResource(R.string.update_checking_title)
                        is AppUpdateChecker.CheckState.AlreadyLatest ->
                            stringResource(R.string.update_already_latest)
                        is AppUpdateChecker.CheckState.UpdateAvailable -> when (downloadState) {
                            is AppUpdateChecker.DownloadState.Downloading ->
                                stringResource(R.string.update_downloading_body, checkState.info.version)
                            is AppUpdateChecker.DownloadState.Ready ->
                                stringResource(R.string.update_ready_body, checkState.info.version)
                            else -> stringResource(R.string.update_available, checkState.info.version)
                        }
                        is AppUpdateChecker.CheckState.Failed ->
                            stringResource(R.string.update_failed_title)
                    }
                    val versionHeadline = when (checkState) {
                        is AppUpdateChecker.CheckState.AlreadyLatest -> "v${checkState.latestVersion}"
                        is AppUpdateChecker.CheckState.UpdateAvailable -> "v${checkState.info.version}"
                        is AppUpdateChecker.CheckState.Checking -> "v${checkState.currentVersion}"
                        is AppUpdateChecker.CheckState.Failed -> "v${checkState.currentVersion}"
                        AppUpdateChecker.CheckState.Idle -> "v${BuildConfig.VERSION_NAME}"
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = versionHeadline,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 23.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp,
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { showBuildDetails = !showBuildDetails },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            if (showBuildDetails) {
                Text(
                    text = "Installed: v${BuildConfig.VERSION_NAME} · ${BuildConfig.UPDATE_APK_PREFIX.trimEnd('-')} Releases",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.52f),
                    modifier = Modifier.padding(top = 10.dp),
                )
            }

            // Progress bar during APK download
            val downloading = downloadState as? AppUpdateChecker.DownloadState.Downloading
            if (downloading != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(downloading.fraction.coerceIn(0.02f, 1f))
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF6B2C)),
                        )
                    }
                    Text(
                        text = "${(downloading.fraction * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            if (downloadState is AppUpdateChecker.DownloadState.Failed) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF331818))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = downloadState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFF8888),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Main Body: Checking spinner / Scrollable Release Notes / Error explanation
            AnimatedContent(
                targetState = checkState,
                transitionSpec = {
                    fadeIn(tween(240, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(180))
                },
                label = "updateBodyTransition",
            ) { state ->
                when (state) {
                    is AppUpdateChecker.CheckState.Checking, AppUpdateChecker.CheckState.Idle -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .padding(16.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.update_checking_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                        }
                    }
                    is AppUpdateChecker.CheckState.AlreadyLatest -> {
                        val releaseNotes = state.notes
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.update_what_changed, state.latestVersion),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                ),
                                color = Color.White.copy(alpha = 0.56f),
                            )
                            Spacer(Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                if (!releaseNotes.isNullOrBlank()) {
                                    CompositionLocalProvider(LocalContentColor provides Color.White.copy(alpha = 0.90f)) {
                                        RichText(style = RichTextStyle.Default) {
                                            Markdown(releaseNotes)
                                        }
                                    }
                                } else {
                                    Text(
                                        text = stringResource(R.string.update_already_latest_notes),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.75f),
                                    )
                                }
                            }
                        }
                    }
                    is AppUpdateChecker.CheckState.UpdateAvailable -> {
                        val releaseNotes = state.info.notes
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.update_what_changed, state.info.version),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                ),
                                color = Color.White.copy(alpha = 0.56f),
                            )
                            Spacer(Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                if (!releaseNotes.isNullOrBlank()) {
                                    CompositionLocalProvider(LocalContentColor provides Color.White.copy(alpha = 0.92f)) {
                                        RichText(style = RichTextStyle.Default) {
                                            Markdown(releaseNotes)
                                        }
                                    }
                                } else {
                                    Text(
                                        text = stringResource(R.string.update_available_body, state.info.version),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.80f),
                                    )
                                }
                            }
                        }
                    }
                    is AppUpdateChecker.CheckState.Failed -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF28181A))
                                .border(0.6.dp, Color(0xFFFF6B6B).copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                                .padding(16.dp),
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.86f),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Primary Pill Button
            val primaryLabel: String?
            val primaryEnabled: Boolean
            val onPrimaryClick: () -> Unit
            when (checkState) {
                is AppUpdateChecker.CheckState.UpdateAvailable -> {
                    primaryEnabled = true
                    when (downloadState) {
                        is AppUpdateChecker.DownloadState.Downloading -> {
                            primaryLabel = stringResource(R.string.cancel)
                            onPrimaryClick = onCancelDownload
                        }
                        is AppUpdateChecker.DownloadState.Ready -> {
                            primaryLabel = stringResource(R.string.install_now)
                            onPrimaryClick = onInstall
                        }
                        is AppUpdateChecker.DownloadState.Failed -> {
                            primaryLabel = stringResource(R.string.try_again)
                            onPrimaryClick = { onDownload(checkState.info) }
                        }
                        else -> {
                            primaryLabel = if (checkState.info.apkUrl != null) {
                                stringResource(R.string.download_now)
                            } else {
                                stringResource(R.string.open_releases_page)
                            }
                            onPrimaryClick = {
                                if (checkState.info.apkUrl != null) {
                                    onDownload(checkState.info)
                                } else {
                                    onOpenReleasePage(checkState.info.releaseUrl)
                                }
                            }
                        }
                    }
                }
                is AppUpdateChecker.CheckState.AlreadyLatest -> {
                    primaryEnabled = true
                    primaryLabel = stringResource(R.string.update_check_again)
                    onPrimaryClick = onRetryCheck
                }
                is AppUpdateChecker.CheckState.Failed -> {
                    primaryEnabled = true
                    primaryLabel = stringResource(R.string.retry)
                    onPrimaryClick = onRetryCheck
                }
                else -> {
                    primaryEnabled = false
                    primaryLabel = stringResource(R.string.update_checking_title)
                    onPrimaryClick = {}
                }
            }

            if (primaryLabel != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (primaryEnabled) Color.White else Color.White.copy(alpha = 0.25f),
                        )
                        .clickable(enabled = primaryEnabled, onClick = onPrimaryClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (primaryEnabled) Color.Black else Color.Black.copy(alpha = 0.55f),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Secondary Row matching reference video: "Open in web" | "No thanks"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenReleasePage(effectiveReleaseUrl) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.update_open_in_web),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = Color.White.copy(alpha = 0.90f),
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = smoothDismiss)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.update_no_thanks),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = Color.White.copy(alpha = 0.72f),
                    )
                }
            }
        }
    }
}

/** Hairline separator — [HorizontalDivider][androidx.compose.material3.HorizontalDivider]'s 1dp reads as a bar at this scale. */
@Composable
internal fun AlertRule(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
    )
}
