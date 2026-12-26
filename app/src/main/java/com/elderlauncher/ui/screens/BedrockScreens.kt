package com.elderlauncher.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elderlauncher.R
import com.elderlauncher.data.LauncherRepository
import com.elderlauncher.data.model.BedrockAdvancedConfig
import com.elderlauncher.data.model.BedrockInstallation
import com.elderlauncher.data.model.LauncherCatalog
import com.elderlauncher.data.model.RenderEngine
import com.elderlauncher.data.model.UpscalingMode
import com.elderlauncher.ui.LauncherUiState
import com.elderlauncher.ui.components.CrimsonResetButton
import com.elderlauncher.ui.components.EmeraldPlayButton
import com.elderlauncher.ui.components.GoldBlockTitle
import com.elderlauncher.ui.components.InstanceBlockIcon
import com.elderlauncher.ui.components.InstanceIconPickerRow
import com.elderlauncher.ui.components.LauncherInstanceIcons
import com.elderlauncher.ui.components.OptionChipRow
import com.elderlauncher.ui.components.SectionHeader
import com.elderlauncher.ui.components.SettingToggleRow
import com.elderlauncher.ui.components.StatusPill
import com.elderlauncher.ui.components.StoneBorderStrip
import com.elderlauncher.ui.components.StoneEmeraldPanel
import com.elderlauncher.ui.theme.AmberGold
import com.elderlauncher.ui.theme.ForestBgDeep
import com.elderlauncher.ui.theme.ForestSurface
import com.elderlauncher.ui.theme.NeonEmerald
import com.elderlauncher.ui.theme.OnEmerald
import com.elderlauncher.ui.theme.StoneLight
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Exact Panel 5 ("BEDROCK MANAGER") from the user's UI showcase.
 */
@Composable
fun BedrockManagerScreen(
    state: LauncherUiState,
    onBack: () -> Unit,
    onPlayOrInstall: () -> Unit,
    onSelectInstallation: (BedrockInstallation) -> Unit,
    onAddInstallation: (String, String, String, String) -> Unit,
    onUpdateInstallationIcon: (BedrockInstallation, String) -> Unit,
    onDeleteInstallation: (BedrockInstallation) -> Unit,
    onUpdateConfig: ((BedrockAdvancedConfig) -> BedrockAdvancedConfig) -> Unit,
    onSaveConfig: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onOpenStorage: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingIconInst by remember { mutableStateOf<BedrockInstallation?>(null) }
    val active = state.activeBedrock
    val detectedVersion = state.bedrockInfo.versionName ?: active?.version ?: "Not installed"
    val maxSafe = state.deviceSpecs.maxSafeRamMib.coerceAtLeast(LauncherRepository.MIN_RAM_MIB * 2)
    val ramSteps = ((maxSafe - LauncherRepository.MIN_RAM_MIB) / LauncherRepository.RAM_STEP_MIB - 1).coerceAtLeast(0)

    StoneEmeraldPanel(
        modifier = Modifier
            .fillMaxSize()
            .testTag("bedrock_manager_screen"),
        showCornerGems = true,
        showVineAccents = true,
        useWaterfallBackground = true,
        backdropScrimAlpha = 0.72f,
        contentPadding = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ForestSurface.copy(alpha = 0.90f))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("bedrock_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StoneLight)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                GoldBlockTitle(text = "BEDROCK EDITION", fontSize = 18.sp)
                Text(
                    text = "Launch Manager & Settings",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onOpenAdvanced, modifier = Modifier.testTag("bedrock_open_advanced_button")) {
                Image(
                    painter = painterResource(id = R.drawable.ic_item_gear),
                    contentDescription = "Bedrock Advanced",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        StoneBorderStrip()

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "bedrock_current") {
                Surface(
                    color = Color(0xD8081E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, if (state.bedrockInstalled) NeonEmerald else AmberGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(
                                        if (state.bedrockInstalled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f)
                                        else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f),
                                        RoundedCornerShape(8.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                InstanceBlockIcon(
                                    iconId = active?.iconId ?: LauncherInstanceIcons.DEFAULT_BEDROCK_ICON,
                                    size = 30.dp,
                                    fallbackId = LauncherInstanceIcons.DEFAULT_BEDROCK_ICON
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CURRENT VERSION: $detectedVersion",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (state.bedrockInstalled) "Minecraft installed & ready"
                                    else "Install official Minecraft from Play Store",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.bedrockInstalled) NeonEmerald else AmberGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        EmeraldPlayButton(
                            text = if (state.bedrockInstalled) "PLAY" else "INSTALL",
                            leadingIcon = if (state.bedrockInstalled) Icons.Filled.PlayArrow else Icons.Filled.PhoneAndroid,
                            onClick = onPlayOrInstall,
                            modifier = Modifier.fillMaxWidth().testTag("bedrock_play_button"),
                            height = 50.dp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val relStatus = if (state.bedrockInfo.releaseInstalled) "Release ${state.bedrockInfo.releaseVersion}" else "Release missing"
                        val betaStatus = if (state.bedrockInfo.betaInstalled) "Beta ${state.bedrockInfo.betaVersion}" else "Beta missing"
                        Text(
                            text = "$relStatus  •  $betaStatus",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item(key = "bedrock_unified_storage") {
                val totalMods = state.bedrockStorageItems.size
                val totalWorlds = state.bedrockWorldItems.size
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenStorage)
                        .testTag("bedrock_open_storage_button"),
                    color = Color(0xE009261B),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, NeonEmerald.copy(alpha = 0.85f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_item_chest),
                                contentDescription = "Storage",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "STORAGE",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NeonEmerald,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                StatusPill(
                                    text = "$totalMods MODS • $totalWorlds WORLDS",
                                    containerColor = AmberGold,
                                    contentColor = OnEmerald
                                )
                            }
                            Text(
                                text = "Add-ons, Mods, Shaders & Worlds",
                                style = MaterialTheme.typography.bodySmall,
                                color = StoneLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "CurseForge browser, Export to Game & World backups",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item(key = "bedrock_versions") {
                Surface(
                    color = Color(0xD8081E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionHeader(
                                title = "INSTALLED VERSIONS",
                                badge = "${state.bedrockInstallations.size}",
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = { showAddDialog = true },
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
                                    .testTag("add_bedrock_profile_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Add Bedrock version", tint = NeonEmerald)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        if (state.bedrockInstallations.isEmpty()) {
                            Surface(
                                color = ForestSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .testTag("bedrock_versions_empty_state")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_item_bedrock),
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "No Bedrock Versions Detected",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = AmberGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Only Minecraft Bedrock versions actually installed on this device are listed here.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        EmeraldPlayButton(
                                            text = "INSTALL",
                                            leadingIcon = Icons.Filled.PhoneAndroid,
                                            onClick = onPlayOrInstall,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("bedrock_empty_install_button"),
                                            height = 48.dp
                                        )
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { showAddDialog = true }
                                                .testTag("bedrock_empty_import_button"),
                                            color = ForestBgDeep,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, NeonEmerald)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "IMPORT / ADD",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = NeonEmerald,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            state.bedrockInstallations.forEach { inst ->
                                val selected = inst.id == state.activeBedrockId
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onSelectInstallation(inst) }
                                        .testTag("bedrock_profile_${inst.id}"),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else ForestSurface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (selected) NeonEmerald else MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(ForestBgDeep, RoundedCornerShape(8.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        InstanceBlockIcon(
                                            iconId = inst.iconId,
                                            size = 26.dp,
                                            fallbackId = LauncherInstanceIcons.DEFAULT_BEDROCK_ICON
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = inst.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selected) NeonEmerald else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${inst.version} • ${inst.channel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selected) {
                                        StatusPill(text = "Active", containerColor = NeonEmerald, contentColor = OnEmerald)
                                    }
                                    IconButton(
                                        onClick = { editingIconInst = inst },
                                        modifier = Modifier.testTag("edit_bedrock_icon_${inst.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Change icon", tint = AmberGold)
                                    }
                                    if (inst.isCustom) {
                                        IconButton(onClick = { onDeleteInstallation(inst) }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                }
            }

            item(key = "bedrock_quick_settings") {
                Surface(
                    color = Color(0xD8081E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_item_emerald),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            SectionHeader(title = "QUICK SETTINGS", modifier = Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Memory Allocation", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                String.format(Locale.ROOT, "%.1f GB / %.1f GB", state.bedrockConfig.maxRamMib / 1024f, maxSafe / 1024f),
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonEmerald
                            )
                        }
                        Slider(
                            value = state.bedrockConfig.maxRamMib.toFloat(),
                            onValueChange = { raw ->
                                val snapped = (raw / LauncherRepository.RAM_STEP_MIB).roundToInt() * LauncherRepository.RAM_STEP_MIB
                                onUpdateConfig { it.copy(maxRamMib = snapped) }
                            },
                            onValueChangeFinished = onSaveConfig,
                            valueRange = LauncherRepository.MIN_RAM_MIB.toFloat()..maxSafe.toFloat(),
                            steps = ramSteps,
                            colors = SliderDefaults.colors(thumbColor = NeonEmerald, activeTrackColor = NeonEmerald)
                        )
                        Text("Resolution", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(6.dp))
                        OptionChipRow(
                            options = LauncherCatalog.resolutions,
                            selected = state.bedrockConfig.resolution,
                            labelOf = { it },
                            onSelect = { res ->
                                onUpdateConfig { it.copy(resolution = res) }
                                onSaveConfig()
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingToggleRow(
                            title = "Mods & Add-ons",
                            description = "Prefer behavior & resource packs enabled.",
                            checked = state.bedrockConfig.addonsEnabled,
                            onCheckedChange = { v ->
                                onUpdateConfig { it.copy(addonsEnabled = v) }
                                onSaveConfig()
                            },
                            testTag = "bedrock_addons_switch"
                        )
                        SettingToggleRow(
                            title = "Offline Mode",
                            description = "Prefer offline single-player mode.",
                            checked = state.bedrockConfig.offlineMode,
                            onCheckedChange = { v ->
                                onUpdateConfig { it.copy(offlineMode = v) }
                                onSaveConfig()
                            },
                            testTag = "bedrock_offline_switch"
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddBedrockProfileDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { name, version, channel, iconId ->
                showAddDialog = false
                onAddInstallation(name, version, channel, iconId)
            }
        )
    }

    editingIconInst?.let { target ->
        var chosenIcon by remember(target.id) { mutableStateOf(target.iconId) }
        AlertDialog(
            onDismissRequest = { editingIconInst = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Choose Icon for ${target.name}", fontWeight = FontWeight.Bold) },
            text = {
                InstanceIconPickerRow(
                    selectedIconId = chosenIcon,
                    onSelect = { chosenIcon = it }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        editingIconInst = null
                        onUpdateInstallationIcon(target, chosenIcon)
                    },
                    modifier = Modifier.testTag("save_bedrock_icon_button")
                ) {
                    Text("Save", color = NeonEmerald)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingIconInst = null }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Exact Panel 6 ("BEDROCK ADVANCED") from the user's UI showcase.
 */
@Composable
fun BedrockAdvancedScreen(
    state: LauncherUiState,
    onBack: () -> Unit,
    onUpdateConfig: ((BedrockAdvancedConfig) -> BedrockAdvancedConfig) -> Unit,
    onSaveConfig: () -> Unit,
    onResetConfig: () -> Unit
) {
    val cfg = state.bedrockConfig
    val maxSafe = state.deviceSpecs.maxSafeRamMib.coerceAtLeast(LauncherRepository.MIN_RAM_MIB * 2)
    val ramSteps = ((maxSafe - LauncherRepository.MIN_RAM_MIB) / LauncherRepository.RAM_STEP_MIB - 1).coerceAtLeast(0)

    StoneEmeraldPanel(
        modifier = Modifier
            .fillMaxSize()
            .testTag("bedrock_advanced_screen"),
        showCornerGems = true,
        showVineAccents = true,
        useWaterfallBackground = true,
        backdropScrimAlpha = 0.74f,
        contentPadding = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ForestSurface.copy(alpha = 0.90f))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("br_adv_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StoneLight)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                GoldBlockTitle(text = "ADVANCED SETTINGS", fontSize = 17.sp)
                Text(
                    text = "Bedrock Configuration",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(48.dp))
        }
        StoneBorderStrip()

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "perf_ram") {
                Surface(
                    color = Color(0xD8081E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        SectionHeader(title = "PERFORMANCE & RAM", badge = "${cfg.targetFps} FPS")
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Max Allocated RAM", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                String.format(Locale.ROOT, "%.1f GB / %.1f GB", cfg.maxRamMib / 1024f, maxSafe / 1024f),
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonEmerald
                            )
                        }
                        Slider(
                            value = cfg.maxRamMib.toFloat(),
                            onValueChange = { raw ->
                                val snapped = (raw / LauncherRepository.RAM_STEP_MIB).roundToInt() * LauncherRepository.RAM_STEP_MIB
                                onUpdateConfig { it.copy(maxRamMib = snapped) }
                            },
                            valueRange = LauncherRepository.MIN_RAM_MIB.toFloat()..maxSafe.toFloat(),
                            steps = ramSteps,
                            colors = SliderDefaults.colors(thumbColor = NeonEmerald, activeTrackColor = NeonEmerald)
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Render Distance Limit", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("${cfg.renderDistanceChunks} chunks", style = MaterialTheme.typography.labelSmall, color = AmberGold)
                        }
                        Slider(
                            value = cfg.renderDistanceChunks.toFloat(),
                            onValueChange = { raw -> onUpdateConfig { it.copy(renderDistanceChunks = raw.roundToInt()) } },
                            valueRange = 4f..32f,
                            colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold)
                        )
                        Text("Target FPS", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(6.dp))
                        OptionChipRow(
                            options = listOf(30, 60, 90, 120),
                            selected = cfg.targetFps,
                            labelOf = { "$it FPS" },
                            onSelect = { fps -> onUpdateConfig { it.copy(targetFps = fps) } }
                        )
                    }
                }
            }

            item(key = "graphics_engine") {
                Surface(
                    color = Color(0xD8081E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        SectionHeader(title = "ADVANCED GRAPHICS & ENGINE")
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Render Engine", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(6.dp))
                        OptionChipRow(
                            options = RenderEngine.entries,
                            selected = cfg.renderEngine,
                            labelOf = { it.label },
                            onSelect = { e -> onUpdateConfig { it.copy(renderEngine = e) } }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Upscaling", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(6.dp))
                        OptionChipRow(
                            options = UpscalingMode.entries,
                            selected = cfg.upscalingMode,
                            labelOf = { it.label },
                            onSelect = { m -> onUpdateConfig { it.copy(upscalingMode = m) } }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingToggleRow(
                            title = "Ray Tracing (RTX)",
                            description = "Saved profile preference (hardware dependent).",
                            checked = cfg.rayTracing,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(rayTracing = v) } },
                            testTag = "br_rtx_switch"
                        )
                        SettingToggleRow(
                            title = "VSync & FPS",
                            description = "Smooth frame pacing & lower battery heat.",
                            checked = cfg.vsyncEnabled,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(vsyncEnabled = v) } },
                            testTag = "br_vsync_switch"
                        )
                    }
                }
            }

            item(key = "dirs_network") {
                Surface(
                    color = Color(0xD8081E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        SectionHeader(title = "DIRECTORIES & NETWORK")
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Package: ${LauncherRepository.MINECRAFT_BEDROCK_PACKAGE}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonEmerald
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = cfg.multiplayerPort,
                            onValueChange = { v -> onUpdateConfig { it.copy(multiplayerPort = v.filter(Char::isDigit).take(5)) } },
                            label = { Text("Multiplayer Port") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = cfg.proxyServer,
                            onValueChange = { v -> onUpdateConfig { it.copy(proxyServer = v) } },
                            label = { Text("Proxy Server (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        SettingToggleRow(
                            title = "Auto Update Backups",
                            description = "Remind before major Bedrock updates.",
                            checked = cfg.autoUpdateBackups,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(autoUpdateBackups = v) } },
                            testTag = "br_backups_switch"
                        )
                    }
                }
            }
        }

        StoneBorderStrip()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ForestSurface.copy(alpha = 0.92f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CrimsonResetButton(
                text = "RESET TO DEFAULT",
                onClick = onResetConfig,
                modifier = Modifier.weight(1f).testTag("bedrock_reset_button")
            )
            EmeraldPlayButton(
                text = "SAVE & APPLY",
                onClick = onSaveConfig,
                modifier = Modifier.weight(1f).testTag("bedrock_save_button"),
                height = 48.dp
            )
        }
    }
}

@Composable
private fun AddBedrockProfileDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf("Custom") }
    var selectedIconId by remember { mutableStateOf(LauncherInstanceIcons.DEFAULT_BEDROCK_ICON) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Import / Add Bedrock Version", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile Name") },
                    placeholder = { Text("My Bedrock Build") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = version,
                    onValueChange = { version = it },
                    label = { Text("Version") },
                    placeholder = { Text("e.g. 1.21.51") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OptionChipRow(
                    options = listOf("Release", "Preview", "Beta", "Custom"),
                    selected = channel,
                    labelOf = { it },
                    onSelect = { channel = it }
                )
                InstanceIconPickerRow(
                    selectedIconId = selectedIconId,
                    onSelect = { selectedIconId = it }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(name, version, channel, selectedIconId) }) {
                Text("Add", color = NeonEmerald)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
