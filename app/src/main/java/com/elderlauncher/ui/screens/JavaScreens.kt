package com.elderlauncher.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.elderlauncher.core.engine.CubiqRenderer
import com.elderlauncher.core.runtime.BackgroundDownloadState
import com.elderlauncher.core.runtime.BackgroundDownloadStatus
import com.elderlauncher.data.model.GcAlgorithm
import com.elderlauncher.data.model.JavaAdvancedConfig
import com.elderlauncher.data.model.JavaInstallation
import com.elderlauncher.data.model.LauncherCatalog
import com.elderlauncher.data.model.ModLoader
import com.elderlauncher.ui.LauncherUiState
import com.elderlauncher.ui.components.AccountHeadAvatar
import com.elderlauncher.ui.components.ActiveAccountChip
import com.elderlauncher.ui.components.CreditsBadgeCard
import com.elderlauncher.ui.components.CrimsonResetButton
import com.elderlauncher.ui.components.EmeraldPlayButton
import com.elderlauncher.ui.components.GoldBlockTitle
import com.elderlauncher.ui.components.InstanceBlockIcon
import com.elderlauncher.ui.components.InstanceIconPickerRow
import com.elderlauncher.ui.components.LauncherInstanceIcons
import com.elderlauncher.ui.components.MorphingPlayDownloadBar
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
 * Exact Panel 1 ("JAVA MANAGER") from the user's UI showcase.
 */
@Composable
fun JavaManagerScreen(
    state: LauncherUiState,
    onBack: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenSkins: () -> Unit,
    onPlayJava: () -> Unit,
    onSelectInstallation: (JavaInstallation) -> Unit,
    onAddInstallation: (String, String, ModLoader, String) -> Unit,
    onEditInstallation: (JavaInstallation, String, String, ModLoader, String) -> Unit,
    onDeleteInstallation: (JavaInstallation) -> Unit,
    onUpdateConfig: ((JavaAdvancedConfig) -> JavaAdvancedConfig) -> Unit,
    onToggleOfflineMode: (Boolean) -> Unit,
    onSaveConfig: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onOpenContent: () -> Unit,
    onOpenInstanceDirectory: () -> Unit,
    downloadState: BackgroundDownloadState = BackgroundDownloadState(),
    onOpenDownloadConsole: () -> Unit = {},
    onPauseDownload: () -> Unit = {},
    onResumeDownload: () -> Unit = {},
    onPlayReadyDownload: () -> Unit = {},
    onRetryDownload: () -> Unit = {},
    onCancelOrDismissDownload: () -> Unit = {}
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<JavaInstallation?>(null) }
    val active = state.activeJava
    val versionReady = state.javaReadiness.installedVersions.contains(active.version)
    val allReady = state.javaReadiness.runtimeInstalled && versionReady
    val maxSafe = state.deviceSpecs.maxSafeRamMib.coerceAtLeast(LauncherRepository.MIN_RAM_MIB * 2)
    val ramSteps = ((maxSafe - LauncherRepository.MIN_RAM_MIB) / LauncherRepository.RAM_STEP_MIB - 1).coerceAtLeast(0)

    StoneEmeraldPanel(
        modifier = Modifier
            .fillMaxSize()
            .testTag("java_manager_screen"),
        showCornerGems = true,
        showVineAccents = true,
        useWaterfallBackground = true,
        backdropScrimAlpha = 0.72f,
        contentPadding = 0.dp
    ) {
        // Top header bar inside the stone frame (Back | Title | Skins & Advanced icons)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ForestSurface.copy(alpha = 0.90f))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("java_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StoneLight)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                GoldBlockTitle(text = "JAVA EDITION", fontSize = 18.sp)
                Text(
                    text = "Version Manager & Installations",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onOpenSkins, modifier = Modifier.testTag("java_open_skins_button")) {
                val account = state.activeAccount
                if (account != null) {
                    AccountHeadAvatar(
                        avatarPresetId = account.avatarPresetId,
                        customBitmap = state.avatarBitmaps[account.id],
                        size = 28.dp
                    )
                } else {
                    Icon(Icons.Filled.Add, contentDescription = "Add Account", tint = NeonEmerald)
                }
            }
            IconButton(onClick = onOpenAdvanced, modifier = Modifier.testTag("java_open_advanced_button")) {
                Image(
                    painter = painterResource(id = R.drawable.ic_item_gear),
                    contentDescription = "Java Advanced",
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
            item(key = "current_version_card") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Active Profile",
                        style = MaterialTheme.typography.labelLarge,
                        color = StoneLight
                    )
                    ActiveAccountChip(
                        account = state.activeAccount,
                        customAvatarBitmap = state.activeAccount?.let { state.avatarBitmaps[it.id] },
                        onClick = onOpenAccounts,
                        compact = true
                    )
                }
                Surface(
                    color = Color(0xD8081E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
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
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                InstanceBlockIcon(
                                    iconId = active.iconId,
                                    size = 30.dp,
                                    fallbackId = LauncherInstanceIcons.DEFAULT_JAVA_ICON
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CURRENT VERSION: ${active.version}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${active.name} • ${active.modLoader.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonEmerald,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            StatusPill(
                                text = if (allReady) "READY" else "AUTO",
                                containerColor = if (allReady) NeonEmerald else AmberGold,
                                contentColor = OnEmerald
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        val showMorphedDownload = downloadState.isBannerVisible &&
                            downloadState.status != BackgroundDownloadStatus.IDLE &&
                            downloadState.status != BackgroundDownloadStatus.CANCELLED &&
                            (downloadState.request == null || downloadState.request.version == active.version)
                        MorphingPlayDownloadBar(
                            downloadState = downloadState,
                            showMorphed = showMorphedDownload,
                            onPlay = onPlayJava,
                            onOpenConsole = onOpenDownloadConsole,
                            onPause = onPauseDownload,
                            onResume = onResumeDownload,
                            onPlayReady = onPlayReadyDownload,
                            onRetry = onRetryDownload,
                            onCancelOrDismiss = onCancelOrDismissDownload,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Vanilla • Forge • Fabric • Quilt • Cubiq Engine",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onOpenInstanceDirectory)
                                    .testTag("java_open_directory_button"),
                                color = ForestSurface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.7f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.FolderOpen,
                                        contentDescription = "Open Directory",
                                        tint = AmberGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Open Directory",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberGold,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "java_unified_content") {
                val modCount = state.javaModItems.size
                val shaderCount = state.javaShaderItems.size
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenContent)
                        .testTag("java_open_content_button"),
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
                                contentDescription = "Mods and Shaders",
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
                                    text = "MODS & CONTENT",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NeonEmerald,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                StatusPill(
                                    text = "$modCount MODS • $shaderCount SHADERS",
                                    containerColor = AmberGold,
                                    contentColor = OnEmerald
                                )
                            }
                            Text(
                                text = "Browse Mods, Packs, Worlds & Import",
                                style = MaterialTheme.typography.bodySmall,
                                color = StoneLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Mods, Shaders, Resource Packs, Modpacks & Worlds",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item(key = "installations_section") {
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
                                title = "INSTALLATIONS",
                                badge = "${state.javaInstallations.size}",
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showAddDialog = true }
                                    .testTag("add_java_profile_button"),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.7f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Add,
                                        contentDescription = "New Instance",
                                        tint = NeonEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "New Instance",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NeonEmerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        state.javaInstallations.forEach { inst ->
                            val selected = inst.id == state.activeJavaId
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectInstallation(inst) }
                                    .testTag("java_profile_${inst.id}"),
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
                                            fallbackId = LauncherInstanceIcons.DEFAULT_JAVA_ICON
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
                                            text = "${inst.version} • ${inst.modLoader.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selected) {
                                        StatusPill(text = "Active", containerColor = NeonEmerald, contentColor = OnEmerald)
                                    }
                                    IconButton(
                                        onClick = { editingProfile = inst },
                                        modifier = Modifier.testTag("edit_java_profile_${inst.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit installation", tint = AmberGold)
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

            item(key = "quick_settings_section") {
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
                                String.format(Locale.ROOT, "%.1f GB / %.1f GB", state.javaConfig.maxRamMib / 1024f, maxSafe / 1024f),
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonEmerald
                            )
                        }
                        Slider(
                            value = state.javaConfig.maxRamMib.toFloat(),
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
                            selected = state.javaConfig.resolution,
                            labelOf = { it },
                            onSelect = { res ->
                                onUpdateConfig { it.copy(resolution = res) }
                                onSaveConfig()
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Mod Loader", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(6.dp))
                        OptionChipRow(
                            options = ModLoader.entries,
                            selected = state.javaConfig.modLoader,
                            labelOf = { it.label },
                            onSelect = { loader ->
                                onUpdateConfig { it.copy(modLoader = loader) }
                                onSaveConfig()
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        state.activeAccount?.let { account ->
                            SettingToggleRow(
                                title = "Offline Mode",
                                description = "Active account: ${account.username} (${account.type.label}).",
                                checked = account.isOffline,
                                onCheckedChange = { checked -> onToggleOfflineMode(checked) },
                                testTag = "java_offline_switch"
                            )
                        } ?: TextButton(onClick = onOpenAccounts) {
                            Text("Add an account to configure offline mode")
                        }
                    }
                }
            }
        }
    }

    val mojangIds = remember(state.availableMojangVersions) {
        state.availableMojangVersions.map { it.id }.ifEmpty { listOf("1.19", "1.20.4", "1.21.4", "1.16.5", "1.8.9") }
    }

    if (showAddDialog) {
        JavaProfileDialog(
            title = "New Instance",
            confirmLabel = "Create",
            initialName = "",
            initialVersion = "1.19",
            initialLoader = ModLoader.VANILLA,
            initialIconId = LauncherInstanceIcons.DEFAULT_JAVA_ICON,
            suggestedVersions = mojangIds,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, version, loader, iconId ->
                showAddDialog = false
                onAddInstallation(name, version, loader, iconId)
            }
        )
    }

    editingProfile?.let { profile ->
        JavaProfileDialog(
            title = if (profile.isCustom) "Edit Installation" else "Edit Icon / Clone Profile",
            confirmLabel = "Save",
            initialName = profile.name,
            initialVersion = profile.version,
            initialLoader = profile.modLoader,
            initialIconId = profile.iconId,
            suggestedVersions = mojangIds,
            onDismiss = { editingProfile = null },
            onConfirm = { name, version, loader, iconId ->
                editingProfile = null
                onEditInstallation(profile, name, version, loader, iconId)
            }
        )
    }
}

/**
 * Real Compose Panel 3 ("JAVA ADVANCED") with runtime/renderer selectors,
 * SAF game directory picker, player name, live Cubiq probe, and Reset/Save actions.
 */
@Composable
fun JavaAdvancedScreen(
    state: LauncherUiState,
    autoExpandManualImportToken: Int = 0,
    onBack: () -> Unit,
    onOpenAccounts: () -> Unit,
    onUpdateConfig: ((JavaAdvancedConfig) -> JavaAdvancedConfig) -> Unit,
    onSaveConfig: () -> Unit,
    onResetConfig: () -> Unit,
    onReprobeEngine: () -> Unit,
    onOpenSetupRepair: () -> Unit,
    onImportManualJre: (Uri) -> Unit,
    onImportManualVersionFiles: (List<Uri>) -> Unit,
    onOpenGameRootDirectory: () -> Unit,
    onExportCrashLog: () -> Unit = {}
) {
    val context = LocalContext.current
    val cfg = state.javaConfig
    val maxSafe = state.deviceSpecs.maxSafeRamMib.coerceAtLeast(LauncherRepository.MIN_RAM_MIB * 2)
    val ramSteps = ((maxSafe - LauncherRepository.MIN_RAM_MIB) / LauncherRepository.RAM_STEP_MIB - 1).coerceAtLeast(0)
    var pickerError by remember { mutableStateOf<String?>(null) }
    var showManualImport by remember { mutableStateOf(autoExpandManualImportToken > 0) }
    var micPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var micPermissionMessage by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micPermissionGranted = granted
        if (granted) {
            micPermissionMessage = null
            onUpdateConfig { it.copy(micPermissionEnabled = true) }
        } else {
            micPermissionMessage = "Microphone permission denied. Voice-chat mods stay disabled; Java gameplay still works normally."
            onUpdateConfig { it.copy(micPermissionEnabled = false) }
        }
    }

    LaunchedEffect(autoExpandManualImportToken) {
        if (autoExpandManualImportToken > 0) {
            showManualImport = true
            listState.animateScrollToItem(index = 4)
        }
    }

    val gameDirPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            pickerError = null
            val resolved = runCatching {
                val docId = DocumentsContract.getTreeDocumentId(treeUri)
                if (docId.startsWith("primary:")) "/storage/emulated/0/" + docId.removePrefix("primary:")
                else treeUri.toString()
            }.getOrElse { treeUri.toString() }
            onUpdateConfig { it.copy(gameDirPath = resolved) }
        }
    }
    val jreZipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            pickerError = null
            onImportManualJre(uri)
        }
    }
    val versionFilesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            pickerError = null
            onImportManualVersionFiles(uris)
        }
    }

    StoneEmeraldPanel(
        modifier = Modifier
            .fillMaxSize()
            .testTag("java_advanced_screen"),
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
            IconButton(onClick = onBack, modifier = Modifier.testTag("java_adv_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StoneLight)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                GoldBlockTitle(text = "ADVANCED SETTINGS", fontSize = 17.sp)
                Text(
                    text = "Java Engine Configuration",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(48.dp))
        }
        StoneBorderStrip()

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "jvm_args_mem") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Active Profile",
                        style = MaterialTheme.typography.labelLarge,
                        color = StoneLight
                    )
                    ActiveAccountChip(
                        account = state.activeAccount,
                        customAvatarBitmap = state.activeAccount?.let { state.avatarBitmaps[it.id] },
                        onClick = onOpenAccounts,
                        compact = true
                    )
                }
                Surface(
                    color = Color(0xD8081E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        SectionHeader(title = "JVM ARGUMENTS & MEMORY", badge = "${cfg.maxRamMib} MiB")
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
                            Text("Minimum RAM", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                String.format(Locale.ROOT, "%.1f GB", cfg.minRamMib / 1024f),
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold
                            )
                        }
                        Slider(
                            value = cfg.minRamMib.toFloat().coerceAtMost(cfg.maxRamMib.toFloat()),
                            onValueChange = { raw ->
                                val snapped = (raw / LauncherRepository.RAM_STEP_MIB).roundToInt() * LauncherRepository.RAM_STEP_MIB
                                onUpdateConfig { it.copy(minRamMib = snapped) }
                            },
                            valueRange = LauncherRepository.MIN_RAM_MIB.toFloat()..cfg.maxRamMib.toFloat().coerceAtLeast(LauncherRepository.MIN_RAM_MIB.toFloat()),
                            colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold)
                        )
                        OutlinedTextField(
                            value = cfg.jvmArgs,
                            onValueChange = { v -> onUpdateConfig { it.copy(jvmArgs = v) } },
                            label = { Text("JVM Arguments") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("java_jvm_args_input")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = cfg.jvmArgs == LauncherRepository.DEFAULT_JVM_ARGS,
                                onClick = {
                                    onUpdateConfig {
                                        it.copy(
                                            jvmArgs = LauncherRepository.DEFAULT_JVM_ARGS,
                                            gcAlgorithm = GcAlgorithm.G1GC
                                        )
                                    }
                                },
                                label = { Text("Balanced", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonEmerald,
                                    selectedLabelColor = OnEmerald
                                )
                            )
                            val perfArgs = "-XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 -XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC"
                            FilterChip(
                                selected = cfg.jvmArgs == perfArgs,
                                onClick = {
                                    onUpdateConfig {
                                        it.copy(jvmArgs = perfArgs, gcAlgorithm = GcAlgorithm.G1GC)
                                    }
                                },
                                label = { Text("Aikar Flags", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonEmerald,
                                    selectedLabelColor = OnEmerald
                                )
                            )
                            val moddedArgs = "-XX:+UnlockExperimentalVMOptions -XX:+UseG1GC -XX:G1HeapRegionSize=8M -XX:G1ReservePercent=20 -XX:MaxGCPauseMillis=50"
                            FilterChip(
                                selected = cfg.jvmArgs == moddedArgs,
                                onClick = {
                                    onUpdateConfig {
                                        it.copy(jvmArgs = moddedArgs, gcAlgorithm = GcAlgorithm.G1GC)
                                    }
                                },
                                label = { Text("Modded", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonEmerald,
                                    selectedLabelColor = OnEmerald
                                )
                            )
                            val lowRamArgs = "-XX:+UseSerialGC -XX:MaxHeapFreeRatio=30 -XX:MinHeapFreeRatio=10"
                            FilterChip(
                                selected = cfg.maxRamMib == 1536 && cfg.jvmArgs == lowRamArgs,
                                onClick = {
                                    onUpdateConfig {
                                        it.copy(
                                            maxRamMib = 1536.coerceAtMost(maxSafe),
                                            minRamMib = 512.coerceAtMost(maxSafe),
                                            jvmArgs = lowRamArgs,
                                            gcAlgorithm = GcAlgorithm.G1GC
                                        )
                                    }
                                },
                                label = { Text("Low-RAM (1.5 GB)", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonEmerald,
                                    selectedLabelColor = OnEmerald
                                ),
                                modifier = Modifier.testTag("java_low_ram_preset_chip")
                            )
                            TextButton(onClick = { onUpdateConfig { it.copy(jvmArgs = LauncherRepository.DEFAULT_JVM_ARGS) } }) {
                                Text("RESET", color = AmberGold)
                            }
                        }
                    }
                }
            }

            item(key = "renderer_display_scale") {
                Surface(
                    color = Color(0xD8081E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        SectionHeader(
                            title = "RENDERER, DISPLAY & SCALE",
                            badge = "${cfg.resolutionScalePercent}%"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Renderer Backend", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(6.dp))
                        val selectedRenderer = CubiqRenderer.entries.firstOrNull { it.name == cfg.rendererName } ?: CubiqRenderer.GL4ES
                        OptionChipRow(
                            options = CubiqRenderer.entries,
                            selected = selectedRenderer,
                            labelOf = { it.label },
                            onSelect = { r -> onUpdateConfig { it.copy(rendererName = r.name) } }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Window Resolution", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(6.dp))
                        OptionChipRow(
                            options = LauncherCatalog.resolutions,
                            selected = if (cfg.resolution in LauncherCatalog.resolutions) cfg.resolution else "1280x720",
                            labelOf = { it },
                            onSelect = { res -> onUpdateConfig { it.copy(resolution = res) } }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val (rw, rh) = com.elderlauncher.core.engine.CubiqJvmCommandBuilder.resolveResolution(cfg.resolution)
                        val sw = (rw * (cfg.resolutionScalePercent / 100f)).toInt().coerceAtLeast(320)
                        val sh = (rh * (cfg.resolutionScalePercent / 100f)).toInt().coerceAtLeast(240)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Resolution Scale", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "${cfg.resolutionScalePercent}% (${sw}×${sh})",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonEmerald
                            )
                        }
                        Slider(
                            value = cfg.resolutionScalePercent.toFloat(),
                            onValueChange = { raw ->
                                val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(25, 100)
                                onUpdateConfig { it.copy(resolutionScalePercent = snapped) }
                            },
                            valueRange = 25f..100f,
                            steps = 14,
                            colors = SliderDefaults.colors(thumbColor = NeonEmerald, activeTrackColor = NeonEmerald),
                            modifier = Modifier.testTag("java_resolution_scale_slider")
                        )
                        Text("GL / Vulkan Driver Hint", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(6.dp))
                        OptionChipRow(
                            options = LauncherCatalog.glDriverHints,
                            selected = if (cfg.glDriverHint in LauncherCatalog.glDriverHints) cfg.glDriverHint else "Auto",
                            labelOf = { it },
                            onSelect = { hint -> onUpdateConfig { it.copy(glDriverHint = hint) } }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Screen Orientation", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(6.dp))
                        OptionChipRow(
                            options = LauncherCatalog.screenOrientations,
                            selected = if (cfg.screenOrientation in LauncherCatalog.screenOrientations) cfg.screenOrientation else "sensorLandscape",
                            labelOf = {
                                when (it) {
                                    "sensorLandscape" -> "Sensor Landscape"
                                    "landscape" -> "Landscape"
                                    "portrait" -> "Portrait"
                                    else -> it
                                }
                            },
                            onSelect = { orient -> onUpdateConfig { it.copy(screenOrientation = orient) } }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingToggleRow(
                            title = "Fullscreen Mode",
                            description = "Pass --fullscreen flag to Minecraft client window.",
                            checked = cfg.fullscreenMode,
                            onCheckedChange = { checked -> onUpdateConfig { it.copy(fullscreenMode = checked) } },
                            testTag = "java_fullscreen_toggle"
                        )
                        SettingToggleRow(
                            title = "Ignore Notch / Cutout",
                            description = "Expand game viewport into camera cutout edges on Android 9+.",
                            checked = cfg.ignoreNotchCutout,
                            onCheckedChange = { checked -> onUpdateConfig { it.copy(ignoreNotchCutout = checked) } },
                            testTag = "java_ignore_notch_toggle"
                        )
                        SettingToggleRow(
                            title = "Keep Screen On",
                            description = "Prevent device display timeout while playing or downloading.",
                            checked = cfg.keepScreenOn,
                            onCheckedChange = { checked -> onUpdateConfig { it.copy(keepScreenOn = checked) } },
                            testTag = "java_keep_screen_on_toggle"
                        )
                    }
                }
            }

            item(key = "runtime_dirs") {
                Surface(
                    color = Color(0xD8081E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        SectionHeader(title = "JAVA RUNTIME & DIRECTORIES")
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = cfg.javaExecPath,
                            onValueChange = { v -> onUpdateConfig { it.copy(javaExecPath = v) } },
                            label = { Text("Java Executable Path") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = cfg.gameDirPath,
                            onValueChange = { v -> onUpdateConfig { it.copy(gameDirPath = v) } },
                            label = { Text("Game Directory") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        try {
                                            pickerError = null
                                            gameDirPicker.launch(null)
                                        } catch (_: ActivityNotFoundException) {
                                            pickerError = "No folder picker app found on this device."
                                        } catch (_: SecurityException) {
                                            pickerError = "Folder access denied by system."
                                        }
                                    },
                                    modifier = Modifier.testTag("java_game_dir_picker_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FolderOpen,
                                        contentDescription = "Choose game directory",
                                        tint = NeonEmerald
                                    )
                                }
                            },
                            supportingText = pickerError?.let { msg ->
                                { Text(msg, color = MaterialTheme.colorScheme.error) }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("java_game_dir_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenGameRootDirectory)
                                .testTag("java_adv_open_root_dir_button"),
                            color = ForestSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = "Open game directory", tint = AmberGold, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "OPEN GAME DIRECTORY",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AmberGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Java Runtime", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(6.dp))
                        val runtimeChoices = remember(state.javaReadiness.installedRuntimes) {
                            (listOf("Auto-detect (Dynamic)") + state.javaReadiness.installedRuntimes).distinct()
                        }
                        OptionChipRow(
                            options = runtimeChoices,
                            selected = if (cfg.javaExecPath in runtimeChoices) cfg.javaExecPath else runtimeChoices.first(),
                            labelOf = { it },
                            onSelect = { rt -> onUpdateConfig { it.copy(javaExecPath = rt) } }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = cfg.playerName,
                            onValueChange = { v -> onUpdateConfig { it.copy(playerName = v.take(16)) } },
                            label = { Text("Offline / Profile Username") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("java_player_name_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("GC Algorithm", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(6.dp))
                        OptionChipRow(
                            options = GcAlgorithm.entries,
                            selected = cfg.gcAlgorithm,
                            labelOf = { it.label },
                            onSelect = { gc -> onUpdateConfig { it.copy(gcAlgorithm = gc) } }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingToggleRow(
                            title = "Isolate Game Dir per Instance",
                            description = "Store mods, saves, and configs inside instances/<active>/ to avoid conflicts.",
                            checked = cfg.isolateGameDirPerInstance,
                            onCheckedChange = { checked -> onUpdateConfig { it.copy(isolateGameDirPerInstance = checked) } },
                            testTag = "java_isolate_instance_toggle"
                        )
                    }
                }
            }

            item(key = "audio_voice_console_env") {
                Surface(
                    color = Color(0xD8081E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        SectionHeader(
                            title = "AUDIO, VOICE CHAT & CONSOLE",
                            badge = if (cfg.micPermissionEnabled && micPermissionGranted) "MIC ON" else "STANDARD"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (cfg.micPermissionEnabled && micPermissionGranted) Icons.Filled.Mic else Icons.Filled.MicOff,
                                contentDescription = "Microphone status",
                                tint = if (cfg.micPermissionEnabled && micPermissionGranted) NeonEmerald else StoneLight,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Microphone Access (Voice Chat)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(
                                text = when {
                                    micPermissionGranted && cfg.micPermissionEnabled -> "GRANTED"
                                    micPermissionGranted -> "READY"
                                    micPermissionMessage != null -> "DENIED"
                                    else -> "PERMISSION NEEDED"
                                },
                                containerColor = when {
                                    micPermissionGranted && cfg.micPermissionEnabled -> NeonEmerald
                                    micPermissionMessage != null -> Color(0xFF4D2323)
                                    else -> Color(0xFF283A33)
                                },
                                contentColor = when {
                                    micPermissionGranted && cfg.micPermissionEnabled -> OnEmerald
                                    micPermissionMessage != null -> Color(0xFFFFB2B2)
                                    else -> StoneLight
                                }
                            )
                        }
                        SettingToggleRow(
                            title = "Enable Microphone for Mods",
                            description = "Allows Simple Voice Chat & Plasmo Voice mods to access your mic (RECORD_AUDIO).",
                            checked = cfg.micPermissionEnabled && micPermissionGranted,
                            onCheckedChange = { wantEnable ->
                                if (!wantEnable) {
                                    micPermissionMessage = null
                                    onUpdateConfig { it.copy(micPermissionEnabled = false) }
                                } else {
                                    val alreadyGranted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (alreadyGranted) {
                                        micPermissionGranted = true
                                        micPermissionMessage = null
                                        onUpdateConfig { it.copy(micPermissionEnabled = true) }
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            testTag = "java_mic_permission_toggle"
                        )
                        micPermissionMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFF9E9E),
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingToggleRow(
                            title = "Open Console on Launch",
                            description = "Expand the live JVM log drawer automatically when launching.",
                            checked = cfg.showConsoleOnLaunch,
                            onCheckedChange = { checked -> onUpdateConfig { it.copy(showConsoleOnLaunch = checked) } },
                            testTag = "java_show_console_toggle"
                        )
                        SettingToggleRow(
                            title = "Verbose Launch Logging",
                            description = "Add -Delder.verbose=true and extra diagnostic lines.",
                            checked = cfg.verboseLogging,
                            onCheckedChange = { checked -> onUpdateConfig { it.copy(verboseLogging = checked) } },
                            testTag = "java_verbose_log_toggle"
                        )
                        SettingToggleRow(
                            title = "Verify Game Files Before Launch",
                            description = "Check SHA-1 / missing libraries before starting the JVM.",
                            checked = cfg.verifyFilesOnLaunch,
                            onCheckedChange = { checked -> onUpdateConfig { it.copy(verifyFilesOnLaunch = checked) } },
                            testTag = "java_verify_files_toggle"
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = cfg.customEnvVars,
                            onValueChange = { v -> onUpdateConfig { it.copy(customEnvVars = v) } },
                            label = { Text("Custom Environment Variables (KEY=VALUE)") },
                            placeholder = { Text("e.g. LIBGL_NOERROR=1\nMESA_DEBUG=silent") },
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth().testTag("java_custom_env_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onExportCrashLog)
                                .testTag("java_export_crash_log_button"),
                            color = ForestSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "Export crash or launch log", tint = AmberGold, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "EXPORT CRASH / LAUNCH LOG",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AmberGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            item(key = "optional_manual_import") {
                Surface(
                    color = Color(0xD8081E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showManualImport = !showManualImport }
                                .padding(vertical = 6.dp)
                                .testTag("toggle_manual_import_section"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                SectionHeader(title = "OPTIONAL OFFLINE / MANUAL IMPORT")
                                Text(
                                    text = "Not required — PLAY auto-downloads Mojang files & JRE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (showManualImport) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (showManualImport) "Collapse manual import" else "Expand manual import",
                                tint = NeonEmerald
                            )
                        }

                        AnimatedVisibility(visible = showManualImport) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = cfg.jreMirrorBaseUrl,
                                    onValueChange = { v -> onUpdateConfig { it.copy(jreMirrorBaseUrl = v.trim()) } },
                                    label = { Text("Custom JRE Mirror Base URL (HTTPS)") },
                                    placeholder = { Text("Optional: https://mirror.example.com/jre") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("java_jre_mirror_input")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    EmeraldPlayButton(
                                        text = if (state.manualImportActive) "WORKING…" else "IMPORT JRE (.ZIP)",
                                        leadingIcon = Icons.Filled.UploadFile,
                                        enabled = !state.manualImportActive,
                                        onClick = {
                                            runCatching {
                                                jreZipPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                                            }.onFailure {
                                                pickerError = "No file picker found on this device."
                                            }
                                        },
                                        modifier = Modifier.weight(1f).testTag("adv_import_jre_button"),
                                        height = 48.dp
                                    )
                                    EmeraldPlayButton(
                                        text = "IMPORT .JAR / .JSON",
                                        leadingIcon = Icons.Filled.UploadFile,
                                        enabled = !state.manualImportActive,
                                        onClick = {
                                            runCatching { versionFilesPicker.launch(arrayOf("*/*")) }
                                                .onFailure {
                                                    pickerError = "No file picker found on this device."
                                                }
                                        },
                                        modifier = Modifier.weight(1f).testTag("adv_import_game_files_button"),
                                        height = 48.dp
                                    )
                                }
                                if (state.manualImportActive) {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = NeonEmerald,
                                        trackColor = ForestSurface
                                    )
                                    Text(
                                        text = state.manualImportStatus ?: "Importing offline archive…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonEmerald,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "credits_about") {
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
                                title = "CREDITS & CUBIQ ENGINE",
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onReprobeEngine,
                                modifier = Modifier.testTag("java_reprobe_engine_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Re-probe Cubiq engine", tint = NeonEmerald)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        val cubiq = state.cubiqStatus
                        val vkLabel = cubiq.vulkanCapabilities?.versionString ?: if (cubiq.vulkanLibLoaded) "GLES fallback" else "Checking..."
                        val engineLabel = if (cubiq.pojavBridgeLoaded) "Cubiq Native: LOADED (${cubiq.primaryAbi} • VK $vkLabel)" else "Cubiq Native: Unavailable"
                        val jreLabel = if (state.javaReadiness.runtimeInstalled) {
                            "JRE Runtimes: ${state.javaReadiness.installedRuntimes.joinToString()}"
                        } else {
                            "JRE Runtimes: Auto-downloads when you tap PLAY"
                        }
                        CreditsBadgeCard(extraLine = "$engineLabel\n$jreLabel")
                        Spacer(modifier = Modifier.height(10.dp))
                        EmeraldPlayButton(
                            text = "RE-RUN SETUP / REPAIR",
                            leadingIcon = Icons.Filled.Refresh,
                            onClick = onOpenSetupRepair,
                            height = 48.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("java_rerun_setup_button")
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
                modifier = Modifier.weight(1f).testTag("java_reset_button")
            )
            EmeraldPlayButton(
                text = "SAVE & APPLY",
                onClick = onSaveConfig,
                modifier = Modifier.weight(1f).testTag("java_save_button"),
                height = 48.dp
            )
        }
    }
}

@Composable
private fun JavaProfileDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    initialVersion: String,
    initialLoader: ModLoader,
    initialIconId: String,
    suggestedVersions: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, ModLoader, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var version by remember { mutableStateOf(initialVersion) }
    var loader by remember { mutableStateOf(initialLoader) }
    var selectedIconId by remember { mutableStateOf(initialIconId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("java_profile_name_input")
                )
                OutlinedTextField(
                    value = version,
                    onValueChange = { version = it },
                    label = { Text("Version (Mojang Manifest)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("java_profile_version_input")
                )
                if (suggestedVersions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suggestedVersions.take(12).forEach { verId ->
                            FilterChip(
                                selected = version == verId,
                                onClick = { version = verId },
                                label = { Text(verId, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonEmerald,
                                    selectedLabelColor = OnEmerald
                                )
                            )
                        }
                    }
                }
                OptionChipRow(
                    options = ModLoader.entries,
                    selected = loader,
                    labelOf = { it.label },
                    onSelect = { loader = it }
                )
                InstanceIconPickerRow(
                    selectedIconId = selectedIconId,
                    onSelect = { selectedIconId = it }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, version, loader, selectedIconId) },
                modifier = Modifier.testTag("java_profile_confirm_button")
            ) {
                Text(confirmLabel, color = NeonEmerald)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
