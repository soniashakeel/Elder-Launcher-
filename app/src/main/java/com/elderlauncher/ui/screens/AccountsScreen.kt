package com.elderlauncher.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elderlauncher.data.model.LauncherAccount
import com.elderlauncher.data.model.LauncherCatalog
import com.elderlauncher.data.model.SkinModel
import com.elderlauncher.ui.LauncherUiState
import com.elderlauncher.ui.components.AccountHeadAvatar
import com.elderlauncher.ui.components.EmeraldPlayButton
import com.elderlauncher.ui.components.GoldBlockTitle
import com.elderlauncher.ui.components.StoneEmeraldPanel
import com.elderlauncher.ui.components.buildFrontCharacterThumbnailBitmap
import com.elderlauncher.ui.components.loadBuiltInCapeThumbnailBitmap
import com.elderlauncher.ui.components.loadPresetSkinBitmap
import com.elderlauncher.ui.theme.AmberGold
import com.elderlauncher.ui.theme.ForestBgDeep
import com.elderlauncher.ui.theme.ForestSurface
import com.elderlauncher.ui.theme.NeonEmerald
import com.elderlauncher.ui.theme.OnEmerald
import com.elderlauncher.ui.theme.StoneDark
import com.elderlauncher.ui.theme.StoneLight
import com.elderlauncher.ui.theme.StoneMortar

/**
 * Dedicated Elder Launcher Accounts Management screen matching the attached mossy stone-brick
 * reference design:
 * - Top bar: BACK | ACCOUNTS (MANAGE YOUR PROFILES) | Settings Gear | + Add Account
 * - Stone-brick wall body with beveled profile cards, active emerald glow/dot/star, and pencil edit
 * - Pencil edit dialog changes username, avatar, skin (plus Classic/Slim model), and cape
 * - Bottom emerald SELECT ACCOUNT button confirming the selected profile
 */
@Composable
fun AccountsScreen(
    state: LauncherUiState,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddAccount: () -> Unit,
    onSelectAccount: (LauncherAccount) -> Unit,
    onSaveEditedAccount: (
        accountId: String,
        username: String,
        avatarPresetId: String,
        customAvatarPath: String?,
        skinPresetId: String,
        skinModel: SkinModel,
        capePresetId: String
    ) -> Unit,
    onDeleteAccount: (LauncherAccount) -> Unit,
    onImportAvatarUri: (Uri, onImported: (String) -> Unit) -> Unit,
    onPickerError: (String, String) -> Unit
) {
    val accounts = state.accounts
    var pendingSelectedId by remember(state.activeAccountId, accounts.size) {
        mutableStateOf(
            state.activeAccountId.takeIf { id -> accounts.any { it.id == id } }
                ?: accounts.firstOrNull()?.id.orEmpty()
        )
    }
    var editingAccount by remember { mutableStateOf<LauncherAccount?>(null) }

    StoneEmeraldPanel(
        modifier = Modifier
            .fillMaxSize()
            .testTag("accounts_screen"),
        showCornerGems = true,
        showVineAccents = true,
        useWaterfallBackground = true,
        backdropScrimAlpha = 0.35f,
        contentPadding = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // --- Top Header Bar: <- BACK | ACCOUNTS | Gear | + ---
            AccountsHeaderBar(
                onBack = onBack,
                onOpenSettings = onOpenSettings,
                onAddAccount = onAddAccount
            )

            // --- Stone-Brick Wall Body ---
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                MossyBrickWallBackdrop(modifier = Modifier.fillMaxSize())

                if (accounts.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "No Accounts Added Yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = StoneLight,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap + or the button below to sign in with Microsoft or create a Local / Offline account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD6E2DA),
                            textAlign = TextAlign.Center
                        )
                        EmeraldPlayButton(
                            text = "ADD ACCOUNT",
                            onClick = onAddAccount,
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .testTag("accounts_empty_add_button")
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(items = accounts, key = { it.id }) { account ->
                            val isActive = account.id == state.activeAccountId
                            val isSelected = account.id == pendingSelectedId
                            AccountProfileStoneCard(
                                account = account,
                                customAvatarBitmap = state.avatarBitmaps[account.id],
                                isActive = isActive,
                                isSelected = isSelected,
                                onClick = { pendingSelectedId = account.id },
                                onEdit = { editingAccount = account }
                            )
                        }
                    }
                }
            }

            // --- Bottom Stone Trim + SELECT ACCOUNT Button ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xF0253028))
                    .border(1.dp, StoneLight.copy(alpha = 0.45f))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                EmeraldPlayButton(
                    text = "SELECT ACCOUNT",
                    enabled = accounts.any { it.id == pendingSelectedId },
                    height = 52.dp,
                    onClick = {
                        val chosen = accounts.firstOrNull { it.id == pendingSelectedId } ?: return@EmeraldPlayButton
                        onSelectAccount(chosen)
                        onBack()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("accounts_select_button")
                )
            }
        }
    }

    editingAccount?.let { account ->
        AccountProfileEditDialog(
            account = account,
            initialAvatarBitmap = state.avatarBitmaps[account.id],
            canDelete = accounts.size > 1,
            onDismiss = { editingAccount = null },
            onSave = { username, avatarPresetId, customAvatarPath, skinPresetId, skinModel, capePresetId ->
                onSaveEditedAccount(
                    account.id,
                    username,
                    avatarPresetId,
                    customAvatarPath,
                    skinPresetId,
                    skinModel,
                    capePresetId
                )
                editingAccount = null
            },
            onDelete = {
                onDeleteAccount(account)
                editingAccount = null
            },
            onImportAvatarUri = onImportAvatarUri,
            onPickerError = onPickerError
        )
    }
}

@Composable
private fun AccountsHeaderBar(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddAccount: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF53B4736), Color(0xF02E382B))
                )
            )
            .border(1.dp, StoneLight.copy(alpha = 0.45f))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Beveled stone BACK button
        Surface(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(role = Role.Button, onClick = onBack)
                .testTag("accounts_back_button"),
            color = Color(0xFFBEB7A4),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(2.dp, Color(0xFF6B6556))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color(0xFF282620),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "BACK",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF282620)
                )
            }
        }

        // Centered Title
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GoldBlockTitle(text = "ACCOUNTS", fontSize = 21.sp, textAlign = TextAlign.Center)
            Text(
                text = "MANAGE YOUR PROFILES",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.9.sp,
                    fontSize = 10.sp
                ),
                color = Color(0xFFE3ECE5),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Settings gear icon (left of +)
        Surface(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(role = Role.Button, onClick = onOpenSettings)
                .testTag("accounts_settings_button"),
            color = Color(0xFFBEB7A4),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(2.dp, Color(0xFF6B6556))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Account settings",
                    tint = Color(0xFF2A2821),
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // + Add Account button
        Surface(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(role = Role.Button, onClick = onAddAccount)
                .testTag("accounts_add_button"),
            color = Color(0xFFBEB7A4),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(2.dp, Color(0xFF6B6556))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add account",
                    tint = Color(0xFF2A2821),
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun AccountProfileStoneCard(
    account: LauncherAccount,
    customAvatarBitmap: android.graphics.Bitmap?,
    isActive: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit
) {
    val borderColor = when {
        account.needsReauth -> AmberGold
        isSelected -> NeonEmerald
        isActive -> NeonEmerald.copy(alpha = 0.72f)
        else -> Color(0xFF696253)
    }
    val glowColor = when {
        account.needsReauth -> AmberGold
        isSelected || isActive -> NeonEmerald
        else -> Color.Transparent
    }
    val cardBg = if (isSelected) Color(0xFFD0C9B5) else Color(0xFFC1BAA6)

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (isSelected) 10.dp else 3.dp,
                    shape = RoundedCornerShape(8.dp),
                    ambientColor = glowColor,
                    spotColor = glowColor
                )
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .testTag("account_card_${account.id}"),
            color = cardBg,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(if (isSelected) 3.dp else 2.dp, borderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, Color(0x66FFFFFF), RoundedCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Framed Avatar Head
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF47443B))
                        .border(2.dp, Color(0xFF7B7463), RoundedCornerShape(6.dp))
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AccountHeadAvatar(
                        avatarPresetId = account.avatarPresetId,
                        customBitmap = customAvatarBitmap,
                        size = 48.dp
                    )
                }

                // Name + Status
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = account.username.uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                            fontSize = 17.sp
                        ),
                        color = Color(0xFF23221D),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            account.needsReauth -> "Microsoft Account • Sign in again required"
                            account.isOffline -> if (isActive) "Local Account • Connected" else "Local Account"
                            else -> if (isActive) "Microsoft Account • Connected" else "Microsoft Account"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (account.needsReauth) Color(0xFF8A4B00) else Color(0xFF3E3B33),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (account.needsReauth) {
                        Text(
                            text = "RE-AUTH REQUIRED",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF8A4B00),
                            maxLines = 1
                        )
                    } else if (isActive) {
                        Text(
                            text = "Active Profile",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF145E3B),
                            maxLines = 1
                        )
                    }
                }

                // Active / re-auth indicator dot
                if (account.needsReauth || isActive || isSelected) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    account.needsReauth -> AmberGold
                                    isActive -> NeonEmerald
                                    else -> AmberGold
                                }
                            )
                            .border(1.5.dp, Color(0xFF182A20), CircleShape)
                    )
                }

                // Pencil (Edit) Button (48.dp min touch target)
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(role = Role.Button, onClick = onEdit)
                        .testTag("account_edit_button_${account.id}"),
                    color = Color(0xFFA9A28E),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(2.dp, Color(0xFF5D5749))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit ${account.username}",
                            tint = Color(0xFF2A2821),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Top-right star badge on active profile
        if (isActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = "Active profile star",
                    tint = NeonEmerald,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MossyBrickWallBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(color = Color(0xFF394235))
        val brickH = 34.dp.toPx()
        val brickW = 72.dp.toPx()
        val mortar = 3.dp.toPx()
        var row = 0
        var y = 0f
        while (y < size.height + brickH) {
            val offsetX = if (row % 2 == 1) -brickW * 0.5f else 0f
            var x = offsetX
            var col = 0
            while (x < size.width + brickW) {
                val hash = ((row * 31 + col * 17) and 7)
                val fill = when (hash) {
                    0 -> Color(0xFF424C3C)
                    1 -> Color(0xFF495443)
                    2 -> Color(0xFF3E4739)
                    3 -> Color(0xFF4E5946)
                    4 -> Color(0xFF3B4436)
                    5 -> Color(0xFF444F3D)
                    else -> Color(0xFF404A3A)
                }
                drawRect(
                    color = fill,
                    topLeft = Offset(x + mortar * 0.5f, y + mortar * 0.5f),
                    size = Size(brickW - mortar, brickH - mortar)
                )
                // Subtle moss flecks & bevel highlight
                drawRect(
                    color = Color(0x22FFFFFF),
                    topLeft = Offset(x + mortar * 0.5f, y + mortar * 0.5f),
                    size = Size(brickW - mortar, 2.dp.toPx())
                )
                if (hash == 2 || hash == 5) {
                    drawRect(
                        color = Color(0x4459793E),
                        topLeft = Offset(x + 8.dp.toPx(), y + brickH - 8.dp.toPx()),
                        size = Size(16.dp.toPx(), 4.dp.toPx())
                    )
                }
                x += brickW
                col++
            }
            y += brickH
            row++
        }
        // Subtle vignette to keep focus on cards
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0x33000000), Color.Transparent, Color(0x44000000))
            )
        )
    }
}

/**
 * Full account editor opened by the pencil button on each account card.
 * Allows editing username, avatar preset (or custom PNG), skin preset (+ Classic/Slim model), and cape.
 */
@Composable
private fun AccountProfileEditDialog(
    account: LauncherAccount,
    initialAvatarBitmap: android.graphics.Bitmap?,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        username: String,
        avatarPresetId: String,
        customAvatarPath: String?,
        skinPresetId: String,
        skinModel: SkinModel,
        capePresetId: String
    ) -> Unit,
    onDelete: () -> Unit,
    onImportAvatarUri: (Uri, onImported: (String) -> Unit) -> Unit,
    onPickerError: (String, String) -> Unit
) {
    val context = LocalContext.current
    var username by remember(account.id) { mutableStateOf(account.username) }
    var avatarPresetId by remember(account.id) { mutableStateOf(account.avatarPresetId) }
    var customAvatarPath by remember(account.id) { mutableStateOf(account.customAvatarPath) }
    var skinPresetId by remember(account.id) { mutableStateOf(account.skinPresetId) }
    var skinModel by remember(account.id) { mutableStateOf(account.skinModel) }
    var capePresetId by remember(account.id) { mutableStateOf(account.capePresetId) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportAvatarUri(uri) { savedPath ->
                customAvatarPath = savedPath
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Edit Profile", fontWeight = FontWeight.Bold)
                if (canDelete) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("edit_profile_delete_button")
                    ) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Delete account",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Username
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it.take(24)
                        errorText = null
                    },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_username_input")
                )

                // Avatar selection
                Text("Avatar Head", style = MaterialTheme.typography.labelLarge, color = StoneLight)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LauncherCatalog.avatarPresets, key = { it.id }) { preset ->
                        val selected = customAvatarPath == null && avatarPresetId == preset.id
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    avatarPresetId = preset.id
                                    customAvatarPath = null
                                }
                                .testTag("edit_avatar_${preset.id}"),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else ForestBgDeep,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.5.dp, if (selected) NeonEmerald else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AccountHeadAvatar(avatarPresetId = preset.id, size = 34.dp)
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) NeonEmerald else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Import Custom Avatar button
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            runCatching { avatarPicker.launch(arrayOf("image/*")) }
                                .onFailure { onPickerError("Picker missing", "No image picker app found.") }
                        },
                    color = ForestSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (customAvatarPath != null && initialAvatarBitmap != null) {
                            AccountHeadAvatar(avatarPresetId = avatarPresetId, customBitmap = initialAvatarBitmap, size = 24.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = if (customAvatarPath != null) "Change Custom Avatar" else "Import Custom Avatar",
                            style = MaterialTheme.typography.labelMedium,
                            color = StoneLight
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Skin preset + Classic/Slim toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Skin Preset", style = MaterialTheme.typography.labelLarge, color = StoneLight)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkinModel.entries.forEach { model ->
                            val selected = skinModel == model
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { skinModel = model }
                                    .testTag("edit_skin_model_${model.name.lowercase()}"),
                                color = if (selected) NeonEmerald else ForestBgDeep,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (selected) Color.White else MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = model.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) OnEmerald else StoneLight,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LauncherCatalog.skinPresets, key = { it.id }) { skin ->
                        val selected = skinPresetId == skin.id
                        val thumb = remember(skin.id, skin.model) {
                            val sheet = loadPresetSkinBitmap(context, skin)
                            buildFrontCharacterThumbnailBitmap(sheet, skin.model).asImageBitmap()
                        }
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    skinPresetId = skin.id
                                    skinModel = skin.model
                                }
                                .testTag("edit_skin_${skin.id}"),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else ForestBgDeep,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.5.dp, if (selected) NeonEmerald else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Image(
                                    bitmap = thumb,
                                    contentDescription = skin.name,
                                    filterQuality = FilterQuality.None,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(width = 34.dp, height = 44.dp)
                                )
                                Text(
                                    text = skin.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) NeonEmerald else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Cape preset
                Text("Cape", style = MaterialTheme.typography.labelLarge, color = StoneLight)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LauncherCatalog.capePresets, key = { it.id }) { cape ->
                        val selected = capePresetId == cape.id
                        val capeThumb = remember(cape.id) {
                            if (cape.isNone) null else loadBuiltInCapeThumbnailBitmap(context, cape.id)?.asImageBitmap()
                        }
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { capePresetId = cape.id }
                                .testTag("edit_cape_${cape.id}"),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else ForestBgDeep,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.5.dp, if (selected) AmberGold else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 28.dp, height = 40.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (cape.isNone) ForestSurface else Color(0xFF1A241E)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (capeThumb != null) {
                                        Image(
                                            bitmap = capeThumb,
                                            contentDescription = cape.name,
                                            filterQuality = FilterQuality.None,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text("None", style = MaterialTheme.typography.labelSmall, color = StoneLight)
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = cape.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) AmberGold else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                errorText?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clean = username.trim()
                    if (clean.length < 3) {
                        errorText = "Username must be at least 3 characters."
                        return@TextButton
                    }
                    onSave(clean, avatarPresetId, customAvatarPath, skinPresetId, skinModel, capePresetId)
                },
                modifier = Modifier.testTag("edit_profile_save_button")
            ) {
                Text("Save", color = NeonEmerald, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
