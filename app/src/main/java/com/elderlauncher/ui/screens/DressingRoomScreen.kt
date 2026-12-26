package com.elderlauncher.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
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
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elderlauncher.R
import com.elderlauncher.data.model.CapePreset
import com.elderlauncher.data.model.LauncherCatalog
import com.elderlauncher.data.model.ManagedFileItem
import com.elderlauncher.data.model.ProfileTab
import com.elderlauncher.data.model.SkinModel
import com.elderlauncher.data.model.SkinPreset
import com.elderlauncher.ui.LauncherUiState
import com.elderlauncher.ui.components.AccountHeadAvatar
import com.elderlauncher.ui.components.EmeraldPlayButton
import com.elderlauncher.ui.components.GoldBlockTitle
import com.elderlauncher.ui.components.MinecraftCharacterStage
import com.elderlauncher.ui.components.StoneBorderStrip
import com.elderlauncher.ui.components.StoneEmeraldPanel
import com.elderlauncher.ui.components.buildFrontCharacterThumbnailBitmap
import com.elderlauncher.ui.components.loadBuiltInCapeThumbnailBitmap
import com.elderlauncher.ui.components.loadPresetSkinBitmap
import com.elderlauncher.ui.theme.AmberGold
import com.elderlauncher.ui.theme.ForestBgDeep
import com.elderlauncher.ui.theme.ForestSurface
import com.elderlauncher.ui.theme.NeonEmerald
import com.elderlauncher.ui.theme.OnEmerald
import com.elderlauncher.ui.theme.StoneLight
import kotlinx.coroutines.delay

/**
 * Full-screen Dressing Room matching the Elder Launcher reference showcase:
 * - Mossy stone/emerald header bar: BACK | DRESSING ROOM (CUSTOMIZE YOUR CHARACTER) | PROFILE
 * - Full-screen sunlit indoor Minecraft stage with authentic 3D voxel Steve/Alex & cape preview
 * - Zoom, 360° turntable spin, curved pedestal rotation arrows, model & overlay toggles
 * - Collapsible bottom drawer slider (`↑ SLIDE TO OPEN SKINS & CAPES` / `↓ SLIDE TO CLOSE`)
 *   with beveled SKINS / CAPES tabs, preset cards, + UPLOAD slots, and EQUIP button.
 */
@Composable
fun DressingRoomScreen(
    state: LauncherUiState,
    initialDrawerTab: ProfileTab,
    onBack: () -> Unit,
    onOpenProfileTab: () -> Unit,
    onSelectDrawerTab: (ProfileTab) -> Unit,
    onSetSkinModel: (SkinModel) -> Unit,
    onResetSkin: (String) -> Unit,
    onSelectPreset: (String) -> Unit,
    onSelectCustomSkin: (ManagedFileItem) -> Unit,
    onImportSkinClick: () -> Unit,
    onDeleteCustomSkin: (ManagedFileItem) -> Unit,
    onSelectCape: (String) -> Unit,
    onSelectCustomCape: (ManagedFileItem) -> Unit,
    onImportCapeClick: () -> Unit,
    onDeleteCustomCape: (ManagedFileItem) -> Unit
) {
    var drawerExpanded by remember { mutableStateOf(false) }
    var drawerTab by remember(initialDrawerTab) {
        mutableStateOf(if (initialDrawerTab == ProfileTab.CAPES) ProfileTab.CAPES else ProfileTab.SKINS)
    }
    var targetAngle by remember(initialDrawerTab) {
        mutableFloatStateOf(if (initialDrawerTab == ProfileTab.CAPES) 180f else 18f)
    }
    var showOverlayLayer by remember { mutableStateOf(true) }
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var autoSpin by remember { mutableStateOf(false) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(initialDrawerTab) {
        if (initialDrawerTab == ProfileTab.CAPES) {
            drawerTab = ProfileTab.CAPES
            targetAngle = 180f
        } else if (initialDrawerTab == ProfileTab.SKINS) {
            drawerTab = ProfileTab.SKINS
            targetAngle = 18f
        }
    }

    LaunchedEffect(autoSpin) {
        while (autoSpin) {
            targetAngle = (targetAngle + 2.2f) % 360f
            delay(16L)
        }
    }

    val activePreset = LauncherCatalog.skinPresets.firstOrNull { it.id == state.selectedSkinPresetId }
        ?: LauncherCatalog.skinPresets.first()
    val activeCapePreset = LauncherCatalog.capePresets.firstOrNull { it.id == state.selectedCapeId }
        ?: LauncherCatalog.capePresets.first()

    val animatedAngle by animateFloatAsState(
        targetValue = targetAngle,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 280f),
        label = "dressing_room_angle"
    )
    val animatedZoom by animateFloatAsState(
        targetValue = zoomScale,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "dressing_room_zoom"
    )

    StoneEmeraldPanel(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dressing_room_screen"),
        showCornerGems = true,
        showVineAccents = true,
        contentPadding = 0.dp
    ) {
        // Top Header Bar (BACK | DRESSING ROOM | Profile Icon)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0E3B2B), Color(0xFF0A2B1F))
                    )
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onBack)
                    .testTag("profile_back_button"),
                color = Color(0xFFCFC8B0),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.5.dp, Color(0xFF6B634E))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color(0xFF282319),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "BACK",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF282319)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                GoldBlockTitle(text = "DRESSING ROOM", fontSize = 18.sp)
                Text(
                    text = "CUSTOMIZE YOUR CHARACTER",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.6.sp),
                    color = Color(0xFFE5DECA),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val activeAccount = state.activeAccount
            Surface(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenProfileTab)
                    .testTag("dressing_room_profile_button"),
                color = if (activeAccount != null) Color(0xFF0A2A1E) else Color(0xFFCFC8B0),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    width = 1.5.dp,
                    color = if (activeAccount != null) NeonEmerald.copy(alpha = 0.85f) else Color(0xFF6B634E)
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (activeAccount != null) {
                        AccountHeadAvatar(
                            avatarPresetId = activeAccount.avatarPresetId,
                            customBitmap = state.avatarBitmaps[activeAccount.id],
                            size = 40.dp
                        )
                    } else {
                        AccountHeadAvatar(
                            avatarPresetId = "avatar_steve",
                            size = 40.dp
                        )
                    }
                }
            }
        }
        StoneBorderStrip()

        // Full-Screen 3D Character Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        autoSpin = false
                        var next = (targetAngle + dragAmount * 0.72f) % 360f
                        if (next < 0f) next += 360f
                        targetAngle = next
                    }
                }
                .testTag("character_3d_stage")
        ) {
            MinecraftCharacterStage(
                preset = activePreset,
                customSkinBitmap = state.customSkinBitmap,
                skinModel = state.selectedSkinModel,
                capePreset = activeCapePreset,
                customCapeBitmap = state.customCapeBitmap,
                angleDegrees = animatedAngle,
                showOverlayLayer = showOverlayLayer,
                zoomScale = animatedZoom,
                showIndoorStageBackdrop = true,
                showGrassTufts = true,
                modifier = Modifier.fillMaxSize()
            )

            // Compact top-left character quick pills (Classic/Slim, Overlay, Reset)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StageQuickChip(
                    label = if (state.selectedSkinModel == SkinModel.CLASSIC) "Classic" else "Slim",
                    selected = state.selectedSkinModel == SkinModel.SLIM,
                    onClick = {
                        val next = if (state.selectedSkinModel == SkinModel.CLASSIC) SkinModel.SLIM else SkinModel.CLASSIC
                        onSetSkinModel(next)
                    },
                    testTag = "toggle_skin_model_button"
                )
                StageQuickChip(
                    label = if (showOverlayLayer) "Overlay" else "Base",
                    selected = showOverlayLayer,
                    icon = Icons.Filled.Layers,
                    onClick = { showOverlayLayer = !showOverlayLayer },
                    testTag = "toggle_overlay_button"
                )
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            autoSpin = false
                            zoomScale = 1.0f
                            targetAngle = if (drawerTab == ProfileTab.CAPES) 180f else 18f
                            onResetSkin(if (state.selectedSkinModel == SkinModel.SLIM) "preset_alex" else "preset_steve")
                        }
                        .testTag("reset_skin_button"),
                    color = Color(0xBB071B14),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFF8AA896).copy(alpha = 0.7f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Reset character",
                            tint = StoneLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Bottom curved rotation arrows flanking the grassy pedestal
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, bottom = 14.dp)
                    .size(56.dp, 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        autoSpin = false
                        var next = (targetAngle - 90f) % 360f
                        if (next < 0f) next += 360f
                        targetAngle = next
                    }
                    .testTag("stage_rotate_left_button"),
                contentAlignment = Alignment.Center
            ) {
                CurvedRotateArrow(pointRight = false)
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 14.dp)
                    .size(56.dp, 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        autoSpin = false
                        targetAngle = (targetAngle + 90f) % 360f
                    }
                    .testTag("stage_rotate_right_button"),
                contentAlignment = Alignment.Center
            ) {
                CurvedRotateArrow(pointRight = true)
            }

            // Right-side floating Zoom & 360° controls matching reference image
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 68.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            zoomScale = when {
                                zoomScale < 1.05f -> 1.24f
                                zoomScale < 1.32f -> 1.42f
                                else -> 0.88f
                            }
                        }
                        .testTag("stage_zoom_button"),
                    color = Color(0xBB071B14),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.2.dp, Color(0xFFCFC8B0).copy(alpha = 0.8f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (zoomScale >= 1.35f) Icons.Filled.ZoomOut else Icons.Filled.ZoomIn,
                            contentDescription = "Cycle character zoom",
                            tint = StoneLight,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { autoSpin = !autoSpin }
                        .testTag("stage_spin360_button"),
                    color = if (autoSpin) NeonEmerald.copy(alpha = 0.90f) else Color(0xBB071B14),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.2.dp, if (autoSpin) Color(0xFF9EFFC9) else Color(0xFFCFC8B0).copy(alpha = 0.8f))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.RotateRight,
                            contentDescription = "Toggle 360 degree spin",
                            tint = if (autoSpin) OnEmerald else StoneLight,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "360°",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (autoSpin) OnEmerald else StoneLight
                        )
                    }
                }
            }
        }

        // Collapsible Bottom Drawer Slider Handle (matches reference closed/open bar)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFC4B99B))
                .pointerInput(drawerExpanded) {
                    detectVerticalDragGestures(
                        onDragStart = { dragAccumY = 0f },
                        onDragEnd = {
                            if (dragAccumY < -28f) drawerExpanded = true
                            else if (dragAccumY > 28f) drawerExpanded = false
                            dragAccumY = 0f
                        },
                        onVerticalDrag = { _, dragAmount -> dragAccumY += dragAmount }
                    )
                }
                .clickable { drawerExpanded = !drawerExpanded }
                .heightIn(min = 48.dp)
                .testTag("dressing_room_drawer_handle"),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (drawerExpanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                    contentDescription = if (drawerExpanded) "Collapse skins and capes drawer" else "Open skins and capes drawer",
                    tint = Color(0xFF2B2418),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (drawerExpanded) "SLIDE TO CLOSE" else "SLIDE TO OPEN SKINS & CAPES",
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.5.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF2B2418),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Expandable SKINS / CAPES Selector Drawer
        AnimatedVisibility(
            visible = drawerExpanded,
            enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 300f)) + fadeIn(),
            exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = 340f)) + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A2A1E))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // SKINS / CAPES Beveled Tab Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BeveledDrawerTab(
                        label = "SKINS",
                        selected = drawerTab == ProfileTab.SKINS,
                        onClick = {
                            drawerTab = ProfileTab.SKINS
                            onSelectDrawerTab(ProfileTab.SKINS)
                            autoSpin = false
                            targetAngle = 18f
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dressing_room_tab_skins")
                    )
                    BeveledDrawerTab(
                        label = "CAPES",
                        selected = drawerTab == ProfileTab.CAPES,
                        onClick = {
                            drawerTab = ProfileTab.CAPES
                            onSelectDrawerTab(ProfileTab.CAPES)
                            autoSpin = false
                            targetAngle = 180f
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dressing_room_tab_capes")
                    )
                }

                // Horizontal Card Strip matching reference showcase
                if (drawerTab == ProfileTab.SKINS) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        item(key = "upload_skin_card") {
                            DressingUploadCard(
                                label = "UPLOAD\nSKIN",
                                onClick = onImportSkinClick,
                                testTag = "import_skin_button"
                            )
                        }
                        items(LauncherCatalog.skinPresets, key = { it.id }) { preset ->
                            val selected = state.customSkinPath == null && state.selectedSkinPresetId == preset.id
                            DressingSkinPresetCard(
                                preset = preset,
                                selected = selected,
                                onClick = {
                                    autoSpin = false
                                    onSelectPreset(preset.id)
                                    targetAngle = 18f
                                }
                            )
                        }
                        items(state.skinItems, key = { "custom_skin_${it.absolutePath}" }) { item ->
                            val selected = state.customSkinPath == item.absolutePath
                            DressingCustomSkinCard(
                                item = item,
                                selected = selected,
                                previewBitmap = if (selected) state.customSkinBitmap else null,
                                onSelect = {
                                    autoSpin = false
                                    onSelectCustomSkin(item)
                                    targetAngle = 18f
                                },
                                onDelete = { onDeleteCustomSkin(item) }
                            )
                        }
                    }
                } else {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(LauncherCatalog.capePresets, key = { it.id }) { cape ->
                            val selected = state.customCapePath == null && state.selectedCapeId == cape.id
                            DressingCapePresetCard(
                                cape = cape,
                                selected = selected,
                                onClick = {
                                    autoSpin = false
                                    onSelectCape(cape.id)
                                    targetAngle = if (cape.isNone) 18f else 180f
                                }
                            )
                        }
                        items(state.capeItems, key = { "custom_cape_${it.absolutePath}" }) { item ->
                            val selected = state.customCapePath == item.absolutePath
                            DressingCustomCapeCard(
                                item = item,
                                selected = selected,
                                onSelect = {
                                    autoSpin = false
                                    onSelectCustomCape(item)
                                    targetAngle = 180f
                                },
                                onDelete = { onDeleteCustomCape(item) }
                            )
                        }
                        item(key = "upload_cape_card") {
                            DressingUploadCard(
                                label = "UPLOAD\nCAPE",
                                onClick = onImportCapeClick,
                                testTag = "import_cape_button"
                            )
                        }
                    }
                }

                // Full-width Emerald Action Button
                EmeraldPlayButton(
                    text = if (drawerTab == ProfileTab.CAPES) "EQUIP CAPE" else "EQUIP CHARACTER",
                    onClick = {
                        autoSpin = false
                        targetAngle = if (drawerTab == ProfileTab.CAPES && !activeCapePreset.isNone) 180f else 18f
                        drawerExpanded = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dressing_room_equip_button"),
                    height = 48.dp
                )
            }
        }
    }
}

@Composable
private fun BeveledDrawerTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = if (selected) Color(0xFF1F8E47) else Color(0xFF9C937E),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.5.dp,
            color = if (selected) Color(0xFF8CFFAF) else Color(0xFF5A5344)
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 0.8.sp),
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) Color.White else Color(0xFF282218)
            )
        }
    }
}

@Composable
private fun DressingUploadCard(
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .size(width = 76.dp, height = 108.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = Color(0xFF18362B),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.5.dp, NeonEmerald.copy(alpha = 0.72f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = label.replace("\n", " "),
                tint = StoneLight,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                fontWeight = FontWeight.Bold,
                color = StoneLight,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DressingSkinPresetCard(
    preset: SkinPreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(width = 76.dp, height = 108.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag("skin_preset_${preset.id}"),
        color = if (selected) Color(0xFF185C3C) else Color(0xFF123628),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) NeonEmerald else Color(0xFF426A56)
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 58.dp, height = 66.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0E2A1E)),
                    contentAlignment = Alignment.Center
                ) {
                    MiniCharacterThumbnail(preset = preset)
                }
                Text(
                    text = preset.name.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 11.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = if (selected) Color(0xFFB6FFD0) else Color(0xFFE6E2D6),
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                SelectedCheckBadge(modifier = Modifier.align(Alignment.TopEnd).padding(3.dp))
            }
        }
    }
}

@Composable
private fun DressingCapePresetCard(
    cape: CapePreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val capeThumb = remember(cape.id) {
        if (cape.isNone) null else loadBuiltInCapeThumbnailBitmap(context, cape.id)?.asImageBitmap()
    }
    Surface(
        modifier = Modifier
            .size(width = 76.dp, height = 108.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag("cape_preset_${cape.id}"),
        color = if (selected) Color(0xFF185C3C) else Color(0xFF123628),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) NeonEmerald else Color(0xFF426A56)
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 58.dp, height = 66.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0E2A1E)),
                    contentAlignment = Alignment.Center
                ) {
                    // Mini grassy pedestal band under cape
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(10.dp)
                            .background(Color(0xFF5FA838))
                    )
                    if (cape.isNone) {
                        Text("✕", fontSize = 22.sp, color = Color(0xFF9FB8AA), fontWeight = FontWeight.Bold)
                    } else if (capeThumb != null) {
                        Image(
                            bitmap = capeThumb,
                            contentDescription = cape.name,
                            filterQuality = FilterQuality.None,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(width = 36.dp, height = 52.dp)
                                .padding(bottom = 4.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(width = 32.dp, height = 46.dp)
                                .background(cape.primaryColor, RoundedCornerShape(3.dp))
                                .border(1.dp, cape.accentColor, RoundedCornerShape(3.dp))
                        )
                    }
                }
                Text(
                    text = cape.name.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 11.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = if (selected) Color(0xFFB6FFD0) else Color(0xFFE6E2D6),
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                SelectedCheckBadge(modifier = Modifier.align(Alignment.TopEnd).padding(3.dp))
            }
        }
    }
}

@Composable
private fun DressingCustomSkinCard(
    item: ManagedFileItem,
    selected: Boolean,
    previewBitmap: android.graphics.Bitmap?,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(width = 84.dp, height = 108.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onSelect),
        color = if (selected) Color(0xFF185C3C) else Color(0xFF123628),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) NeonEmerald else Color(0xFF426A56))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                if (previewBitmap != null && !previewBitmap.isRecycled) {
                    val customSprite = remember(previewBitmap, selected) {
                        buildFrontCharacterThumbnailBitmap(previewBitmap, SkinModel.CLASSIC).asImageBitmap()
                    }
                    Image(
                        bitmap = customSprite,
                        contentDescription = item.name,
                        filterQuality = FilterQuality.None,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(width = 32.dp, height = 48.dp)
                    )
                } else {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = AmberGold, modifier = Modifier.size(30.dp))
                }
                Text(
                    text = item.name.removeSuffix(".png"),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = StoneLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.align(Alignment.TopEnd).size(48.dp)
            ) {
                Icon(
                    Icons.Filled.DeleteOutline,
                    contentDescription = "Delete skin",
                    tint = Color(0xFFFF8A8A),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun DressingCustomCapeCard(
    item: ManagedFileItem,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(width = 84.dp, height = 108.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onSelect),
        color = if (selected) Color(0xFF185C3C) else Color(0xFF123628),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) NeonEmerald else Color(0xFF426A56))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 42.dp)
                        .background(AmberGold.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                        .border(1.dp, AmberGold, RoundedCornerShape(4.dp))
                )
                Text(
                    text = item.name.removeSuffix(".png"),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = StoneLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.align(Alignment.TopEnd).size(48.dp)
            ) {
                Icon(
                    Icons.Filled.DeleteOutline,
                    contentDescription = "Delete cape",
                    tint = Color(0xFFFF8A8A),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniCharacterThumbnail(preset: SkinPreset) {
    val context = LocalContext.current
    val spriteBitmap = remember(preset.id, preset.model) {
        val skin = loadPresetSkinBitmap(context, preset)
        buildFrontCharacterThumbnailBitmap(skin, preset.model).asImageBitmap()
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Mini grass & dirt pedestal at bottom of drawer card
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                Color(0xFF5FA838),
                Offset(w * 0.12f, h * 0.80f),
                androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.09f)
            )
            drawRect(
                Color(0xFF6B4828),
                Offset(w * 0.12f, h * 0.89f),
                androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.11f)
            )
        }
        Image(
            bitmap = spriteBitmap,
            contentDescription = preset.name,
            filterQuality = FilterQuality.None,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .padding(bottom = 11.dp, top = 4.dp)
                .size(width = 34.dp, height = 52.dp)
        )
    }
}

@Composable
private fun SelectedCheckBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(18.dp)
            .background(NeonEmerald, CircleShape)
            .border(1.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = "Equipped",
            tint = OnEmerald,
            modifier = Modifier.size(12.dp)
        )
    }
}

@Composable
private fun StageQuickChip(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (selected) Color(0xDD114C34) else Color(0xBB071B14),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (selected) NeonEmerald else Color(0xFF8AA896).copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (selected) NeonEmerald else StoneLight, modifier = Modifier.size(15.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) NeonEmerald else StoneLight
            )
        }
    }
}

@Composable
private fun CurvedRotateArrow(pointRight: Boolean) {
    Canvas(modifier = Modifier.size(44.dp, 28.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (pointRight) {
                moveTo(w * 0.14f, h * 0.22f)
                quadraticTo(w * 0.45f, h * 0.88f, w * 0.84f, h * 0.62f)
            } else {
                moveTo(w * 0.86f, h * 0.22f)
                quadraticTo(w * 0.55f, h * 0.88f, w * 0.16f, h * 0.62f)
            }
        }
        drawPath(path, color = Color(0xAA000000), style = Stroke(width = 6f, cap = StrokeCap.Round))
        drawPath(path, color = Color(0xFFEAE6DC), style = Stroke(width = 4f, cap = StrokeCap.Round))
        val tipX = if (pointRight) w * 0.86f else w * 0.14f
        val tipY = h * 0.60f
        val arrowDir = if (pointRight) -1f else 1f
        val head = Path().apply {
            moveTo(tipX, tipY)
            lineTo(tipX + arrowDir * 10f, tipY - 8f)
            lineTo(tipX + arrowDir * 7f, tipY + 9f)
            close()
        }
        drawPath(head, color = Color(0xFFEAE6DC))
    }
}
