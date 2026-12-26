package com.elderlauncher.ui.screens.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elderlauncher.core.runtime.CubiqLaunchConfig
import com.elderlauncher.core.runtime.DownloadPhase
import com.elderlauncher.core.runtime.DownloadProgress
import com.elderlauncher.core.runtime.LaunchLogSanitizer
import com.elderlauncher.ui.components.CrimsonResetButton
import com.elderlauncher.ui.components.EmeraldPlayButton
import com.elderlauncher.ui.components.StatusPill
import com.elderlauncher.ui.components.StoneBorderStrip
import com.elderlauncher.ui.components.StoneEmeraldPanel
import com.elderlauncher.ui.theme.AmberGold
import com.elderlauncher.ui.theme.ForestBgDeep
import com.elderlauncher.ui.theme.NeonEmerald
import com.elderlauncher.ui.theme.StoneLight

@Composable
fun DownloadProgressOverlayCard(
    version: String,
    profileName: String,
    javaMajorVersion: Int,
    progress: DownloadProgress,
    onRetry: () -> Unit,
    onOpenManualImport: () -> Unit,
    onToggleLogs: () -> Unit,
    onClose: () -> Unit
) {
    val isFailed = progress.phase == DownloadPhase.FAILED
    val isRuntimeNote = isFailed && progress.statusTitle?.contains("Runtime Needed") == true
    val animatedFraction by animateFloatAsState(
        targetValue = progress.fraction.coerceIn(0f, 1f),
        label = "download_progress"
    )
    val pct = (animatedFraction * 100f).toInt().coerceIn(0, 100)

    StoneEmeraldPanel(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .testTag("download_progress_overlay"),
        showCornerGems = true,
        showVineAccents = true,
        contentPadding = 16.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = when {
                    isRuntimeNote -> Icons.Filled.Terminal
                    isFailed -> Icons.Filled.ErrorOutline
                    progress.phase == DownloadPhase.LAUNCHING -> Icons.Filled.PlayArrow
                    else -> Icons.Filled.CloudDownload
                },
                contentDescription = null,
                tint = when {
                    isRuntimeNote -> AmberGold
                    isFailed -> Color(0xFFFF8A8A)
                    else -> NeonEmerald
                },
                modifier = Modifier.size(38.dp)
            )

            Text(
                text = progress.statusTitle ?: progress.phase.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = when {
                    isRuntimeNote -> AmberGold
                    isFailed -> Color(0xFFFF9E9E)
                    else -> StoneLight
                },
                textAlign = TextAlign.Center
            )
            Text(
                text = "$profileName • Minecraft $version • Java $javaMajorVersion",
                style = MaterialTheme.typography.labelSmall,
                color = NeonEmerald,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!isFailed) {
                val isIndeterminate = progress.phase == DownloadPhase.CHECKING ||
                    progress.phase == DownloadPhase.MANIFEST ||
                    progress.phase == DownloadPhase.VERSION_JSON ||
                    progress.phase == DownloadPhase.LAUNCHING ||
                    (progress.totalBytes <= 0L && progress.filesTotal <= 0 && progress.phase == DownloadPhase.JRE)

                if (isIndeterminate) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                        color = NeonEmerald,
                        trackColor = Color(0xFF143125)
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { animatedFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                        color = NeonEmerald,
                        trackColor = Color(0xFF143125)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isIndeterminate) "Preparing…" else "$pct%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = NeonEmerald
                    )
                    val bytesLabel = when {
                        progress.totalBytes > 0L ->
                            "${LaunchLogSanitizer.formatMb(progress.bytesDownloaded)} / ${LaunchLogSanitizer.formatMb(progress.totalBytes)}"
                        progress.bytesDownloaded > 0L ->
                            LaunchLogSanitizer.formatMb(progress.bytesDownloaded)
                        progress.filesTotal > 0 ->
                            "${progress.filesDone} / ${progress.filesTotal} files"
                        else -> ""
                    }
                    if (bytesLabel.isNotEmpty()) {
                        Text(
                            text = bytesLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = StoneLight
                        )
                    }
                    val speedLabel = LaunchLogSanitizer.formatSpeed(progress.speedBytesPerSec)
                    if (speedLabel.isNotEmpty()) {
                        Text(
                            text = speedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold
                        )
                    }
                }

                val etaLabel = LaunchLogSanitizer.formatEta(progress.etaSeconds)
                if (progress.activeWorkers > 0 || etaLabel.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (progress.activeWorkers > 0) {
                            StatusPill(
                                text = if (progress.activeWorkers == 1) "1 worker" else "${progress.activeWorkers} parallel",
                                containerColor = Color(0xFF143829),
                                contentColor = NeonEmerald
                            )
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }
                        if (etaLabel.isNotEmpty()) {
                            Text(
                                text = "ETA $etaLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD5EDE0),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (progress.currentFile.isNotBlank()) {
                    val fileLine = if (progress.filesTotal > 0) {
                        "${progress.currentFile} (${progress.filesDone}/${progress.filesTotal})"
                    } else {
                        progress.currentFile
                    }
                    Text(
                        text = fileLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Text(
                    text = progress.errorMessage ?: "Unable to finish preparing Minecraft $version.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFFB2B2),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 128.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                val showManualImportFallback = remember(progress.statusTitle, progress.errorMessage) {
                    CubiqLaunchConfig.shouldShowManualImportFallback(progress)
                }
                if (showManualImportFallback) {
                    Surface(
                        color = Color(0xFF143829),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenManualImport)
                            .testTag("download_manual_import_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.UploadFile,
                                contentDescription = "Open manual JRE import",
                                tint = NeonEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Java Advanced → Manual Import",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = NeonEmerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CrimsonResetButton(
                        text = "CLOSE",
                        onClick = onClose,
                        modifier = Modifier.weight(1f).testTag("download_close_button")
                    )
                    EmeraldPlayButton(
                        text = "RETRY",
                        leadingIcon = Icons.Filled.Refresh,
                        onClick = onRetry,
                        modifier = Modifier.weight(1f).testTag("download_retry_button"),
                        height = 48.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isFailed) {
                    Surface(
                        color = Color(0xFF143829),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onClose)
                            .testTag("download_minimize_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Minimize to background mini-bar",
                                tint = NeonEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Run in Background",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = NeonEmerald
                            )
                        }
                    }
                }
                Surface(
                    color = ForestBgDeep,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onToggleLogs)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Filled.Terminal,
                            contentDescription = "Toggle details log",
                            tint = StoneLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Console Details",
                            style = MaterialTheme.typography.labelSmall,
                            color = StoneLight
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LaunchConsoleDrawer(
    visible: Boolean,
    logs: List<String>,
    listState: LazyListState
) {
    AnimatedVisibility(visible = visible) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .background(Color(0xFF06130E))
        ) {
            StoneBorderStrip()
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(logs) { line ->
                    val safeLine = LaunchLogSanitizer.redactSensitiveLine(line)
                    Text(
                        text = safeLine,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = when {
                            safeLine.startsWith("[Error]") -> Color(0xFFFF8A8A)
                            safeLine.startsWith("[READY]") -> NeonEmerald
                            safeLine.startsWith("[Manifest]") || safeLine.startsWith("[JRE]") -> AmberGold
                            else -> Color(0xFFD6EADF)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun CompactKeyButton(label: String, onClick: () -> Unit) {
    Surface(
        color = ForestBgDeep,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = StoneLight,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
