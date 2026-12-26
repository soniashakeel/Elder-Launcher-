package com.elderlauncher.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elderlauncher.R
import com.elderlauncher.data.formatBytes
import com.elderlauncher.data.model.BedrockPackageType
import com.elderlauncher.data.model.BedrockStorageItem
import com.elderlauncher.data.model.BedrockStorageTab
import com.elderlauncher.data.model.BedrockWorldItem
import com.elderlauncher.ui.LauncherUiState
import com.elderlauncher.ui.components.EmeraldPlayButton
import com.elderlauncher.ui.components.GoldBlockTitle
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

/**
 * Bedrock Storage Hub with two tabs:
 * - **MODS & ADD-ONS**: Displays downloaded `.mcpack`, `.mcaddon`, `.mcworld`, `.mctemplate`, `.zip`
 *   items with icon, name, type, size, and an **Export to the Game** button directly below each
 *   item's icon and name.
 * - **WORLDS**: Lists detected Bedrock worlds with **Export to Device Storage** (`.mcworld` via
 *   SAF CreateDocument or Downloads/ElderLauncher/Exports/Worlds) and re-import support.
 */
@Composable
fun BedrockStorageScreen(
    state: LauncherUiState,
    initialTab: BedrockStorageTab,
    onBack: () -> Unit,
    onOpenBrowser: () -> Unit,
    onRefresh: () -> Unit,
    onPickBedrockFolder: (Uri) -> Unit,
    onImportPackageUri: (Uri) -> Unit,
    onToggleDevFolders: (Boolean) -> Unit,
    onExportPackageToGame: (BedrockStorageItem) -> Unit,
    onOpenPackageInMinecraft: (BedrockStorageItem) -> Unit,
    onDeletePackage: (BedrockStorageItem) -> Unit,
    onExportWorldToDownloads: (BedrockWorldItem) -> Unit,
    onExportWorldToSafUri: (BedrockWorldItem, Uri) -> Unit,
    onPickerError: (String, String) -> Unit
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var pendingSafWorld by remember { mutableStateOf<BedrockWorldItem?>(null) }

    val bedrockFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) onPickBedrockFolder(treeUri)
    }

    val packageImportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportPackageUri(uri)
    }

    val worldSavePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destUri ->
        val target = pendingSafWorld
        pendingSafWorld = null
        if (destUri != null && target != null) {
            onExportWorldToSafUri(target, destUri)
        }
    }

    StoneEmeraldPanel(
        modifier = Modifier
            .fillMaxSize()
            .testTag("bedrock_storage_screen"),
        showCornerGems = true,
        showVineAccents = true,
        useWaterfallBackground = true,
        backdropScrimAlpha = 0.74f,
        contentPadding = 0.dp
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ForestSurface.copy(alpha = 0.92f))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("br_storage_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StoneLight)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                GoldBlockTitle(text = "STORAGE", fontSize = 18.sp)
                Text(
                    text = "Add-ons, Mods, Shaders & Worlds",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onRefresh, modifier = Modifier.testTag("br_storage_refresh_button")) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh storage", tint = NeonEmerald)
            }
        }
        StoneBorderStrip()

        // Tabs: Add-ons / Mods / Shaders | Worlds
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BedrockStorageTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val count = if (tab == BedrockStorageTab.MODS) state.bedrockStorageItems.size else state.bedrockWorldItems.size
                val title = if (tab == BedrockStorageTab.MODS) "Add-ons & Mods" else "Worlds"
                val subtitle = if (tab == BedrockStorageTab.MODS) "Shaders • $count saved" else "$count detected"
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { activeTab = tab }
                        .testTag("br_storage_tab_${tab.name.lowercase()}"),
                    color = if (selected) NeonEmerald else ForestBgDeep,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, if (selected) Color(0xFF9EFFC9) else MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) OnEmerald else StoneLight,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) OnEmerald.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Active download banner if a CurseForge download is running
        if (state.bedrockDownloadLabel != null) {
            Surface(
                color = Color(0xE80A2D1E),
                border = BorderStroke(1.dp, NeonEmerald),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(18.dp))
                        Text(
                            text = state.bedrockDownloadLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    val frac = state.bedrockDownloadFraction
                    if (frac != null && frac >= 0f) {
                        LinearProgressIndicator(
                            progress = { frac.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = NeonEmerald,
                            trackColor = ForestBgDeep
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = NeonEmerald,
                            trackColor = ForestBgDeep
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Target Bedrock directory / action strip
            item(key = "storage_target_card") {
                Surface(
                    color = Color(0xD8081E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = "TARGET & QUICK ACTIONS",
                            badge = state.bedrockStorageTargetLabel
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StorageActionTile(
                                label = "Browse\nCurseForge",
                                icon = Icons.Filled.Public,
                                tint = AmberGold,
                                onClick = onOpenBrowser,
                                modifier = Modifier.weight(1f).testTag("br_storage_browse_button")
                            )
                            StorageActionTile(
                                label = if (activeTab == BedrockStorageTab.MODS) "Import\nPack/Zip" else "Import\n.mcworld",
                                icon = Icons.Filled.UploadFile,
                                tint = NeonEmerald,
                                onClick = {
                                    runCatching { packageImportPicker.launch(arrayOf("*/*")) }
                                        .onFailure { onPickerError("Picker missing", "No file picker app found.") }
                                },
                                modifier = Modifier.weight(1f).testTag("br_storage_import_button")
                            )
                            StorageActionTile(
                                label = "Bedrock\nFolder",
                                icon = Icons.Filled.FolderOpen,
                                tint = StoneLight,
                                onClick = {
                                    runCatching { bedrockFolderPicker.launch(null) }
                                        .onFailure { onPickerError("Picker missing", "No folder picker app found.") }
                                },
                                modifier = Modifier.weight(1f).testTag("br_storage_pick_folder_button")
                            )
                        }
                        if (activeTab == BedrockStorageTab.MODS) {
                            SettingToggleRow(
                                title = "Use Development Pack Folders",
                                description = "Install to development_behavior_packs / development_resource_packs.",
                                checked = state.bedrockUseDevFolders,
                                onCheckedChange = onToggleDevFolders,
                                testTag = "br_storage_dev_folders_switch"
                            )
                        }
                    }
                }
            }

            if (activeTab == BedrockStorageTab.MODS) {
                if (state.bedrockStorageItems.isEmpty()) {
                    item(key = "empty_mods") {
                        EmptyStorageCard(
                            title = "No Downloaded Mods Yet",
                            message = "Browse CurseForge to download .mcpack, .mcaddon, shaders, or .mcworld files — they appear here ready to Export to the Game.",
                            ctaLabel = "OPEN CURSEFORGE BROWSER",
                            onCta = onOpenBrowser
                        )
                    }
                } else {
                    items(items = state.bedrockStorageItems, key = { it.id }) { item ->
                        val isBusy = state.bedrockBusyItemId == item.id
                        StorageModCard(
                            item = item,
                            isBusy = isBusy,
                            useDevFolders = state.bedrockUseDevFolders,
                            onExportToGame = { onExportPackageToGame(item) },
                            onOpenInMinecraft = { onOpenPackageInMinecraft(item) },
                            onDelete = { onDeletePackage(item) }
                        )
                    }
                }
            } else {
                if (state.bedrockWorldItems.isEmpty()) {
                    item(key = "empty_worlds") {
                        EmptyStorageCard(
                            title = "No Bedrock Worlds Detected",
                            message = "On Android 11+, Minecraft restricts /Android/data/. Tap Bedrock Folder above to grant access, or import a .mcworld file into local storage.",
                            ctaLabel = "PICK BEDROCK FOLDER",
                            onCta = {
                                runCatching { bedrockFolderPicker.launch(null) }
                                    .onFailure { onPickerError("Picker missing", "No folder picker app found.") }
                            }
                        )
                    }
                } else {
                    items(items = state.bedrockWorldItems, key = { it.id }) { world ->
                        val isBusy = state.bedrockBusyItemId == world.id
                        StorageWorldCard(
                            world = world,
                            isBusy = isBusy,
                            onExportToDownloads = { onExportWorldToDownloads(world) },
                            onExportToCustomFolder = {
                                pendingSafWorld = world
                                val suggested = "${world.worldName.replace(Regex("[^A-Za-z0-9._ -]"), "_").ifBlank { "world" }}.mcworld"
                                runCatching { worldSavePicker.launch(suggested) }
                                    .onFailure {
                                        pendingSafWorld = null
                                        onPickerError("Picker missing", "No document saver app found.")
                                    }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageModCard(
    item: BedrockStorageItem,
    isBusy: Boolean,
    useDevFolders: Boolean,
    onExportToGame: () -> Unit,
    onOpenInMinecraft: () -> Unit,
    onDelete: () -> Unit
) {
    val iconBitmap = remember(item.id, item.iconBytes?.size) {
        item.iconBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
        }
    }
    val fallbackIconRes = when (item.type) {
        BedrockPackageType.BEHAVIOR_PACK -> R.drawable.ic_item_anvil
        BedrockPackageType.RESOURCE_PACK -> R.drawable.ic_item_book
        BedrockPackageType.SHADER_PACK -> R.drawable.ic_item_torch
        BedrockPackageType.ADDON_BUNDLE -> R.drawable.ic_item_chest
        BedrockPackageType.WORLD, BedrockPackageType.WORLD_TEMPLATE -> R.drawable.ic_item_bedrock
        BedrockPackageType.UNKNOWN -> R.drawable.ic_item_pickaxe
    }
    val pillColor = when (item.type) {
        BedrockPackageType.BEHAVIOR_PACK -> NeonEmerald
        BedrockPackageType.RESOURCE_PACK -> Color(0xFF4CC9FF)
        BedrockPackageType.SHADER_PACK -> AmberGold
        BedrockPackageType.ADDON_BUNDLE -> Color(0xFF9C7CFF)
        BedrockPackageType.WORLD, BedrockPackageType.WORLD_TEMPLATE -> Color(0xFF7BE06B)
        BedrockPackageType.UNKNOWN -> StoneLight
    }

    Surface(
        color = Color(0xD8081E16),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("storage_mod_card_${item.fileName}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Top row: Icon + Name + Type + Size + Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ForestBgDeep)
                        .padding(if (iconBitmap != null) 0.dp else 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap.asImageBitmap(),
                            contentDescription = item.displayName,
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = fallbackIconRes),
                            contentDescription = item.type.label,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            text = item.type.label.uppercase(),
                            containerColor = pillColor,
                            contentColor = OnEmerald
                        )
                        Text(
                            text = formatBytes(item.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = StoneLight
                        )
                    }
                    if (item.description.isNotBlank()) {
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("delete_storage_mod_${item.fileName}")
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete package", tint = MaterialTheme.colorScheme.error)
                }
            }

            // Directly below icon & name: "Export to the Game" button
            val destPreview = if (useDevFolders) item.type.devFolderName else item.type.targetFolderName
            EmeraldPlayButton(
                text = if (isBusy) "EXPORTING…" else "EXPORT TO THE GAME",
                leadingIcon = Icons.Filled.Download,
                enabled = !isBusy,
                onClick = onExportToGame,
                height = 48.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_to_game_${item.fileName}")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.lastExportStatus ?: "Target: $destPreview/",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.lastExportStatus != null) NeonEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !isBusy, onClick = onOpenInMinecraft),
                    color = ForestBgDeep,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in Minecraft", tint = AmberGold, modifier = Modifier.size(16.dp))
                        Text("Open MC", style = MaterialTheme.typography.labelSmall, color = AmberGold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageWorldCard(
    world: BedrockWorldItem,
    isBusy: Boolean,
    onExportToDownloads: () -> Unit,
    onExportToCustomFolder: () -> Unit
) {
    val iconBitmap = remember(world.id, world.iconBytes?.size) {
        world.iconBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
        }
    }
    Surface(
        color = Color(0xD8081E16),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("storage_world_card_${world.folderName}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ForestBgDeep)
                        .padding(if (iconBitmap != null) 0.dp else 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap.asImageBitmap(),
                            contentDescription = world.worldName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.ic_item_bedrock),
                            contentDescription = "Bedrock World",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = world.worldName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(text = world.sourceLabel.uppercase(), containerColor = AmberGold, contentColor = OnEmerald)
                        Text(formatBytes(world.sizeBytes), style = MaterialTheme.typography.labelSmall, color = StoneLight)
                    }
                    Text(
                        text = "Folder: ${world.folderName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            EmeraldPlayButton(
                text = if (isBusy) "PACKAGING .MCWORLD…" else "EXPORT TO DEVICE STORAGE",
                leadingIcon = Icons.Filled.Download,
                enabled = !isBusy,
                onClick = onExportToDownloads,
                height = 48.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_world_downloads_${world.folderName}")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = world.lastExportStatus ?: "Exports as .mcworld archive",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (world.lastExportStatus != null) NeonEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !isBusy, onClick = onExportToCustomFolder),
                    color = ForestBgDeep,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = "Choose folder", tint = NeonEmerald, modifier = Modifier.size(16.dp))
                        Text("Save As…", style = MaterialTheme.typography.labelSmall, color = NeonEmerald, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageActionTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = ForestSurface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 13.sp),
                color = StoneLight,
                fontWeight = FontWeight.Bold,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun EmptyStorageCard(
    title: String,
    message: String,
    ctaLabel: String,
    onCta: () -> Unit
) {
    Surface(
        color = Color(0xD8081E16),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_item_chest),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(44.dp)
            )
            Text(title, style = MaterialTheme.typography.titleMedium, color = StoneLight, fontWeight = FontWeight.Bold)
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            EmeraldPlayButton(
                text = ctaLabel,
                onClick = onCta,
                height = 48.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
