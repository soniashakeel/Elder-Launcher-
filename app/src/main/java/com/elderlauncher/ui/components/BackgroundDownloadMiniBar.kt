package com.elderlauncher.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.elderlauncher.core.runtime.BackgroundDownloadState
import com.elderlauncher.core.runtime.BackgroundDownloadStatus
import com.elderlauncher.ui.theme.AmberGold
import com.elderlauncher.ui.theme.NeonEmerald
import com.elderlauncher.ui.theme.StoneLight
import java.util.Locale

/**
 * Compact non-blocking bottom pill showing active, paused, ready, or failed
 * Minecraft Java downloads across every launcher screen.
 */
@Composable
fun BackgroundDownloadMiniBar(
    downloadState: BackgroundDownloadState,
    onOpenConsole: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onPlayReady: () -> Unit,
    onRetry: () -> Unit,
    onCancelOrDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = downloadState.isBannerVisible &&
        downloadState.status != BackgroundDownloadStatus.IDLE &&
        downloadState.status != BackgroundDownloadStatus.CANCELLED

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier
    ) {
        val animatedProgress by animateFloatAsState(
            targetValue = downloadState.displayFraction,
            label = "mini_bar_progress"
        )
        val pct = (animatedProgress * 100f).toInt().coerceIn(0, 100)
        val accentColor = when (downloadState.status) {
            BackgroundDownloadStatus.READY -> NeonEmerald
            BackgroundDownloadStatus.FAILED -> Color(0xFFFF7D7D)
            BackgroundDownloadStatus.PAUSED -> AmberGold
            else -> NeonEmerald
        }

        Surface(
            color = Color(0xF2081F16),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.85f)),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenConsole)
                .testTag("background_download_mini_bar")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when (downloadState.status) {
                            BackgroundDownloadStatus.READY -> Icons.Filled.CheckCircle
                            BackgroundDownloadStatus.FAILED -> Icons.Filled.ErrorOutline
                            BackgroundDownloadStatus.PAUSED -> Icons.Filled.Pause
                            else -> Icons.Filled.CloudDownload
                        },
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val title = when (downloadState.status) {
                            BackgroundDownloadStatus.READY -> "Ready: ${downloadState.versionLabel}"
                            BackgroundDownloadStatus.PAUSED -> "Paused: ${downloadState.versionLabel} ($pct%)"
                            BackgroundDownloadStatus.FAILED -> "Download failed: ${downloadState.versionLabel}"
                            else -> "${downloadState.progress.phase.title.removeSuffix("…")} • ${downloadState.versionLabel}"
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = StoneLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val detail = when (downloadState.status) {
                            BackgroundDownloadStatus.READY -> "Java ${downloadState.javaMajorVersion} • Tap Play to launch"
                            BackgroundDownloadStatus.FAILED -> downloadState.errorMessage ?: "Tap Retry or Console"
                            BackgroundDownloadStatus.PAUSED -> "Java ${downloadState.javaMajorVersion} • Saved files kept"
                            else -> buildString {
                                append("Java ${downloadState.javaMajorVersion} • $pct%")
                                if (downloadState.progress.speedBytesPerSec > 0L) {
                                    append(" • ")
                                    append(formatMiniSpeed(downloadState.progress.speedBytesPerSec))
                                }
                                if (downloadState.progress.etaSeconds > 0L) {
                                    append(" • ETA ${downloadState.progress.etaSeconds}s")
                                }
                            }
                        }
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Primary contextual button (Pause / Resume / Play / Retry)
                    when (downloadState.status) {
                        BackgroundDownloadStatus.RUNNING -> IconButton(
                            onClick = onPause,
                            modifier = Modifier.size(48.dp).testTag("mini_bar_pause_button")
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = "Pause download", tint = AmberGold)
                        }
                        BackgroundDownloadStatus.PAUSED -> IconButton(
                            onClick = onResume,
                            modifier = Modifier.size(48.dp).testTag("mini_bar_resume_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Resume download", tint = NeonEmerald)
                        }
                        BackgroundDownloadStatus.READY -> Surface(
                            color = NeonEmerald,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onPlayReady)
                                .testTag("mini_bar_play_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Launch game", tint = Color(0xFF041D12), modifier = Modifier.size(18.dp))
                                Text("PLAY", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = Color(0xFF041D12))
                            }
                        }
                        BackgroundDownloadStatus.FAILED -> IconButton(
                            onClick = onRetry,
                            modifier = Modifier.size(48.dp).testTag("mini_bar_retry_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Retry download", tint = AmberGold)
                        }
                        else -> Unit
                    }

                    if (!downloadState.isReady) {
                        IconButton(
                            onClick = onOpenConsole,
                            modifier = Modifier.size(48.dp).testTag("mini_bar_console_button")
                        ) {
                            Icon(Icons.Filled.Terminal, contentDescription = "Open download console", tint = StoneLight, modifier = Modifier.size(19.dp))
                        }
                    }

                    IconButton(
                        onClick = onCancelOrDismiss,
                        modifier = Modifier.size(48.dp).testTag("mini_bar_dismiss_button")
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = if (downloadState.isRunning) "Cancel download" else "Dismiss",
                            tint = Color(0xFFC5D5CC),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                if (downloadState.isRunning || downloadState.isPaused) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = accentColor,
                        trackColor = Color(0xFF143528)
                    )
                }
            }
        }
    }
}

/**
 * In-place morphing Play button that seamlessly transforms into a compact download
 * progress mini-bar (progress %, speed/ETA, pause/resume/cancel/console controls)
 * directly inside the Java Manager card slot when a download starts.
 */
@Composable
fun MorphingPlayDownloadBar(
    downloadState: BackgroundDownloadState,
    showMorphed: Boolean,
    onPlay: () -> Unit,
    onOpenConsole: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onPlayReady: () -> Unit,
    onRetry: () -> Unit,
    onCancelOrDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = showMorphed,
        transitionSpec = {
            (fadeIn(tween(200)) + scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f))) togetherWith
                (fadeOut(tween(150)) + scaleOut(targetScale = 0.96f, animationSpec = tween(150))) using
                SizeTransform(clip = false) { _, _ -> spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow) }
        },
        label = "play_to_download_morph",
        modifier = modifier.fillMaxWidth()
    ) { isDownloading ->
        if (!isDownloading) {
            EmeraldPlayButton(
                text = "PLAY",
                leadingIcon = Icons.Filled.PlayArrow,
                onClick = onPlay,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("java_play_button"),
                height = 50.dp
            )
        } else {
            val animatedProgress by animateFloatAsState(
                targetValue = downloadState.displayFraction,
                animationSpec = tween(durationMillis = 240),
                label = "play_morph_progress"
            )
            val pct = (animatedProgress * 100f).toInt().coerceIn(0, 100)
            val accentColor = when (downloadState.status) {
                BackgroundDownloadStatus.READY -> NeonEmerald
                BackgroundDownloadStatus.FAILED -> Color(0xFFFF7D7D)
                BackgroundDownloadStatus.PAUSED -> AmberGold
                else -> NeonEmerald
            }
            val fillTint = when (downloadState.status) {
                BackgroundDownloadStatus.READY -> NeonEmerald.copy(alpha = 0.24f)
                BackgroundDownloadStatus.FAILED -> Color(0xFFFF7D7D).copy(alpha = 0.16f)
                BackgroundDownloadStatus.PAUSED -> AmberGold.copy(alpha = 0.16f)
                else -> NeonEmerald.copy(alpha = 0.20f)
            }

            Surface(
                color = Color(0xFF061A12),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.8.dp, accentColor.copy(alpha = 0.9f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        onClick = if (downloadState.isReady) onPlayReady else onOpenConsole
                    )
                    .testTag("java_play_morphed_bar")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .heightIn(min = 50.dp)
                    ) {
                        // Smooth in-place progress fill sweep inside the morphed Play button
                        if (downloadState.isRunning || downloadState.isPaused || downloadState.isReady) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fraction = animatedProgress.coerceIn(0f, 1f))
                                    .background(fillTint)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when (downloadState.status) {
                                    BackgroundDownloadStatus.READY -> Icons.Filled.CheckCircle
                                    BackgroundDownloadStatus.FAILED -> Icons.Filled.ErrorOutline
                                    BackgroundDownloadStatus.PAUSED -> Icons.Filled.Pause
                                    else -> Icons.Filled.CloudDownload
                                },
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                val title = when (downloadState.status) {
                                    BackgroundDownloadStatus.READY -> "READY • PLAY ${downloadState.versionLabel}"
                                    BackgroundDownloadStatus.PAUSED -> "PAUSED • $pct%"
                                    BackgroundDownloadStatus.FAILED -> "DOWNLOAD FAILED"
                                    else -> "${downloadState.progress.phase.title.removeSuffix("…").uppercase(Locale.ROOT)} • $pct%"
                                }
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = StoneLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val detail = when (downloadState.status) {
                                    BackgroundDownloadStatus.READY -> "Java ${downloadState.javaMajorVersion} • Tap to launch"
                                    BackgroundDownloadStatus.FAILED -> downloadState.errorMessage ?: "Tap Retry or Console"
                                    BackgroundDownloadStatus.PAUSED -> "Java ${downloadState.javaMajorVersion} • Files saved"
                                    else -> buildString {
                                        append("Java ${downloadState.javaMajorVersion}")
                                        if (downloadState.progress.speedBytesPerSec > 0L) {
                                            append(" • ")
                                            append(formatMiniSpeed(downloadState.progress.speedBytesPerSec))
                                        }
                                        if (downloadState.progress.etaSeconds > 0L) {
                                            append(" • ETA ${downloadState.progress.etaSeconds}s")
                                        }
                                    }
                                }
                                Text(
                                    text = detail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor.copy(alpha = 0.94f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            when (downloadState.status) {
                                BackgroundDownloadStatus.RUNNING -> IconButton(
                                    onClick = onPause,
                                    modifier = Modifier.size(48.dp).testTag("mini_bar_pause_button")
                                ) {
                                    Icon(Icons.Filled.Pause, contentDescription = "Pause download", tint = AmberGold)
                                }
                                BackgroundDownloadStatus.PAUSED -> IconButton(
                                    onClick = onResume,
                                    modifier = Modifier.size(48.dp).testTag("mini_bar_resume_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Resume download", tint = NeonEmerald)
                                }
                                BackgroundDownloadStatus.READY -> IconButton(
                                    onClick = onPlayReady,
                                    modifier = Modifier.size(48.dp).testTag("mini_bar_play_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Launch game", tint = NeonEmerald)
                                }
                                BackgroundDownloadStatus.FAILED -> IconButton(
                                    onClick = onRetry,
                                    modifier = Modifier.size(48.dp).testTag("mini_bar_retry_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Retry download", tint = AmberGold)
                                }
                                else -> Unit
                            }

                            if (!downloadState.isReady) {
                                IconButton(
                                    onClick = onOpenConsole,
                                    modifier = Modifier.size(48.dp).testTag("mini_bar_console_button")
                                ) {
                                    Icon(
                                        Icons.Filled.Terminal,
                                        contentDescription = "Open download console",
                                        tint = StoneLight,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = onCancelOrDismiss,
                                modifier = Modifier.size(48.dp).testTag("mini_bar_dismiss_button")
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = if (downloadState.isRunning || downloadState.isPaused) "Cancel download" else "Dismiss",
                                    tint = Color(0xFFC5D5CC),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (downloadState.isRunning || downloadState.isPaused) {
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp),
                            color = accentColor,
                            trackColor = Color(0xFF143528)
                        )
                    }
                }
            }
        }
    }
}

private fun formatMiniSpeed(bytesPerSec: Long): String {
    return if (bytesPerSec >= 1024L * 1024L) {
        String.format(Locale.ROOT, "%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
    } else {
        String.format(Locale.ROOT, "%d KB/s", (bytesPerSec / 1024L).coerceAtLeast(1L))
    }
}
