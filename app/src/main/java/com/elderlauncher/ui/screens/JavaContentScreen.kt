package com.elderlauncher.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.elderlauncher.R
import com.elderlauncher.data.formatBytes
import com.elderlauncher.data.storage.JavaContentManager
import com.elderlauncher.data.model.JavaContentItem
import com.elderlauncher.data.model.JavaContentMode
import com.elderlauncher.data.model.JavaContentTab
import com.elderlauncher.data.model.ModrinthProject
import com.elderlauncher.ui.LauncherUiState
import com.elderlauncher.ui.components.EmeraldPlayButton
import com.elderlauncher.ui.components.GoldBlockTitle
import com.elderlauncher.ui.components.InstanceBlockIcon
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
 * Cubiq / Zalith style Java Mods (`.jar`) and Shaders (`.zip`) Manager matching
 * the Bedrock Storage Hub layout and the waterfall/stone/emerald theme.
 */
@Composable
fun JavaContentScreen(
    state: LauncherUiState,
    initialTab: JavaContentTab,
    onBack: () -> Unit,
    onSelectTab: (JavaContentTab) -> Unit,
    onRefresh: () -> Unit,
    onImportUris: (JavaContentTab, List<Uri>) -> Unit,
    onToggleEnabled: (JavaContentItem) -> Unit,
    onDeleteItem: (JavaContentItem) -> Unit,
    onOpenFolder: (JavaContentTab) -> Unit,
    onOpenGameRoot: () -> Unit,
    onSearchCatalog: (query: String, tab: JavaContentTab, filterByInstance: Boolean) -> Unit,
    onDownloadProject: (ModrinthProject, JavaContentTab, filterByInstance: Boolean) -> Unit,
    onPickerError: (String, String) -> Unit
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var activeMode by remember { mutableStateOf(JavaContentMode.INSTALLED) }
    var searchQuery by remember { mutableStateOf("") }
    var filterByInstance by remember { mutableStateOf(true) }

    val activeJava = state.activeJava
    val installedItems = when (activeTab) {
        JavaContentTab.MODS -> state.javaModItems
        JavaContentTab.SHADERS -> state.javaShaderItems
        JavaContentTab.RESOURCE_PACKS -> state.javaResourcePackItems
        JavaContentTab.MODPACKS -> state.javaModpackItems
        JavaContentTab.WORLDS -> state.javaWorldItems
    }

    val fileImportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportUris(activeTab, uris)
        }
    }

    LaunchedEffect(activeTab, activeMode, filterByInstance) {
        if (activeMode == JavaContentMode.BROWSE) {
            onSearchCatalog(searchQuery, activeTab, filterByInstance)
        }
    }

    StoneEmeraldPanel(
        modifier = Modifier
            .fillMaxSize()
            .testTag("java_content_screen"),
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
            IconButton(onClick = onBack, modifier = Modifier.testTag("java_content_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StoneLight)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                GoldBlockTitle(text = "CONTENT BROWSER", fontSize = 18.sp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    InstanceBlockIcon(iconId = activeJava.iconId, size = 14.dp)
                    Text(
                        text = "${activeJava.name} (${activeJava.version} • ${activeJava.modLoader.label})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onRefresh, modifier = Modifier.testTag("java_content_refresh_button")) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh content", tint = NeonEmerald)
            }
        }
        StoneBorderStrip()

        // Primary Category Tabs: Mods | Shaders | Resource Packs | Modpacks | Worlds
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            JavaContentTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val tabItems = when (tab) {
                    JavaContentTab.MODS -> state.javaModItems
                    JavaContentTab.SHADERS -> state.javaShaderItems
                    JavaContentTab.RESOURCE_PACKS -> state.javaResourcePackItems
                    JavaContentTab.MODPACKS -> state.javaModpackItems
                    JavaContentTab.WORLDS -> state.javaWorldItems
                }
                val count = tabItems.size
                val enabledCount = tabItems.count { it.enabled }
                val subText = if (tab == JavaContentTab.WORLDS) "$count saved" else "$enabledCount / $count active"
                Surface(
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            activeTab = tab
                            onSelectTab(tab)
                        }
                        .testTag("java_content_tab_${tab.name.lowercase()}"),
                    color = if (selected) NeonEmerald else ForestBgDeep,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, if (selected) Color(0xFF9EFFC9) else MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = tab.shortTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) OnEmerald else StoneLight,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) OnEmerald.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Sub-mode switcher: INSTALLED | BROWSE MODS
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            JavaContentMode.entries.forEach { mode ->
                val selected = activeMode == mode
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { activeMode = mode }
                        .testTag("java_content_mode_${mode.name.lowercase()}"),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else ForestSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (selected) AmberGold else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) AmberGold else StoneLight,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Active download banner
        AnimatedVisibility(visible = state.javaDownloadLabel != null) {
            Surface(
                color = Color(0xE80A2D1E),
                border = BorderStroke(1.dp, NeonEmerald),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("java_content_download_banner")
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(18.dp))
                        Text(
                            text = state.javaDownloadLabel.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    val frac = state.javaDownloadFraction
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
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Quick actions card
            item(key = "java_content_actions") {
                Surface(
                    color = Color(0xD8081E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = "INSTANCE FOLDERS & ACTIONS",
                            badge = "${activeTab.folderName}/"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            JavaActionTile(
                                label = when (activeTab) {
                                    JavaContentTab.MODS -> "Import\n.jar Mod"
                                    JavaContentTab.SHADERS -> "Import\n.zip Shader"
                                    JavaContentTab.RESOURCE_PACKS -> "Import\nPack .zip"
                                    JavaContentTab.MODPACKS -> "Import\nModpack"
                                    JavaContentTab.WORLDS -> "Import\nWorld Zip"
                                },
                                icon = Icons.Filled.UploadFile,
                                tint = NeonEmerald,
                                onClick = {
                                    runCatching { fileImportPicker.launch(arrayOf("*/*")) }
                                        .onFailure { onPickerError("Picker missing", "No file picker app found.") }
                                },
                                modifier = Modifier.weight(1f).testTag("java_content_import_button")
                            )
                            JavaActionTile(
                                label = "Open\n${activeTab.folderName}/",
                                icon = Icons.Filled.FolderOpen,
                                tint = AmberGold,
                                onClick = { onOpenFolder(activeTab) },
                                modifier = Modifier.weight(1f).testTag("java_content_open_folder_button")
                            )
                            JavaActionTile(
                                label = "Open\nGame Root",
                                icon = Icons.Filled.FolderOpen,
                                tint = StoneLight,
                                onClick = onOpenGameRoot,
                                modifier = Modifier.weight(1f).testTag("java_content_open_root_button")
                            )
                        }
                    }
                }
            }

            if (activeMode == JavaContentMode.INSTALLED) {
                if (installedItems.isEmpty()) {
                    item(key = "java_content_empty") {
                        JavaEmptyCard(
                            tab = activeTab,
                            onBrowse = { activeMode = JavaContentMode.BROWSE },
                            onImport = {
                                runCatching { fileImportPicker.launch(arrayOf("*/*")) }
                                    .onFailure { onPickerError("Picker missing", "No file picker app found.") }
                            }
                        )
                    }
                } else {
                    items(items = installedItems, key = { it.id }) { item ->
                        JavaInstalledItemCard(
                            item = item,
                            tab = activeTab,
                            onToggle = { onToggleEnabled(item) },
                            onDelete = { onDeleteItem(item) }
                        )
                    }
                }
            } else {
                // Modrinth Catalog Search Bar
                item(key = "catalog_search") {
                    Surface(
                        color = Color(0xD8081E16),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(
                                title = "MODRINTH CATALOG",
                                badge = activeTab.shortTitle.uppercase()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = {
                                        Text(
                                            when (activeTab) {
                                                JavaContentTab.MODS -> "Search Sodium, Iris, JEI…"
                                                JavaContentTab.SHADERS -> "Search Complementary, BSL…"
                                                JavaContentTab.RESOURCE_PACKS -> "Search Faithful, Fresh Animations…"
                                                JavaContentTab.MODPACKS -> "Search Fabulously Optimized, Create…"
                                                JavaContentTab.WORLDS -> "Search survival, skyblock, maps…"
                                            }
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = { onSearchCatalog(searchQuery, activeTab, filterByInstance) }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("modrinth_search_input")
                                )
                                Surface(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSearchCatalog(searchQuery, activeTab, filterByInstance) }
                                        .testTag("modrinth_search_button"),
                                    color = NeonEmerald,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.Search,
                                            contentDescription = "Search Modrinth",
                                            tint = OnEmerald
                                        )
                                    }
                                }
                            }
                            SettingToggleRow(
                                title = "Match Active Instance",
                                description = when (activeTab) {
                                    JavaContentTab.MODS, JavaContentTab.MODPACKS -> "Prefer ${activeJava.version} • ${activeJava.modLoader.label} builds"
                                    JavaContentTab.SHADERS -> "Prefer ${activeJava.version} compatible shaders"
                                    JavaContentTab.RESOURCE_PACKS -> "Prefer ${activeJava.version} resource packs"
                                    JavaContentTab.WORLDS -> "Prefer ${activeJava.version} maps"
                                },
                                checked = filterByInstance,
                                onCheckedChange = { filterByInstance = it },
                                testTag = "modrinth_match_instance_switch"
                            )
                        }
                    }
                }

                val isLoading = state.modrinthLoading
                val errorText = state.modrinthError
                val results = state.modrinthResults
                val modrinthWorldsNotice = activeTab == JavaContentTab.WORLDS

                when {
                    modrinthWorldsNotice -> {
                        item(key = "modrinth_worlds_notice") {
                            Surface(
                                color = Color(0xD80A2319),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.2.dp, NeonEmerald.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("modrinth_worlds_info_banner")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Info, contentDescription = null, tint = NeonEmerald)
                                        Text(
                                            text = "Worlds Unavailable on Modrinth",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = NeonEmerald,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Modrinth's catalog covers Mods, Shaders, Resource Packs, and Modpacks. Import a local .zip / .mcworld directly into saves/.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StoneLight
                                    )
                                    JavaActionTile(
                                        label = "IMPORT WORLD ZIP",
                                        icon = Icons.Filled.UploadFile,
                                        tint = NeonEmerald,
                                        onClick = {
                                            runCatching { fileImportPicker.launch(arrayOf("*/*")) }
                                                .onFailure { onPickerError("Picker missing", "No file picker app found.") }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                    isLoading -> {
                        item(key = "catalog_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CircularProgressIndicator(color = NeonEmerald)
                                    Text("Searching Modrinth…", style = MaterialTheme.typography.bodySmall, color = StoneLight)
                                }
                            }
                        }
                    }
                    errorText != null -> {
                        item(key = "catalog_error") {
                            Surface(
                                color = Color(0xD8261010),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "Modrinth unavailable",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(errorText, style = MaterialTheme.typography.bodySmall, color = StoneLight)
                                    EmeraldPlayButton(
                                        text = "RETRY SEARCH",
                                        onClick = { onSearchCatalog(searchQuery, activeTab, filterByInstance) },
                                        height = 48.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                    results.isEmpty() -> {
                        item(key = "catalog_empty") {
                            Surface(
                                color = Color(0xD8081E16),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.Public, contentDescription = null, tint = AmberGold, modifier = Modifier.size(32.dp))
                                    Text("No matching results", style = MaterialTheme.typography.titleSmall, color = StoneLight, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Try another keyword or turn off Match Active Instance.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        items(items = results, key = { it.projectId }) { project ->
                            val isDownloading = state.javaDownloadingProjectId == project.projectId
                            val looksInstalled = installedItems.any { item ->
                                val cleanName = item.displayName.lowercase()
                                val cleanFile = item.fileName.lowercase()
                                cleanName.contains(project.title.lowercase()) ||
                                    (project.slug.isNotBlank() && cleanFile.contains(project.slug.lowercase()))
                            }
                            ModrinthProjectCard(
                                project = project,
                                isDownloading = isDownloading,
                                busyElsewhere = state.javaDownloadingProjectId != null && !isDownloading,
                                alreadyInstalled = looksInstalled,
                                onDownload = { onDownloadProject(project, activeTab, filterByInstance) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JavaInstalledItemCard(
    item: JavaContentItem,
    tab: JavaContentTab,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val iconBitmap = remember(item.id, item.iconBytes?.size) {
        item.iconBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
        }
    }
    val fallbackRes = when (tab) {
        JavaContentTab.SHADERS -> R.drawable.ic_item_torch
        JavaContentTab.RESOURCE_PACKS -> R.drawable.ic_item_chest
        JavaContentTab.MODPACKS -> R.drawable.ic_item_chest
        JavaContentTab.WORLDS -> R.drawable.ic_item_torch
        JavaContentTab.MODS -> R.drawable.ic_item_anvil
    }
    val badgeColor = when {
        !item.enabled -> StoneLight.copy(alpha = 0.7f)
        item.isShader -> AmberGold
        item.loaderHint.equals("Fabric", true) -> Color(0xFF4CC9FF)
        item.loaderHint.equals("Quilt", true) -> Color(0xFFB388FF)
        item.loaderHint.equals("NeoForge", true) -> Color(0xFFFF9E44)
        else -> NeonEmerald
    }

    Surface(
        color = if (item.enabled) Color(0xD8081E16) else Color(0xB80A1411),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.2.dp, if (item.enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.enabled) 1f else 0.78f)
            .testTag("java_item_card_${item.fileName}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ForestBgDeep)
                        .padding(if (iconBitmap != null) 0.dp else 7.dp),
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
                            painter = painterResource(id = fallbackRes),
                            contentDescription = item.loaderHint,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (item.enabled) MaterialTheme.colorScheme.onSurface else StoneLight,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (item.loaderHint.isNotBlank()) {
                            StatusPill(
                                text = item.loaderHint.uppercase(),
                                containerColor = badgeColor,
                                contentColor = OnEmerald
                            )
                        }
                        if (item.version.isNotBlank()) {
                            Text(
                                text = "v${item.version}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = formatBytes(item.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = StoneLight,
                            maxLines = 1
                        )
                    }
                    if (!item.enabled) {
                        Text(
                            text = "Disabled (.disabled)",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold
                        )
                    } else if (item.author.isNotBlank()) {
                        Text(
                            text = "by ${item.author}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (tab != JavaContentTab.WORLDS) {
                    Switch(
                        checked = item.enabled,
                        onCheckedChange = { onToggle() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnEmerald,
                            checkedTrackColor = NeonEmerald
                        ),
                        modifier = Modifier.testTag("java_item_toggle_${item.fileName}")
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("java_item_delete_${item.fileName}")
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete item", tint = MaterialTheme.colorScheme.error)
                }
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
    }
}

@Composable
private fun ModrinthProjectCard(
    project: ModrinthProject,
    isDownloading: Boolean,
    busyElsewhere: Boolean,
    alreadyInstalled: Boolean,
    onDownload: () -> Unit
) {
    val fallbackRes = if (project.projectType == "shader") R.drawable.ic_item_torch else R.drawable.ic_item_anvil
    Surface(
        color = Color(0xD8081E16),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("modrinth_card_${project.projectId}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ForestBgDeep)
                        .padding(7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (project.iconUrl.isNullOrBlank()) {
                        Image(
                            painter = painterResource(id = fallbackRes),
                            contentDescription = project.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AsyncImage(
                            model = project.iconUrl,
                            contentDescription = project.title,
                            placeholder = painterResource(id = fallbackRes),
                            error = painterResource(id = fallbackRes),
                            fallback = painterResource(id = fallbackRes),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = project.title,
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
                            text = "MR",
                            containerColor = NeonEmerald,
                            contentColor = OnEmerald
                        )
                        StatusPill(
                            text = "${JavaContentManager.formatCompactDownloads(project.downloads)} DL",
                            containerColor = AmberGold,
                            contentColor = OnEmerald
                        )
                        if (project.author.isNotBlank()) {
                            Text(
                                text = "by ${project.author}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StoneLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (project.description.isNotBlank()) {
                        Text(
                            text = project.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            EmeraldPlayButton(
                text = when {
                    isDownloading -> "DOWNLOADING…"
                    alreadyInstalled -> "RE-DOWNLOAD / UPDATE"
                    else -> "DOWNLOAD TO ${when (project.projectType) {
                        "shader" -> "SHADERPACKS/"
                        "resourcepack" -> "RESOURCEPACKS/"
                        "modpack" -> "MODPACKS/"
                        else -> "MODS/"
                    }}"
                },
                leadingIcon = Icons.Filled.Download,
                enabled = !isDownloading && !busyElsewhere,
                onClick = onDownload,
                height = 48.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("modrinth_download_${project.projectId}")
            )
        }
    }
}

@Composable
private fun JavaActionTile(
    label: String,
    icon: ImageVector,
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
private fun JavaEmptyCard(
    tab: JavaContentTab,
    onBrowse: () -> Unit,
    onImport: () -> Unit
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
                painter = painterResource(
                    id = when (tab) {
                        JavaContentTab.SHADERS -> R.drawable.ic_item_torch
                        JavaContentTab.RESOURCE_PACKS, JavaContentTab.MODPACKS -> R.drawable.ic_item_chest
                        JavaContentTab.WORLDS -> R.drawable.ic_item_torch
                        JavaContentTab.MODS -> R.drawable.ic_item_anvil
                    }
                ),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = when (tab) {
                    JavaContentTab.MODS -> "No Java Mods Installed"
                    JavaContentTab.SHADERS -> "No Shader Packs Installed"
                    JavaContentTab.RESOURCE_PACKS -> "No Resource Packs Installed"
                    JavaContentTab.MODPACKS -> "No Modpacks Installed"
                    JavaContentTab.WORLDS -> "No Java Worlds Found"
                },
                style = MaterialTheme.typography.titleMedium,
                color = StoneLight,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = when (tab) {
                    JavaContentTab.MODS -> "Browse Mods or import .jar files directly into the active instance's mods/ folder. Toggle mods on/off anytime."
                    JavaContentTab.SHADERS -> "Browse Mods or import .zip shader packs directly into shaderpacks/. Toggle shaders on/off anytime."
                    JavaContentTab.RESOURCE_PACKS -> "Browse Modrinth or import .zip resource packs into resourcepacks/."
                    JavaContentTab.MODPACKS -> "Browse Modrinth or import .mrpack / .zip modpacks into modpacks/."
                    JavaContentTab.WORLDS -> "Import .zip / .mcworld maps safely into saves/."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            EmeraldPlayButton(
                text = "BROWSE ${tab.shortTitle.uppercase()}",
                onClick = onBrowse,
                height = 48.dp,
                modifier = Modifier.fillMaxWidth()
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onImport),
                color = ForestSurface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when (tab) {
                            JavaContentTab.MODS -> "IMPORT .JAR FILE"
                            JavaContentTab.SHADERS -> "IMPORT .ZIP SHADER"
                            JavaContentTab.RESOURCE_PACKS -> "IMPORT .ZIP PACK"
                            JavaContentTab.MODPACKS -> "IMPORT .MRPACK / .ZIP"
                            JavaContentTab.WORLDS -> "IMPORT .ZIP / .MCWORLD"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = AmberGold,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
