package com.elderlauncher.ui.screens

import android.net.Uri
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elderlauncher.R
import com.elderlauncher.data.model.AccountType
import com.elderlauncher.data.model.LauncherCatalog
import com.elderlauncher.data.model.ProfileTab
import com.elderlauncher.ui.LauncherUiState
import com.elderlauncher.ui.components.AccountEditorDialog
import com.elderlauncher.ui.components.AccountHeadAvatar
import com.elderlauncher.ui.components.GoldBlockTitle
import com.elderlauncher.ui.components.MinecraftCharacterStage
import com.elderlauncher.ui.components.StoneEmeraldPanel
import com.elderlauncher.ui.components.loadBuiltInCapeThumbnailBitmap
import com.elderlauncher.ui.theme.AmberGold
import com.elderlauncher.ui.theme.ForestBgDeep
import com.elderlauncher.ui.theme.ForestCard
import com.elderlauncher.ui.theme.ForestSurface
import com.elderlauncher.ui.theme.NeonEmerald
import com.elderlauncher.ui.theme.StoneDark
import com.elderlauncher.ui.theme.StoneLight
import com.elderlauncher.ui.theme.StoneMid
import com.elderlauncher.ui.theme.StoneMortar
import com.elderlauncher.ui.theme.VineBright
import com.elderlauncher.ui.theme.VineDark
import kotlinx.coroutines.delay

/**
 * Elder Launcher Account Sign In screen:
 * - Top bar: beveled BACK button + ELDER LAUNCHER / ACCOUNT SIGN IN banner
 * - Upper framed 3D player stage over bright waterfall with hanging vines, 360° swipe rotation,
 *   zoom/spin controls, and compact SKINS / CAPES buttons opening the Dressing Room
 * - Lower login section with Option 1 (Microsoft Account) and Option 2 (Local / Offline Account)
 *   cards opening the existing AccountEditorDialog (preserving username + all avatar presets)
 * - Compact Saved Profiles switcher + Help / Terms dialogs + attribution footer
 */
@Composable
fun AccountSignInScreen(
    state: LauncherUiState,
    onBack: () -> Unit,
    onOpenDressingRoom: (ProfileTab) -> Unit,
    onOpenSavedProfiles: () -> Unit,
    onSaveOfflineAccount: (existingId: String?, username: String, avatarPresetId: String, customAvatarPath: String?) -> Unit,
    onSaveOnlineAccount: (existingId: String?, username: String, uuid: String, accessToken: String, avatarPresetId: String, customAvatarPath: String?) -> Unit,
    onImportAvatarUri: (Uri, onImported: (String) -> Unit) -> Unit,
    onPickerError: (String, String) -> Unit
) {
    val activeSkinPreset = remember(state.selectedSkinPresetId) {
        LauncherCatalog.skinPresets.firstOrNull { it.id == state.selectedSkinPresetId }
            ?: LauncherCatalog.skinPresets.first()
    }
    val activeCapePreset = remember(state.selectedCapeId) {
        LauncherCatalog.capePresets.firstOrNull { it.id == state.selectedCapeId }
            ?: LauncherCatalog.capePresets.first()
    }
    val activeAccount = state.activeAccount

    // Start angled slightly toward back/3-quarter view so the equipped cape is showcased immediately
    var targetAngle by remember { mutableFloatStateOf(152f) }
    var zoomedIn by remember { mutableStateOf(false) }
    var autoSpin by remember { mutableStateOf(false) }

    var editorMode by remember { mutableStateOf<AccountType?>(null) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(autoSpin) {
        while (autoSpin) {
            targetAngle = (targetAngle + 2.4f) % 360f
            delay(16L)
        }
    }

    val animatedAngle by animateFloatAsState(
        targetValue = targetAngle,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
        label = "signin_char_angle"
    )
    val animatedZoom by animateFloatAsState(
        targetValue = if (zoomedIn) 1.24f else 0.96f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "signin_char_zoom"
    )

    val context = LocalContext.current
    val capeThumb = remember(activeCapePreset.id) {
        if (activeCapePreset.isNone) {
            loadBuiltInCapeThumbnailBitmap(context, "cape_emerald")?.asImageBitmap()
        } else {
            loadBuiltInCapeThumbnailBitmap(context, activeCapePreset.id)?.asImageBitmap()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-screen waterfall backdrop
        Image(
            painter = painterResource(id = R.drawable.bg_minecraft_waterfall),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x66061A12),
                            Color(0x44061A12),
                            Color(0xBB061811),
                            Color(0xE604120C)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // --- Top Header Bar ---
            SignInHeaderBar(onBack = onBack)

            // --- Upper Half: Framed 3D Player Viewport ---
            StoneEmeraldPanel(
                showCornerGems = true,
                showVineAccents = true,
                useWaterfallBackground = true,
                backdropScrimAlpha = 0.06f,
                contentPadding = 0.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(332.dp)
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { _, dragAmount ->
                                autoSpin = false
                                targetAngle = (targetAngle + dragAmount * 0.65f) % 360f
                            }
                        }
                ) {
                    // Decorative hanging pixel vines framing the upper corners of the viewport
                    HangingVineAccent(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 6.dp),
                        mirror = false
                    )
                    HangingVineAccent(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 6.dp),
                        mirror = true
                    )

                    // 3D character + grass/dirt block pedestal
                    MinecraftCharacterStage(
                        preset = activeSkinPreset,
                        customSkinBitmap = state.customSkinBitmap,
                        skinModel = state.selectedSkinModel,
                        capePreset = activeCapePreset,
                        customCapeBitmap = state.customCapeBitmap,
                        angleDegrees = animatedAngle,
                        showOverlayLayer = true,
                        zoomScale = animatedZoom,
                        showIndoorStageBackdrop = false,
                        showGrassTufts = true,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 6.dp, bottom = 58.dp)
                    )

                    // Curved 360° swipe arrows flanking the pedestal
                    SignInRotationArrowsOverlay(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 86.dp)
                            .fillMaxWidth(0.76f)
                            .height(54.dp)
                    )

                    // Right-side Zoom & Spin/Reset controls (48dp touch targets)
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 6.dp, bottom = 26.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ViewportStoneIconButton(
                            icon = if (zoomedIn) Icons.Filled.ZoomOut else Icons.Filled.ZoomIn,
                            contentDescription = if (zoomedIn) "Zoom out character" else "Zoom in character",
                            highlighted = zoomedIn,
                            testTag = "account_signin_zoom_button",
                            onClick = { zoomedIn = !zoomedIn }
                        )
                        ViewportStoneIconButton(
                            icon = Icons.AutoMirrored.Filled.RotateRight,
                            contentDescription = if (autoSpin) "Pause 360 rotation" else "Auto rotate 360 degrees",
                            highlighted = autoSpin,
                            testTag = "account_signin_rotate_button",
                            onClick = { autoSpin = !autoSpin }
                        )
                    }

                    // Bottom swipe hint + SKINS / CAPES buttons + caption
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color(0x99051710), Color(0xCC051710))
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = Color(0xAA0C1D15),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, StoneLight.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "← SWIPE TO ROTATE 360° →",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BeveledCosmeticButton(
                                label = "SKINS",
                                testTag = "account_signin_skins_button",
                                onClick = { onOpenDressingRoom(ProfileTab.SKINS) },
                                iconContent = {
                                    AccountHeadAvatar(
                                        avatarPresetId = activeAccount?.avatarPresetId ?: "avatar_steve",
                                        customBitmap = activeAccount?.id?.let { state.avatarBitmaps[it] },
                                        size = 24.dp
                                    )
                                }
                            )
                            BeveledCosmeticButton(
                                label = "CAPES",
                                testTag = "account_signin_capes_button",
                                onClick = { onOpenDressingRoom(ProfileTab.CAPES) },
                                iconContent = {
                                    if (capeThumb != null) {
                                        Image(
                                            bitmap = capeThumb,
                                            contentDescription = "Equipped cape preview",
                                            filterQuality = FilterQuality.None,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .size(width = 18.dp, height = 26.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .border(1.dp, AmberGold.copy(alpha = 0.7f), RoundedCornerShape(2.dp))
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 18.dp, height = 26.dp)
                                                .background(NeonEmerald, RoundedCornerShape(2.dp))
                                        )
                                    }
                                }
                            )
                        }

                        Text(
                            text = "Customize your avatar before entering",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD7E6DD),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // --- Lower Half: Account Login Cards ---
            StoneEmeraldPanel(
                showCornerGems = true,
                showVineAccents = true,
                backgroundColor = Color(0xEC0E261B),
                contentPadding = 12.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        GoldBlockTitle(
                            text = "LOGIN / CHOOSE ACCOUNT TYPE",
                            fontSize = 18.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Select an authentication method to continue",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD5E2D9),
                            textAlign = TextAlign.Center
                        )
                    }

                    // Option 1: Microsoft Account
                    LoginOptionCard(
                        tabLabel = "OPTION 1: MICROSOFT SIGN IN",
                        title = "MICROSOFT ACCOUNT",
                        subtitle = "Sign in with Xbox Live / Mojang Account",
                        badgeText = "Recommended for Multiplayer",
                        glowBorderColor = Color(0xFF43E3E8),
                        tabBorderColor = Color(0xFF6DD4DB),
                        pinColor = Color(0xFF67D8EB),
                        cardFillColor = Color(0xFF213D37),
                        testTag = "account_signin_microsoft_card",
                        onClick = { editorMode = AccountType.ONLINE },
                        leadingIcon = { MicrosoftFourPaneLogo(modifier = Modifier.size(44.dp)) }
                    )

                    // Option 2: Local / Offline Account
                    LoginOptionCard(
                        tabLabel = "OPTION 2: LOCAL ACCOUNT",
                        title = "LOCAL / OFFLINE ACCOUNT",
                        subtitle = "Play offline, LAN, or local custom profile",
                        badgeText = "Username required",
                        glowBorderColor = StoneLight.copy(alpha = 0.55f),
                        tabBorderColor = StoneLight.copy(alpha = 0.8f),
                        pinColor = Color(0xFFBDB8A4),
                        cardFillColor = Color(0xFF29382C),
                        testTag = "account_signin_offline_card",
                        onClick = { editorMode = AccountType.OFFLINE },
                        leadingIcon = { LocalAccountSteveKeyBadge() }
                    )

                    // Saved Profiles switcher (compact button)
                    if (state.accounts.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button, onClick = onOpenSavedProfiles)
                                .testTag("account_signin_saved_profiles_button"),
                            color = ForestSurface.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AccountHeadAvatar(
                                    avatarPresetId = activeAccount?.avatarPresetId ?: "avatar_steve",
                                    customBitmap = activeAccount?.id?.let { state.avatarBitmaps[it] },
                                    size = 28.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Saved Profiles (${state.accounts.size}) — Switch",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NeonEmerald,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (activeAccount != null) {
                                        Text(
                                            text = "Active: ${activeAccount.username} • ${activeAccount.type.label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFBFD4C7),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Filled.People,
                                    contentDescription = "Manage saved profiles",
                                    tint = NeonEmerald,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Footer links inside the lower stone panel
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(role = Role.Button) { showHelpDialog = true }
                                .padding(horizontal = 8.dp)
                                .testTag("account_signin_help_link"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Need help signing in?",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFDCE7DF)
                            )
                        }
                        Text("•", color = Color(0xFF8CA396), style = MaterialTheme.typography.bodySmall)
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(role = Role.Button) { showTermsDialog = true }
                                .padding(horizontal = 8.dp)
                                .testTag("account_signin_terms_link"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Terms & Support",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFDCE7DF)
                            )
                        }
                    }
                }
            }

            // --- Credits Footer ---
            SignInCreditsFooter()
        }
    }

    // Account Editor Dialog (creates new Online or Offline account using the existing full dialog)
    editorMode?.let { mode ->
        AccountEditorDialog(
            mode = mode,
            existing = null,
            initialCustomAvatarBitmap = null,
            onDismiss = { editorMode = null },
            onSaveOffline = { username, presetId, customPath ->
                onSaveOfflineAccount(null, username, presetId, customPath)
                editorMode = null
            },
            onSaveOnline = { username, uuid, token, presetId, customPath ->
                onSaveOnlineAccount(null, username, uuid, token, presetId, customPath)
                editorMode = null
            },
            onImportAvatarUri = onImportAvatarUri,
            onPickerError = onPickerError
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Signing In Help", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Microsoft Account (Online): Direct Xbox Live / Microsoft OAuth requires a registered Azure/MSA Client ID in the release build. For now, you can enter your Minecraft username, UUID, and MSA session token to launch with --userType msa. Tokens are never logged.\n\nLocal / Offline Account: Pick any username (3+ characters), choose from all built-in head avatars or import a custom PNG, and play offline or on LAN.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text("Got it", color = NeonEmerald)
                }
            }
        )
    }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Terms, Attribution & Support", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Elder Launcher\nMade by Hamid • Made in Pakistan\n\nBased on Cubiq-Launcher (GPL-3.0). Bundled runtime components, skins (Steve & Alex), and capes from upstream Cubiq-Launcher remain verbatim under their original licenses.\n\nMinecraft is a trademark of Mojang Synergies AB. Elder Launcher is not affiliated with or endorsed by Mojang or Microsoft.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { showTermsDialog = false }) {
                    Text("Close", color = NeonEmerald)
                }
            }
        )
    }
}

@Composable
private fun SignInHeaderBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Beveled stone BACK button
        Surface(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(role = Role.Button, onClick = onBack)
                .testTag("account_signin_back_button"),
            color = Color(0xFF47574B),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(2.dp, StoneLight.copy(alpha = 0.85f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "BACK",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }

        // Framed ELDER LAUNCHER / ACCOUNT SIGN IN banner
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xEE183125), Color(0xF50E2118))
                    )
                )
                .border(2.dp, StoneLight.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GoldBlockTitle(
                    text = "ELDER LAUNCHER",
                    fontSize = 19.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "ACCOUNT SIGN IN",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp
                    ),
                    color = Color(0xFFEAF3EC),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // Subtle mossy emerald corner accents
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(7.dp)
                    .background(NeonEmerald.copy(alpha = 0.9f), RoundedCornerShape(1.dp))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(7.dp)
                    .background(NeonEmerald.copy(alpha = 0.9f), RoundedCornerShape(1.dp))
            )
        }
    }
}

@Composable
private fun ViewportStoneIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    highlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        color = if (highlighted) Color(0xDD1A5C43) else Color(0xCC2C3A32),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.5.dp, if (highlighted) NeonEmerald else StoneLight.copy(alpha = 0.75f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (highlighted) NeonEmerald else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun BeveledCosmeticButton(
    label: String,
    testTag: String,
    onClick: () -> Unit,
    iconContent: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        color = Color(0xFF4F5D51),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(2.dp, StoneLight.copy(alpha = 0.9f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Emerald diamond stud left
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(NeonEmerald, RoundedCornerShape(1.dp))
            )
            iconContent()
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = Color.White
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(NeonEmerald, RoundedCornerShape(1.dp))
            )
        }
    }
}

@Composable
private fun LoginOptionCard(
    tabLabel: String,
    title: String,
    subtitle: String,
    badgeText: String,
    glowBorderColor: Color,
    tabBorderColor: Color,
    pinColor: Color,
    cardFillColor: Color,
    testTag: String,
    onClick: () -> Unit,
    leadingIcon: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
    ) {
        // Outer glow + stone-bevel card body
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 88.dp)
                .shadow(elevation = 6.dp, shape = RoundedCornerShape(8.dp), ambientColor = glowBorderColor, spotColor = glowBorderColor)
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .testTag(testTag),
            color = cardFillColor,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(2.dp, glowBorderColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(2.dp, StoneDark.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        leadingIcon()
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD6E3DA),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Surface(
                            color = Color(0x99121E18),
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, StoneLight.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = Color(0xFFE5EFE8),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Corner studs matching the stone card asset kit
                CornerPin(color = pinColor, modifier = Modifier.align(Alignment.TopStart).offset(x = (-10).dp, y = (-10).dp))
                CornerPin(color = pinColor, modifier = Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-10).dp))
                CornerPin(color = pinColor, modifier = Modifier.align(Alignment.BottomStart).offset(x = (-10).dp, y = 10.dp))
                CornerPin(color = pinColor, modifier = Modifier.align(Alignment.BottomEnd).offset(x = 10.dp, y = 10.dp))
            }
        }

        // Floating option tab overlapping top border
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-10).dp),
            color = Color(0xFF3E4A42),
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(1.5.dp, tabBorderColor)
        ) {
            Text(
                text = tabLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    fontSize = 10.sp
                ),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun CornerPin(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(6.dp)
            .background(color, RoundedCornerShape(1.dp))
            .border(0.5.dp, StoneMortar, RoundedCornerShape(1.dp))
    )
}

@Composable
private fun MicrosoftFourPaneLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val gap = size.minDimension * 0.08f
        val pane = (size.minDimension - gap) / 2f
        drawRect(Color(0xFFF25022), Offset(0f, 0f), Size(pane, pane))
        drawRect(Color(0xFF7FBA00), Offset(pane + gap, 0f), Size(pane, pane))
        drawRect(Color(0xFF00A4EF), Offset(0f, pane + gap), Size(pane, pane))
        drawRect(Color(0xFFFFB900), Offset(pane + gap, pane + gap), Size(pane, pane))
    }
}

@Composable
private fun LocalAccountSteveKeyBadge() {
    Box(modifier = Modifier.size(48.dp)) {
        AccountHeadAvatar(
            avatarPresetId = "avatar_steve",
            size = 40.dp,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .border(1.5.dp, StoneLight.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(22.dp)
                .background(Color(0xFF2B3530), CircleShape)
                .border(1.5.dp, StoneLight, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Key,
                contentDescription = "Local key icon",
                tint = Color(0xFFE0E5E2),
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun HangingVineAccent(modifier: Modifier = Modifier, mirror: Boolean) {
    Canvas(modifier = modifier.size(width = 64.dp, height = 92.dp)) {
        val block = 6.dp.toPx()
        val pattern = listOf(
            0 to 0, 1 to 0, 2 to 0, 4 to 0, 5 to 0, 6 to 0, 7 to 0,
            0 to 1, 2 to 1, 3 to 1, 5 to 1, 6 to 1, 8 to 1,
            0 to 2, 1 to 2, 3 to 2, 5 to 2, 7 to 2,
            0 to 3, 2 to 3, 5 to 3, 6 to 3,
            1 to 4, 2 to 4, 5 to 4, 7 to 4,
            1 to 5, 5 to 5, 6 to 5,
            2 to 6, 6 to 6,
            2 to 7, 5 to 7,
            2 to 8, 6 to 8,
            3 to 9, 6 to 9,
            6 to 10, 6 to 11
        )
        pattern.forEachIndexed { idx, (gx, gy) ->
            val x = if (mirror) size.width - (gx + 1) * block else gx * block
            val y = gy * block
            if (x >= 0f && x + block <= size.width && y + block <= size.height) {
                drawRect(
                    color = if (idx % 3 == 0) VineBright else VineDark,
                    topLeft = Offset(x, y),
                    size = Size(block - 0.5f, block - 0.5f)
                )
            }
        }
    }
}

@Composable
private fun SignInRotationArrowsOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val midY = size.height * 0.52f
        val leftX = size.width * 0.04f
        val rightX = size.width * 0.96f
        val curveLeft = Path().apply {
            moveTo(size.width * 0.24f, size.height * 0.05f)
            quadraticTo(leftX - 8f, midY, size.width * 0.26f, size.height * 0.92f)
        }
        val curveRight = Path().apply {
            moveTo(size.width * 0.76f, size.height * 0.05f)
            quadraticTo(rightX + 8f, midY, size.width * 0.74f, size.height * 0.92f)
        }
        val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        drawPath(curveLeft, color = Color(0x88000000), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round))
        drawPath(curveRight, color = Color(0x88000000), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round))
        drawPath(curveLeft, color = Color(0xE6EAEFE9), style = stroke)
        drawPath(curveRight, color = Color(0xE6EAEFE9), style = stroke)

        // Arrowheads pointing around the pedestal
        val arrowLen = 8.dp.toPx()
        val leftHead = Path().apply {
            moveTo(size.width * 0.26f, size.height * 0.92f)
            lineTo(size.width * 0.26f - arrowLen, size.height * 0.92f - arrowLen * 0.35f)
            lineTo(size.width * 0.26f - arrowLen * 0.2f, size.height * 0.92f - arrowLen * 1.1f)
            close()
        }
        val rightHead = Path().apply {
            moveTo(size.width * 0.74f, size.height * 0.92f)
            lineTo(size.width * 0.74f + arrowLen, size.height * 0.92f - arrowLen * 0.35f)
            lineTo(size.width * 0.74f + arrowLen * 0.2f, size.height * 0.92f - arrowLen * 1.1f)
            close()
        }
        drawPath(leftHead, color = Color(0xF0EAEFE9))
        drawPath(rightHead, color = Color(0xF0EAEFE9))
    }
}

@Composable
private fun SignInCreditsFooter() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Made by Hamid • Made in Pakistan ",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFDCE7DF)
        )
        Image(
            painter = painterResource(id = R.drawable.ic_pakistan_flag),
            contentDescription = "Pakistan flag",
            modifier = Modifier
                .size(width = 16.dp, height = 11.dp)
                .clip(RoundedCornerShape(2.dp)),
            contentScale = ContentScale.Crop
        )
        Text(
            text = " • Based on Cubiq Launcher",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFDCE7DF)
        )
    }
}
