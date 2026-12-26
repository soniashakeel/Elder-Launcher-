package com.elderlauncher.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elderlauncher.R
import com.elderlauncher.core.runtime.SetupComponentItem
import com.elderlauncher.core.runtime.SetupTaskStatus
import com.elderlauncher.ui.components.EmeraldPlayButton
import com.elderlauncher.ui.components.GoldBlockTitle
import com.elderlauncher.ui.components.SectionHeader
import com.elderlauncher.ui.components.StatusPill
import com.elderlauncher.ui.components.StoneBorderStrip
import com.elderlauncher.ui.components.StoneEmeraldPanel
import com.elderlauncher.ui.theme.AmberGold
import com.elderlauncher.ui.theme.ForestBgDeep
import com.elderlauncher.ui.theme.ForestSurface
import com.elderlauncher.ui.theme.NeonEmerald
import com.elderlauncher.ui.theme.OnEmerald
import com.elderlauncher.ui.theme.StoneLight

@Composable
fun FirstTimeSetupScreen(
    items: List<SetupComponentItem>,
    progress: Float,
    statusLabel: String,
    isRunning: Boolean,
    isRepairMode: Boolean,
    hasErrors: Boolean,
    allDone: Boolean,
    onStartSetup: () -> Unit,
    onContinue: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 280),
        label = "setup_progress"
    )
    val safeInsets = WindowInsets.statusBars
        .union(WindowInsets.navigationBars)
        .union(WindowInsets.displayCutout)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ForestBgDeep)
            .windowInsetsPadding(safeInsets),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            StoneEmeraldPanel(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("first_time_setup_screen"),
                showCornerGems = true,
                showVineAccents = true,
                useWaterfallBackground = true,
                backdropScrimAlpha = 0.76f,
                contentPadding = 0.dp
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ForestSurface.copy(alpha = 0.92f))
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onBack != null && !isRunning) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("setup_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = StoneLight
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    Image(
                        painter = painterResource(id = R.drawable.ic_elder_logo_beta),
                        contentDescription = "Elder Launcher Logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        GoldBlockTitle(
                            text = if (isRepairMode || hasErrors) "SETUP & REPAIR" else "FIRST-TIME SETUP",
                            fontSize = 18.sp
                        )
                        Text(
                            text = if (hasErrors) "Retry failed setup tasks" else "Verify & repair launcher files",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusPill(
                        text = when {
                            isRunning -> "RUNNING"
                            allDone -> "DONE"
                            hasErrors -> "RETRY"
                            else -> "READY"
                        },
                        containerColor = when {
                            hasErrors -> MaterialTheme.colorScheme.error
                            allDone -> NeonEmerald
                            else -> AmberGold
                        },
                        contentColor = if (hasErrors) Color.White else OnEmerald
                    )
                }
                StoneBorderStrip()

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "setup_intro") {
                        Surface(
                            color = Color(0xDF081E16),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, NeonEmerald.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SectionHeader(title = "WHY THIS SETUP MATTERS")
                                Text(
                                    text = "This one-time setup extracts Elder Launcher's bundled skins, capes, GPL-3.0 Cubiq attribution, Minecraft directory layout, and runtime workspace so future launches are fast and reliable.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StoneLight
                                )
                                LinearProgressIndicator(
                                    progress = { animatedProgress },
                                    color = if (hasErrors) MaterialTheme.colorScheme.error else NeonEmerald,
                                    trackColor = ForestSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .testTag("setup_progress_bar")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hasErrors) MaterialTheme.colorScheme.error else NeonEmerald,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${(animatedProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = AmberGold
                                    )
                                }
                            }
                        }
                    }

                    item(key = "checklist_header") {
                        val readyCount = items.count { it.status == SetupTaskStatus.DONE }
                        SectionHeader(
                            title = "COMPONENTS TO PREPARE",
                            badge = "$readyCount / ${items.size}"
                        )
                    }

                    items(items = items, key = { it.id }) { item ->
                        SetupChecklistCard(item = item)
                    }
                }

                StoneBorderStrip()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ForestSurface.copy(alpha = 0.94f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val buttonLabel = when {
                        isRunning -> "SETTING UP…"
                        allDone -> if (isRepairMode) "DONE • RETURN" else "ENTER LAUNCHER"
                        hasErrors -> "RETRY SETUP"
                        else -> "SETUP NOW"
                    }
                    EmeraldPlayButton(
                        text = buttonLabel,
                        leadingIcon = when {
                            allDone -> Icons.Filled.PlayArrow
                            else -> Icons.Filled.Build
                        },
                        enabled = !isRunning,
                        onClick = {
                            if (allDone) onContinue() else onStartSetup()
                        },
                        height = 52.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_now_button")
                    )
                    Text(
                        text = "You can re-run setup or repair anytime inside Java Advanced Settings.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupChecklistCard(item: SetupComponentItem) {
    val borderColor = when (item.status) {
        SetupTaskStatus.DONE -> NeonEmerald.copy(alpha = 0.8f)
        SetupTaskStatus.EXTRACTING -> AmberGold
        SetupTaskStatus.ERROR -> MaterialTheme.colorScheme.error
        SetupTaskStatus.PENDING -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        color = Color(0xD8081E16),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.2.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("setup_item_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(ForestBgDeep, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                when (item.status) {
                    SetupTaskStatus.PENDING -> Icon(
                        Icons.Filled.HourglassTop,
                        contentDescription = "Pending",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    SetupTaskStatus.EXTRACTING -> CircularProgressIndicator(
                        color = AmberGold,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    SetupTaskStatus.DONE -> Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = "Ready",
                        tint = NeonEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                    SetupTaskStatus.ERROR -> Icon(
                        Icons.Filled.ErrorOutline,
                        contentDescription = "Error",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = StoneLight,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusPill(
                        text = item.status.label,
                        containerColor = when (item.status) {
                            SetupTaskStatus.DONE -> NeonEmerald
                            SetupTaskStatus.EXTRACTING -> AmberGold
                            SetupTaskStatus.ERROR -> MaterialTheme.colorScheme.error
                            SetupTaskStatus.PENDING -> ForestSurface
                        },
                        contentColor = when (item.status) {
                            SetupTaskStatus.DONE, SetupTaskStatus.EXTRACTING -> OnEmerald
                            SetupTaskStatus.ERROR -> Color.White
                            SetupTaskStatus.PENDING -> StoneLight
                        }
                    )
                }
                Text(
                    text = item.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.targetPath,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
                    color = NeonEmerald.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!item.statusNote.isNullOrBlank()) {
                    Text(
                        text = item.statusNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.status == SetupTaskStatus.ERROR) MaterialTheme.colorScheme.error else AmberGold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
