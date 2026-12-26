package com.elderlauncher.ui.screens

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elderlauncher.data.model.AccountType
import com.elderlauncher.data.model.LauncherAccount
import com.elderlauncher.data.model.LauncherCatalog
import com.elderlauncher.data.model.ManagedFileItem
import com.elderlauncher.data.model.ProfileTab
import com.elderlauncher.data.model.SkinModel
import com.elderlauncher.ui.LauncherUiState
import com.elderlauncher.ui.components.AccountEditorDialog
import com.elderlauncher.ui.components.AccountHeadAvatar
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
 * Unified Profile screen combining:
 * - Profile Settings (active account hero, offline/online mode, head avatar picker/import,
 *   account switcher, add/edit/delete Offline & Online MSA accounts)
 * - Skins Studio (interactive 3D Steve/Alex stage, model/overlay/reset, custom PNG skins, presets)
 * - Capes Studio (back-facing 3D stage, custom PNG capes, built-in cape presets, Yggdrasil info)
 */
@Composable
fun ProfileScreen(
    state: LauncherUiState,
    initialTab: ProfileTab,
    onBack: () -> Unit,
    onOpenAccounts: () -> Unit,
    onSelectTab: (ProfileTab) -> Unit,
    onSelectAccount: (LauncherAccount) -> Unit,
    onSaveOfflineAccount: (existingId: String?, username: String, avatarPresetId: String, customAvatarPath: String?) -> Unit,
    onSaveOnlineAccount: (existingId: String?, username: String, uuid: String, accessToken: String, avatarPresetId: String, customAvatarPath: String?) -> Unit,
    onDeleteAccount: (LauncherAccount) -> Unit,
    onToggleOfflineMode: (Boolean) -> Unit,
    onSelectAvatarPreset: (String) -> Unit,
    onImportActiveAvatarUri: (Uri) -> Unit,
    onImportAvatarUri: (Uri, onImported: (String) -> Unit) -> Unit,
    onSelectPreset: (String) -> Unit,
    onSetSkinModel: (SkinModel) -> Unit,
    onResetSkin: (String) -> Unit,
    onSelectCustomSkin: (ManagedFileItem) -> Unit,
    onImportSkinUri: (Uri) -> Unit,
    onDeleteCustomSkin: (ManagedFileItem) -> Unit,
    onSelectCape: (String) -> Unit,
    onSelectCustomCape: (ManagedFileItem) -> Unit,
    onImportCapeUri: (Uri) -> Unit,
    onDeleteCustomCape: (ManagedFileItem) -> Unit,
    onPickerError: (String, String) -> Unit
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var targetAngle by remember { mutableFloatStateOf(if (initialTab == ProfileTab.CAPES) 180f else 0f) }
    var showOverlayLayer by remember { mutableStateOf(true) }
    var editingAccount by remember { mutableStateOf<LauncherAccount?>(null) }
    var editorMode by remember { mutableStateOf<AccountType?>(null) }

    LaunchedEffect(initialTab) {
        activeTab = initialTab
        if (initialTab == ProfileTab.CAPES) targetAngle = 180f
        else if (initialTab == ProfileTab.SKINS) targetAngle = 0f
    }

    val activeAccount = state.activeAccount
    val activePreset = LauncherCatalog.skinPresets.firstOrNull { it.id == state.selectedSkinPresetId }
        ?: LauncherCatalog.skinPresets.first()
    val activeCapePreset = LauncherCatalog.capePresets.firstOrNull { it.id == state.selectedCapeId }
        ?: LauncherCatalog.capePresets.first()

    val skinSummary = if (state.customSkinPath != null) "Custom PNG" else activePreset.name
    val capeSummary = if (state.customCapePath != null) "Custom PNG" else activeCapePreset.name

    fun switchTab(tab: ProfileTab) {
        activeTab = tab
        onSelectTab(tab)
        if (tab == ProfileTab.CAPES) targetAngle = 180f
        else if (tab == ProfileTab.SKINS) targetAngle = 0f
    }

    val activeAvatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportActiveAvatarUri(uri)
    }
    val skinPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportSkinUri(uri)
    }
    val capePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportCapeUri(uri)
    }

    if (activeAccount != null && (activeTab == ProfileTab.SKINS || activeTab == ProfileTab.CAPES)) {
        DressingRoomScreen(
            state = state,
            initialDrawerTab = activeTab,
            onBack = onBack,
            onOpenProfileTab = { switchTab(ProfileTab.PROFILE) },
            onSelectDrawerTab = { tab -> switchTab(tab) },
            onSetSkinModel = onSetSkinModel,
            onResetSkin = onResetSkin,
            onSelectPreset = onSelectPreset,
            onSelectCustomSkin = onSelectCustomSkin,
            onImportSkinClick = {
                try {
                    skinPicker.launch(arrayOf("image/png", "image/*"))
                } catch (_: ActivityNotFoundException) {
                    onPickerError("Picker missing", "No image picker app found.")
                } catch (e: SecurityException) {
                    onPickerError("Denied", e.localizedMessage ?: "Permission denied.")
                }
            },
            onDeleteCustomSkin = onDeleteCustomSkin,
            onSelectCape = onSelectCape,
            onSelectCustomCape = onSelectCustomCape,
            onImportCapeClick = {
                try {
                    capePicker.launch(arrayOf("image/png", "image/*"))
                } catch (_: ActivityNotFoundException) {
                    onPickerError("Picker missing", "No image picker app found.")
                } catch (e: SecurityException) {
                    onPickerError("Denied", e.localizedMessage ?: "Permission denied.")
                }
            },
            onDeleteCustomCape = onDeleteCustomCape
        )
        return
    }

    StoneEmeraldPanel(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen"),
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
            IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StoneLight)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                GoldBlockTitle(text = "PROFILE", fontSize = 18.sp)
                Text(
                    text = activeAccount?.let { "${it.username} • ${if (it.isOffline) "Offline" else "Online (MSA)"}" }
                        ?: "No account selected",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (activeAccount?.isOffline == true) NeonEmerald else AmberGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            activeAccount?.let {
                AccountHeadAvatar(
                    avatarPresetId = it.avatarPresetId,
                    customBitmap = state.avatarBitmaps[it.id],
                    size = 34.dp,
                    modifier = Modifier.padding(end = 10.dp)
                )
            }
        }
        StoneBorderStrip()

        // Unified 3-tab bar: PROFILE | SKINS | CAPES
        if (activeAccount != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ForestSurface.copy(alpha = 0.85f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProfileTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { switchTab(tab) }
                            .testTag("profile_tab_${tab.name.lowercase()}"),
                        color = if (selected) NeonEmerald else ForestBgDeep,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) Color(0xFF9EFFC9) else MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                                color = if (selected) OnEmerald else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (activeAccount == null) {
                item(key = "profile_no_account") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenAccounts)
                            .testTag("profile_add_account_empty"),
                        color = ForestBgDeep,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, NeonEmerald)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = NeonEmerald)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("No account added", style = MaterialTheme.typography.titleMedium, color = StoneLight)
                                Text(
                                    "Add or select an account to launch Java and manage your dressing room.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text("Add Account", color = NeonEmerald, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else when (activeTab) {
                ProfileTab.PROFILE -> {
                    item(key = "profile_hero") {
                        ActiveProfileHeroCard(
                            account = activeAccount,
                            customAvatarBitmap = state.avatarBitmaps[activeAccount.id],
                            onEdit = {
                                editingAccount = activeAccount
                                editorMode = activeAccount.type
                            },
                            onToggleOfflineMode = onToggleOfflineMode
                        )
                    }
                    item(key = "profile_cosmetics_summary") {
                        CosmeticsSummaryRow(
                            skinName = skinSummary,
                            modelLabel = if (state.selectedSkinModel == SkinModel.SLIM) "Slim (3px)" else "Classic (4px)",
                            capeName = capeSummary,
                            onOpenSkins = { switchTab(ProfileTab.SKINS) },
                            onOpenCapes = { switchTab(ProfileTab.CAPES) }
                        )
                    }
                    item(key = "profile_head_avatar_picker") {
                        HeadAvatarPickerCard(
                            activeAccount = activeAccount,
                            onSelectPreset = onSelectAvatarPreset,
                            onImportCustom = {
                                try {
                                    activeAvatarPicker.launch(arrayOf("image/*"))
                                } catch (_: ActivityNotFoundException) {
                                    onPickerError("Picker missing", "No image picker app found.")
                                } catch (e: SecurityException) {
                                    onPickerError("Denied", e.localizedMessage ?: "Permission denied.")
                                }
                            }
                        )
                    }
                    item(key = "profile_accounts_list") {
                        AccountsManagementCard(
                            accounts = state.accounts,
                            activeAccountId = state.activeAccountId,
                            avatarBitmaps = state.avatarBitmaps,
                            onSelectAccount = onSelectAccount,
                            onEditAccount = { account ->
                                editingAccount = account
                                editorMode = account.type
                            },
                            onDeleteAccount = onDeleteAccount,
                            onAddOffline = {
                                editingAccount = null
                                editorMode = AccountType.OFFLINE
                            },
                            onAddOnline = {
                                editingAccount = null
                                editorMode = AccountType.ONLINE
                            }
                        )
                    }
                }

                ProfileTab.SKINS -> {
                    item(key = "skins_hero_stage") {
                        CharacterStageSection(
                            state = state,
                            targetAngle = targetAngle,
                            showOverlayLayer = showOverlayLayer,
                            onTargetAngleChange = { targetAngle = it },
                            onToggleOverlay = { showOverlayLayer = !showOverlayLayer },
                            onSetSkinModel = onSetSkinModel,
                            onResetSkin = onResetSkin
                        )
                    }
                    item(key = "my_skins_gallery") {
                        MySkinsGalleryCard(
                            state = state,
                            onImportClick = {
                                try {
                                    skinPicker.launch(arrayOf("image/png", "image/*"))
                                } catch (_: ActivityNotFoundException) {
                                    onPickerError("Picker missing", "No image picker app found.")
                                } catch (e: SecurityException) {
                                    onPickerError("Denied", e.localizedMessage ?: "Permission denied.")
                                }
                            },
                            onSelectCustomSkin = { item ->
                                onSelectCustomSkin(item)
                                targetAngle = 0f
                            },
                            onDeleteCustomSkin = onDeleteCustomSkin
                        )
                    }
                    item(key = "presets_gallery") {
                        SkinPresetsGalleryCard(
                            state = state,
                            onSelectPreset = { id ->
                                onSelectPreset(id)
                                targetAngle = 0f
                            }
                        )
                    }
                }

                ProfileTab.CAPES -> {
                    item(key = "capes_hero_stage") {
                        CharacterStageSection(
                            state = state,
                            targetAngle = targetAngle,
                            showOverlayLayer = showOverlayLayer,
                            onTargetAngleChange = { targetAngle = it },
                            onToggleOverlay = { showOverlayLayer = !showOverlayLayer },
                            onSetSkinModel = onSetSkinModel,
                            onResetSkin = onResetSkin
                        )
                    }
                    item(key = "capes_gallery") {
                        CapesGalleryCard(
                            state = state,
                            capeBadge = capeSummary,
                            onImportClick = {
                                try {
                                    capePicker.launch(arrayOf("image/png", "image/*"))
                                } catch (_: ActivityNotFoundException) {
                                    onPickerError("Picker missing", "No image picker app found.")
                                } catch (e: SecurityException) {
                                    onPickerError("Denied", e.localizedMessage ?: "Permission denied.")
                                }
                            },
                            onSelectCustomCape = { item ->
                                onSelectCustomCape(item)
                                targetAngle = 180f
                            },
                            onDeleteCustomCape = onDeleteCustomCape,
                            onSelectCape = { id, isNone ->
                                onSelectCape(id)
                                targetAngle = if (isNone) 0f else 180f
                            }
                        )
                    }
                }
            }
        }
    }

    if (editorMode != null) {
        AccountEditorDialog(
            mode = editorMode!!,
            existing = editingAccount,
            initialCustomAvatarBitmap = editingAccount?.id?.let { state.avatarBitmaps[it] },
            onDismiss = {
                editingAccount = null
                editorMode = null
            },
            onSaveOffline = { username, presetId, customPath ->
                onSaveOfflineAccount(editingAccount?.id, username, presetId, customPath)
                editingAccount = null
                editorMode = null
            },
            onSaveOnline = { username, uuid, token, presetId, customPath ->
                onSaveOnlineAccount(editingAccount?.id, username, uuid, token, presetId, customPath)
                editingAccount = null
                editorMode = null
            },
            onImportAvatarUri = onImportAvatarUri,
            onPickerError = onPickerError
        )
    }
}

@Composable
private fun ActiveProfileHeroCard(
    account: LauncherAccount,
    customAvatarBitmap: android.graphics.Bitmap?,
    onEdit: () -> Unit,
    onToggleOfflineMode: (Boolean) -> Unit
) {
    StoneEmeraldPanel(showCornerGems = false) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AccountHeadAvatar(
                avatarPresetId = account.avatarPresetId,
                customBitmap = customAvatarBitmap,
                size = 62.dp
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = account.username,
                    style = MaterialTheme.typography.titleLarge,
                    color = StoneLight,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                StatusPill(
                    text = when {
                        account.isOffline -> "OFFLINE • LEGACY"
                        account.needsReauth -> "ONLINE MSA • RE-AUTH REQUIRED"
                        account.hasValidOnlineToken -> "ONLINE MSA • READY"
                        else -> "ONLINE MSA • TOKEN MISSING"
                    },
                    containerColor = if (account.isOffline) NeonEmerald else AmberGold,
                    contentColor = OnEmerald
                )
                Text(
                    text = "UUID: ${account.uuid.take(18)}…",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier
                    .background(ForestBgDeep, RoundedCornerShape(10.dp))
                    .testTag("profile_edit_active_button")
            ) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit active profile", tint = AmberGold)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SettingToggleRow(
            title = "Offline Mode",
            description = if (account.isOffline) "Launching offline with legacy UUID." else "Online (MSA) mode active.",
            checked = account.isOffline,
            onCheckedChange = onToggleOfflineMode,
            testTag = "profile_offline_switch"
        )
    }
}

@Composable
private fun CosmeticsSummaryRow(
    skinName: String,
    modelLabel: String,
    capeName: String,
    onOpenSkins: () -> Unit,
    onOpenCapes: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 68.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenSkins)
                .testTag("profile_shortcut_skins"),
            color = Color(0xE009261B),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Checkroom, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(26.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("SKIN", style = MaterialTheme.typography.labelSmall, color = NeonEmerald, fontWeight = FontWeight.Bold)
                    Text(skinName, style = MaterialTheme.typography.titleSmall, color = StoneLight, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(modelLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
        Surface(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 68.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenCapes)
                .testTag("profile_shortcut_capes"),
            color = Color(0xE009261B),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Shield, contentDescription = null, tint = AmberGold, modifier = Modifier.size(26.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("CAPE", style = MaterialTheme.typography.labelSmall, color = AmberGold, fontWeight = FontWeight.Bold)
                    Text(capeName, style = MaterialTheme.typography.titleSmall, color = StoneLight, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Tap to edit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun HeadAvatarPickerCard(
    activeAccount: LauncherAccount,
    onSelectPreset: (String) -> Unit,
    onImportCustom: () -> Unit
) {
    StoneEmeraldPanel(showCornerGems = false) {
        SectionHeader(
            title = "HEAD AVATAR",
            badge = if (activeAccount.customAvatarPath != null) "Custom" else {
                LauncherCatalog.avatarPresets.firstOrNull { it.id == activeAccount.avatarPresetId }?.name ?: "Steve"
            }
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "import_active_avatar") {
                Surface(
                    modifier = Modifier
                        .size(width = 78.dp, height = 82.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onImportCustom)
                        .testTag("profile_import_avatar_button"),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, NeonEmerald)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = "Import avatar PNG", tint = NeonEmerald, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Import", style = MaterialTheme.typography.labelSmall, color = NeonEmerald, fontWeight = FontWeight.Bold)
                    }
                }
            }
            items(LauncherCatalog.avatarPresets, key = { it.id }) { preset ->
                val selected = activeAccount.customAvatarPath == null && activeAccount.avatarPresetId == preset.id
                Surface(
                    modifier = Modifier
                        .size(width = 78.dp, height = 82.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectPreset(preset.id) }
                        .testTag("profile_avatar_${preset.id}"),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else ForestBgDeep,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, if (selected) NeonEmerald else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        AccountHeadAvatar(avatarPresetId = preset.id, size = 38.dp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) NeonEmerald else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountsManagementCard(
    accounts: List<LauncherAccount>,
    activeAccountId: String,
    avatarBitmaps: Map<String, android.graphics.Bitmap>,
    onSelectAccount: (LauncherAccount) -> Unit,
    onEditAccount: (LauncherAccount) -> Unit,
    onDeleteAccount: (LauncherAccount) -> Unit,
    onAddOffline: () -> Unit,
    onAddOnline: () -> Unit
) {
    StoneEmeraldPanel(showCornerGems = false) {
        SectionHeader(title = "ACCOUNTS", badge = "${accounts.size}")
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Each account keeps its own head avatar, skin, and cape.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        accounts.forEach { account ->
            val selected = account.id == activeAccountId
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelectAccount(account) }
                    .testTag("profile_account_row_${account.id}"),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else ForestBgDeep,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (selected) NeonEmerald else MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AccountHeadAvatar(
                        avatarPresetId = account.avatarPresetId,
                        customBitmap = avatarBitmaps[account.id],
                        size = 38.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account.username,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) NeonEmerald else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                account.isOffline -> "Offline • Legacy"
                                account.needsReauth -> "Online (MSA) • Re-auth required"
                                account.hasValidOnlineToken -> "Online (MSA) • Token saved"
                                else -> "Online (MSA) • No token"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (account.isOffline) MaterialTheme.colorScheme.onSurfaceVariant else AmberGold
                        )
                    }
                    if (selected) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = "Active account",
                            tint = NeonEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { onEditAccount(account) },
                        modifier = Modifier.testTag("profile_edit_account_${account.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit account", tint = AmberGold)
                    }
                    if (accounts.size > 1) {
                        IconButton(
                            onClick = { onDeleteAccount(account) },
                            modifier = Modifier.testTag("profile_delete_account_${account.id}")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete account", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAddOffline)
                    .testTag("profile_add_offline_button"),
                color = ForestBgDeep,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, NeonEmerald)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Offline", style = MaterialTheme.typography.labelLarge, color = NeonEmerald, fontWeight = FontWeight.Bold)
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAddOnline)
                    .testTag("profile_add_online_button"),
                color = ForestBgDeep,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, AmberGold)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Cloud, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Online (MSA)", style = MaterialTheme.typography.labelLarge, color = AmberGold, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
