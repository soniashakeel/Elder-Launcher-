package com.elderlauncher.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Rect
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elderlauncher.R
import com.elderlauncher.data.model.AccountType
import com.elderlauncher.data.model.LauncherAccount
import com.elderlauncher.data.model.LauncherCatalog
import com.elderlauncher.ui.theme.AmberGold
import com.elderlauncher.ui.theme.ForestBgDeep
import com.elderlauncher.ui.theme.ForestSurface
import com.elderlauncher.ui.theme.NeonEmerald
import com.elderlauncher.ui.theme.StoneLight

/**
 * Renders a crisp Minecraft head avatar:
 * 1. Custom imported bitmap if provided
 * 2. Real 8×8 head UV + hat overlay extracted from `assets/skins/` — verbatim upstream
 *    Cubiq-Launcher `steve.png` & `alex.png` plus the 8 preserved Elder Launcher skins
 * 3. Bundled `ic_steve_head` / `ic_alex_head` drawables as Steve/Alex fallback
 * 4. Original 8×8 pixel-art Canvas portraits for the 8 mob heads.
 */
@Composable
fun AccountHeadAvatar(
    avatarPresetId: String,
    customBitmap: Bitmap? = null,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val assetPath = remember(avatarPresetId) { skinAssetPathForAvatar(avatarPresetId) }
    val skinHeadBitmap = remember(assetPath) {
        assetPath?.let { extractHeadAvatarFromAsset(context, it) }
    }
    val clipShape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(clipShape)
            .background(ForestBgDeep),
        contentAlignment = Alignment.Center
    ) {
        when {
            customBitmap != null && !customBitmap.isRecycled -> {
                Image(
                    bitmap = customBitmap.asImageBitmap(),
                    contentDescription = "Custom account avatar",
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.size(size)
                )
            }
            skinHeadBitmap != null -> {
                Image(
                    bitmap = skinHeadBitmap.asImageBitmap(),
                    contentDescription = "${avatarPresetId.removePrefix("avatar_").replace('_', ' ')} head avatar",
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.size(size)
                )
            }
            avatarPresetId == "avatar_steve" -> {
                Image(
                    painter = painterResource(id = R.drawable.ic_steve_head),
                    contentDescription = "Steve head avatar",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(size)
                )
            }
            avatarPresetId == "avatar_alex" -> {
                Image(
                    painter = painterResource(id = R.drawable.ic_alex_head),
                    contentDescription = "Alex head avatar",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(size)
                )
            }
            else -> {
                MobHeadPixelCanvas(
                    presetId = avatarPresetId,
                    modifier = Modifier.size(size)
                )
            }
        }
    }
}

private fun skinAssetPathForAvatar(avatarPresetId: String): String? = when (avatarPresetId) {
    "avatar_steve" -> "skins/steve.png"
    "avatar_alex" -> "skins/alex.png"
    "avatar_ari" -> "skins/ari.png"
    "avatar_efe" -> "skins/efe.png"
    "avatar_kai" -> "skins/kai.png"
    "avatar_makena" -> "skins/makena.png"
    "avatar_noor" -> "skins/noor.png"
    "avatar_sunny" -> "skins/sunny.png"
    "avatar_zuri" -> "skins/zuri.png"
    "avatar_elder_adventurer" -> "skins/elder_adventurer.png"
    else -> null
}

private val headAvatarAssetCache = android.util.LruCache<String, Bitmap>(24)

private fun extractHeadAvatarFromAsset(context: Context, assetPath: String): Bitmap? {
    headAvatarAssetCache.get(assetPath)?.takeUnless(Bitmap::isRecycled)?.let { return it }
    return runCatching {
        val skin = context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(
                stream,
                null,
                BitmapFactory.Options().apply { inScaled = false }
            )
        } ?: return@runCatching null
        val out = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(out)
        val dst = Rect(0, 0, 8, 8)
        val sx = skin.width / 64f
        val sy = if (skin.height == skin.width / 2) skin.height / 32f else skin.height / 64f
        // Base face UV (8,8,8,8)
        val faceSrc = Rect((8 * sx).toInt(), (8 * sy).toInt(), (16 * sx).toInt(), (16 * sy).toInt())
        canvas.drawBitmap(skin, faceSrc, dst, null)
        // Hat overlay UV (40,8,8,8)
        val hatSrc = Rect((40 * sx).toInt(), (8 * sy).toInt(), (48 * sx).toInt(), (16 * sy).toInt())
        canvas.drawBitmap(skin, hatSrc, dst, null)
        skin.recycle()
        headAvatarAssetCache.put(assetPath, out)
        out
    }.getOrNull()
}

@Composable
private fun MobHeadPixelCanvas(presetId: String, modifier: Modifier = Modifier) {
    val matrix = remember(presetId) { mobFaceMatrix(presetId) }
    Canvas(modifier = modifier) {
        val cellW = size.width / 8f
        val cellH = size.height / 8f
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                drawRect(
                    color = matrix[y][x],
                    topLeft = Offset(x * cellW, y * cellH),
                    size = Size(cellW + 0.5f, cellH + 0.5f)
                )
            }
        }
    }
}

private fun mobFaceMatrix(presetId: String): Array<Array<Color>> {
    fun build(rows: List<String>, palette: Map<Char, Color>, fallback: Color): Array<Array<Color>> =
        Array(8) { y ->
            val row = rows.getOrElse(y) { "" }
            Array(8) { x -> palette[row.getOrNull(x)] ?: fallback }
        }

    return when (presetId) {
        "avatar_creeper" -> build(
            listOf(
                "01203120",
                "12011203",
                "0XX22XX1",
                "2XX01XX0",
                "123XX012",
                "02XXXX21",
                "10XXXX02",
                "21X20X10"
            ),
            mapOf(
                '0' to Color(0xFF4BAA42),
                '1' to Color(0xFF5DC44F),
                '2' to Color(0xFF3E9436),
                '3' to Color(0xFF72D462),
                'X' to Color(0xFF101812)
            ),
            Color(0xFF4BAA42)
        )
        "avatar_zombie" -> build(
            listOf(
                "01020102",
                "12101210",
                "00110011",
                "02011020",
                "1XX00XX1",
                "00122100",
                "01000010",
                "20122102"
            ),
            mapOf(
                '0' to Color(0xFF4E7A44),
                '1' to Color(0xFF5A8A4E),
                '2' to Color(0xFF3F6636),
                'X' to Color(0xFF141E14)
            ),
            Color(0xFF4E7A44)
        )
        "avatar_skeleton" -> build(
            listOf(
                "01000100",
                "00100010",
                "10001001",
                "00010000",
                "0XX00XX0",
                "000XX000",
                "0XXXXXX0",
                "01000010"
            ),
            mapOf(
                '0' to Color(0xFFD2D2CC),
                '1' to Color(0xFFBDBDB6),
                'X' to Color(0xFF2B2B29)
            ),
            Color(0xFFD2D2CC)
        )
        "avatar_enderman" -> build(
            listOf(
                "01001000",
                "00010010",
                "10000001",
                "00000100",
                "PMP00PMP",
                "00010000",
                "01000010",
                "00100100"
            ),
            mapOf(
                '0' to Color(0xFF141418),
                '1' to Color(0xFF22222B),
                'P' to Color(0xFFCC4DFF),
                'M' to Color(0xFFF3B8FF)
            ),
            Color(0xFF141418)
        )
        "avatar_slime" -> build(
            listOf(
                "00000000",
                "01111110",
                "01222210",
                "01X22X10",
                "01222210",
                "0122X210",
                "01111110",
                "00000000"
            ),
            mapOf(
                '0' to Color(0xFF7BE06B),
                '1' to Color(0xFF5DC44E),
                '2' to Color(0xFF3E9C36),
                'X' to Color(0xFF1C3819)
            ),
            Color(0xFF5DC44E)
        )
        "avatar_piglin" -> build(
            listOf(
                "00111100",
                "02200220",
                "01211210",
                "0EW00WE0",
                "00SSSS00",
                "00SNSN00",
                "02SSSS20",
                "01222210"
            ),
            mapOf(
                '0' to Color(0xFFCE957A),
                '1' to Color(0xFFBA7C63),
                '2' to Color(0xFFE0AB90),
                'S' to Color(0xFFE6AC98),
                'N' to Color(0xFF5A3129),
                'E' to Color(0xFF1D1B1B),
                'W' to Color(0xFFFFFFFF)
            ),
            Color(0xFFCE957A)
        )
        "avatar_villager" -> build(
            listOf(
                "00000000",
                "01111110",
                "BBBBBBBB",
                "0WG00GW0",
                "000NN000",
                "000NM000",
                "010NN010",
                "00111100"
            ),
            mapOf(
                '0' to Color(0xFFBD8C6B),
                '1' to Color(0xFFA87757),
                'B' to Color(0xFF4A2E1C),
                'W' to Color(0xFFFFFFFF),
                'G' to Color(0xFF3CA84B),
                'N' to Color(0xFF8C5D41),
                'M' to Color(0xFF6B3F28)
            ),
            Color(0xFFBD8C6B)
        )
        else -> build( // avatar_wither_skeleton
            listOf(
                "01000100",
                "00101010",
                "10000001",
                "01010100",
                "0XX00XX0",
                "000XX000",
                "0XXXXXX0",
                "01000010"
            ),
            mapOf(
                '0' to Color(0xFF363638),
                '1' to Color(0xFF4A4A4F),
                'X' to Color(0xFF151517)
            ),
            Color(0xFF363638)
        )
    }
}

/**
 * Compact clickable account chip used in Home, Java, Bedrock, and Skins headers.
 */
@Composable
fun ActiveAccountChip(
    account: LauncherAccount?,
    customAvatarBitmap: Bitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("active_account_chip"),
        color = Color(0xD80A2118),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (account == null || account.isOffline) NeonEmerald.copy(alpha = 0.7f) else AmberGold
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (account == null) {
                Icon(Icons.Filled.Person, contentDescription = null, tint = NeonEmerald)
                Column(verticalArrangement = Arrangement.Center) {
                    Text("Add Account", style = MaterialTheme.typography.labelLarge, color = StoneLight, maxLines = 1)
                    Text(
                        "NO ACCOUNT SELECTED",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.4.sp),
                        color = NeonEmerald,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            } else {
                AccountHeadAvatar(
                    avatarPresetId = account.avatarPresetId,
                    customBitmap = customAvatarBitmap,
                    size = if (compact) 28.dp else 32.dp
                )
                Column(verticalArrangement = Arrangement.Center) {
                    Text(
                        text = account.username,
                        style = MaterialTheme.typography.labelLarge,
                        color = StoneLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            account.isOffline -> "OFFLINE"
                            account.needsReauth -> "SIGN IN"
                            account.hasValidOnlineToken -> "MSA READY"
                            else -> "MSA TOKEN"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.6.sp),
                        color = if (account.isOffline) NeonEmerald else AmberGold,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Account switcher + Offline/Online account creator & editor with built-in mob/Steve/Alex head presets
 * and optional custom avatar PNG import via zero-permission Android document picker.
 */
@Composable
fun AccountManagerDialog(
    accounts: List<LauncherAccount>,
    activeAccountId: String,
    avatarBitmaps: Map<String, Bitmap>,
    onDismiss: () -> Unit,
    onSelectAccount: (LauncherAccount) -> Unit,
    onSaveOfflineAccount: (existingId: String?, username: String, avatarPresetId: String, customAvatarPath: String?) -> Unit,
    onSaveOnlineAccount: (existingId: String?, username: String, uuid: String, accessToken: String, avatarPresetId: String, customAvatarPath: String?) -> Unit,
    onDeleteAccount: (LauncherAccount) -> Unit,
    onImportAvatarUri: (Uri, onImported: (String) -> Unit) -> Unit,
    onPickerError: (String, String) -> Unit
) {
    var editingAccount by remember { mutableStateOf<LauncherAccount?>(null) }
    var editorMode by remember { mutableStateOf<AccountType?>(null) }

    if (editorMode != null) {
        AccountEditorDialog(
            mode = editorMode!!,
            existing = editingAccount,
            initialCustomAvatarBitmap = editingAccount?.id?.let { avatarBitmaps[it] },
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
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Person, contentDescription = null, tint = NeonEmerald)
                Text("Accounts", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Switch between Offline and Online (MSA) profiles. Each account stores its own skin, cape, and head avatar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                accounts.forEach { account ->
                    val selected = account.id == activeAccountId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onSelectAccount(account)
                                onDismiss()
                            }
                            .testTag("account_row_${account.id}"),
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
                                size = 36.dp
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
                                onClick = {
                                    editingAccount = account
                                    editorMode = account.type
                                },
                                modifier = Modifier.testTag("edit_account_${account.id}")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit account", tint = AmberGold)
                            }
                            if (accounts.size > 1) {
                                IconButton(
                                    onClick = { onDeleteAccount(account) },
                                    modifier = Modifier.testTag("delete_account_${account.id}")
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete account",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                editingAccount = null
                                editorMode = AccountType.OFFLINE
                            }
                            .testTag("add_offline_account_button"),
                        color = ForestSurface,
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
                            Text("Offline", style = MaterialTheme.typography.labelLarge, color = NeonEmerald)
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                editingAccount = null
                                editorMode = AccountType.ONLINE
                            }
                            .testTag("add_online_account_button"),
                        color = ForestSurface,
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
                            Text("Online (MSA)", style = MaterialTheme.typography.labelLarge, color = AmberGold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("accounts_close_button")) {
                Text("Done", color = NeonEmerald)
            }
        }
    )
}

@Composable
internal fun AccountEditorDialog(
    mode: AccountType,
    existing: LauncherAccount?,
    initialCustomAvatarBitmap: Bitmap?,
    onDismiss: () -> Unit,
    onSaveOffline: (username: String, avatarPresetId: String, customAvatarPath: String?) -> Unit,
    onSaveOnline: (username: String, uuid: String, accessToken: String, avatarPresetId: String, customAvatarPath: String?) -> Unit,
    onImportAvatarUri: (Uri, onImported: (String) -> Unit) -> Unit,
    onPickerError: (String, String) -> Unit
) {
    var username by remember { mutableStateOf(existing?.username ?: "") }
    var uuid by remember { mutableStateOf(existing?.uuid ?: "") }
    var accessToken by remember { mutableStateOf(existing?.accessToken ?: "") }
    var tokenVisible by remember { mutableStateOf(false) }
    var avatarPresetId by remember { mutableStateOf(existing?.avatarPresetId ?: "avatar_steve") }
    var customAvatarPath by remember { mutableStateOf(existing?.customAvatarPath) }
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
            val action = if (existing == null) "Add" else "Edit"
            Text("$action ${mode.label} Account", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it.take(24)
                        errorText = null
                    },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("account_username_input")
                )

                if (mode == AccountType.ONLINE) {
                    Surface(
                        color = Color(0x552E2208),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "Note: Direct Microsoft OAuth sign-in requires a registered Azure/MSA Client ID. Enter your Minecraft username, UUID, and MSA session token here to launch with --userType msa. Tokens are never logged.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StoneLight,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = uuid,
                        onValueChange = { uuid = it.trim().take(40) },
                        label = { Text("Minecraft UUID (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_uuid_input")
                    )
                    OutlinedTextField(
                        value = accessToken,
                        onValueChange = { accessToken = it.trim() },
                        label = { Text("MSA Access Token") },
                        singleLine = true,
                        visualTransformation = if (tokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { tokenVisible = !tokenVisible }) {
                                Icon(
                                    imageVector = if (tokenVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (tokenVisible) "Hide token" else "Show token",
                                    tint = StoneLight
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("account_token_input")
                    )
                }

                Text(
                    text = "Head Avatar Preset",
                    style = MaterialTheme.typography.labelLarge,
                    color = StoneLight
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(LauncherCatalog.avatarPresets, key = { it.id }) { preset ->
                        val selected = customAvatarPath == null && avatarPresetId == preset.id
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    avatarPresetId = preset.id
                                    customAvatarPath = null
                                }
                                .testTag("avatar_preset_${preset.id}"),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else ForestBgDeep,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.5.dp, if (selected) NeonEmerald else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AccountHeadAvatar(avatarPresetId = preset.id, size = 34.dp)
                                Spacer(modifier = Modifier.height(4.dp))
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (customAvatarPath != null) {
                        AccountHeadAvatar(
                            avatarPresetId = avatarPresetId,
                            customBitmap = initialCustomAvatarBitmap,
                            size = 32.dp
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                try {
                                    avatarPicker.launch(arrayOf("image/*"))
                                } catch (_: ActivityNotFoundException) {
                                    onPickerError("Picker missing", "No image picker app found.")
                                } catch (e: SecurityException) {
                                    onPickerError("Denied", e.localizedMessage ?: "Permission denied.")
                                }
                            }
                            .testTag("import_avatar_button"),
                        color = ForestSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (customAvatarPath != null) "Change Custom Avatar" else "Import Custom Avatar",
                                style = MaterialTheme.typography.labelMedium,
                                color = StoneLight
                            )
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
                    if (mode == AccountType.OFFLINE) {
                        onSaveOffline(clean, avatarPresetId, customAvatarPath)
                    } else {
                        onSaveOnline(clean, uuid.trim(), accessToken.trim(), avatarPresetId, customAvatarPath)
                    }
                },
                modifier = Modifier.testTag("account_save_button")
            ) {
                Text("Save", color = NeonEmerald)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
