package com.elderlauncher.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.elderlauncher.R
import com.elderlauncher.data.model.LauncherCatalog
import com.elderlauncher.data.model.ManagedFileItem
import com.elderlauncher.data.model.SkinModel
import com.elderlauncher.ui.LauncherUiState
import com.elderlauncher.ui.components.AccountHeadAvatar
import com.elderlauncher.ui.components.MinecraftCharacterStage
import com.elderlauncher.ui.components.SectionHeader
import com.elderlauncher.ui.components.StatusPill
import com.elderlauncher.ui.components.StoneEmeraldPanel
import com.elderlauncher.ui.components.buildFrontCharacterThumbnailBitmap
import com.elderlauncher.ui.components.loadBuiltInCapeThumbnailBitmap
import com.elderlauncher.ui.components.loadPresetSkinBitmap
import com.elderlauncher.ui.theme.AmberGold
import com.elderlauncher.ui.theme.ForestBgDeep
import com.elderlauncher.ui.theme.NeonEmerald
import com.elderlauncher.ui.theme.StoneLight

@Composable
internal fun CharacterStageSection(
    state: LauncherUiState,
    targetAngle: Float,
    showOverlayLayer: Boolean,
    onTargetAngleChange: (Float) -> Unit,
    onToggleOverlay: () -> Unit,
    onSetSkinModel: (SkinModel) -> Unit,
    onResetSkin: (String) -> Unit
) {
    val activePreset = LauncherCatalog.skinPresets.firstOrNull { it.id == state.selectedSkinPresetId }
        ?: LauncherCatalog.skinPresets.first()
    val activeCapePreset = LauncherCatalog.capePresets.firstOrNull { it.id == state.selectedCapeId }
        ?: LauncherCatalog.capePresets.first()
    val animatedAngle by animateFloatAsState(
        targetValue = targetAngle,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "profile_skin_rotation"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0A2A1E), Color(0xFF133F2D), Color(0xFF071611))
                    )
                )
                .pointerInput(targetAngle) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        var next = (targetAngle + dragAmount * 0.7f) % 360f
                        if (next < 0f) next += 360f
                        onTargetAngleChange(next)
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
                modifier = Modifier.fillMaxSize()
            )

            IconButton(
                onClick = {
                    var next = (targetAngle - 90f) % 360f
                    if (next < 0f) next += 360f
                    onTargetAngleChange(next)
                },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .background(Color(0x99071611), RoundedCornerShape(10.dp))
                    .testTag("stage_rotate_left_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = "Rotate left", tint = NeonEmerald)
            }
            IconButton(
                onClick = { onTargetAngleChange((targetAngle + 90f) % 360f) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .background(Color(0x99071611), RoundedCornerShape(10.dp))
                    .testTag("stage_rotate_right_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate right", tint = NeonEmerald)
            }

            StatusPill(
                text = if (state.customSkinBitmap != null) {
                    "CUSTOM • ${state.selectedSkinModel.id.uppercase()}"
                } else {
                    "${activePreset.name.uppercase()} • ${state.selectedSkinModel.id.uppercase()}"
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
            )

            StatusPill(
                text = if (animatedAngle in 90f..270f) "BACK • CAPE VIEW" else "FRONT • DRAG TO SPIN",
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StageActionChip(
                label = if (state.selectedSkinModel == SkinModel.CLASSIC) "Classic (4px)" else "Slim (3px)",
                selected = state.selectedSkinModel == SkinModel.SLIM,
                onClick = {
                    val next = if (state.selectedSkinModel == SkinModel.CLASSIC) SkinModel.SLIM else SkinModel.CLASSIC
                    onSetSkinModel(next)
                },
                modifier = Modifier.weight(1f).testTag("toggle_skin_model_button")
            )
            StageActionChip(
                label = if (showOverlayLayer) "Overlay: ON" else "Overlay: OFF",
                selected = showOverlayLayer,
                leadingIcon = Icons.Filled.Layers,
                onClick = onToggleOverlay,
                modifier = Modifier.weight(1f).testTag("toggle_overlay_button")
            )
            StageActionChip(
                label = "Reset",
                selected = false,
                leadingIcon = Icons.Filled.Refresh,
                onClick = {
                    onResetSkin(if (state.selectedSkinModel == SkinModel.SLIM) "preset_alex" else "preset_steve")
                },
                modifier = Modifier.testTag("reset_skin_button")
            )
        }
    }
}

@Composable
internal fun MySkinsGalleryCard(
    state: LauncherUiState,
    onImportClick: () -> Unit,
    onSelectCustomSkin: (ManagedFileItem) -> Unit,
    onDeleteCustomSkin: (ManagedFileItem) -> Unit
) {
    StoneEmeraldPanel(showCornerGems = false) {
        SectionHeader(title = "MY SKINS GALLERY", badge = "${state.skinItems.size} saved")
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            item(key = "import_skin_tile") {
                CosmeticImportTile(
                    label = "Import Skin\n(.png)",
                    onClick = onImportClick,
                    modifier = Modifier.testTag("import_skin_button")
                )
            }
            items(items = state.skinItems, key = { it.absolutePath }) { item ->
                val selected = state.customSkinPath == item.absolutePath
                Surface(
                    modifier = Modifier
                        .size(width = 114.dp, height = 126.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectCustomSkin(item) },
                    color = ForestBgDeep,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, if (selected) NeonEmerald else MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(4.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            IconButton(onClick = { onDeleteCustomSkin(item) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete skin",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (selected && state.customSkinBitmap != null) {
                            Image(
                                bitmap = state.customSkinBitmap.asImageBitmap(),
                                contentDescription = item.name,
                                filterQuality = FilterQuality.None,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(34.dp)
                            )
                        } else {
                            Icon(
                                Icons.Filled.Checkroom,
                                contentDescription = null,
                                tint = if (selected) NeonEmerald else AmberGold,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) NeonEmerald else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SkinPresetsGalleryCard(
    state: LauncherUiState,
    onSelectPreset: (String) -> Unit
) {
    StoneEmeraldPanel(showCornerGems = false) {
        SectionHeader(title = "STEVE, ALEX & PRESETS")
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(LauncherCatalog.skinPresets, key = { it.id }) { preset ->
                val selected = state.customSkinPath == null && state.selectedSkinPresetId == preset.id
                Surface(
                    modifier = Modifier
                        .width(108.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectPreset(preset.id) }
                        .testTag("skin_preset_${preset.id}"),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else ForestBgDeep,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, if (selected) NeonEmerald else MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val context = LocalContext.current
                        val presetSprite = remember(preset.id, preset.model) {
                            buildFrontCharacterThumbnailBitmap(
                                loadPresetSkinBitmap(context, preset),
                                preset.model
                            ).asImageBitmap()
                        }
                        Image(
                            bitmap = presetSprite,
                            contentDescription = preset.name,
                            filterQuality = FilterQuality.None,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(width = 30.dp, height = 44.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) NeonEmerald else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(preset.tag, style = MaterialTheme.typography.labelSmall, color = AmberGold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun CapesGalleryCard(
    state: LauncherUiState,
    capeBadge: String,
    onImportClick: () -> Unit,
    onSelectCustomCape: (ManagedFileItem) -> Unit,
    onDeleteCustomCape: (ManagedFileItem) -> Unit,
    onSelectCape: (String, Boolean) -> Unit
) {
    StoneEmeraldPanel(showCornerGems = false) {
        SectionHeader(title = "EQUIPPED CAPE", badge = capeBadge)
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "import_cape_tile") {
                CosmeticImportTile(
                    label = "Import Cape\n(.png)",
                    height = 108.dp,
                    width = 96.dp,
                    onClick = onImportClick,
                    modifier = Modifier.testTag("import_cape_button")
                )
            }
            items(items = state.capeItems, key = { "custom_cape_${it.absolutePath}" }) { capeItem ->
                val selected = state.customCapePath == capeItem.absolutePath
                Surface(
                    modifier = Modifier
                        .size(width = 96.dp, height = 108.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectCustomCape(capeItem) },
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else ForestBgDeep,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, if (selected) NeonEmerald else MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(4.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            IconButton(onClick = { onDeleteCustomCape(capeItem) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete cape",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = capeItem.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) NeonEmerald else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            items(LauncherCatalog.capePresets, key = { it.id }) { cape ->
                val selected = state.customCapePath == null && cape.id == state.selectedCapeId
                Surface(
                    modifier = Modifier
                        .size(width = 88.dp, height = 108.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectCape(cape.id, cape.isNone) }
                        .testTag("cape_preset_${cape.id}"),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else ForestBgDeep,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, if (selected) NeonEmerald else MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val context = LocalContext.current
                        val capeThumb = remember(cape.id) {
                            if (cape.isNone) null else loadBuiltInCapeThumbnailBitmap(context, cape.id)?.asImageBitmap()
                        }
                        if (cape.isNone) {
                            Box(
                                modifier = Modifier
                                    .size(width = 32.dp, height = 46.dp)
                                    .background(Color(0xFF1E2D27), RoundedCornerShape(4.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("✕", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else if (capeThumb != null) {
                            Image(
                                bitmap = capeThumb,
                                contentDescription = cape.name,
                                filterQuality = FilterQuality.None,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(width = 34.dp, height = 48.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(width = 32.dp, height = 46.dp)
                                    .background(cape.primaryColor, RoundedCornerShape(4.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(cape.accentColor, RoundedCornerShape(2.dp))
                                )
                            }
                        }
                        Text(
                            text = cape.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) NeonEmerald else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Skins & capes are saved per account and served on launch through an embedded loopback Yggdrasil server (127.0.0.1) with real PNG bytes. Place authlib-injector.jar inside .minecraft/ to hook vanilla clients directly.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StageActionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else ForestBgDeep,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (selected) NeonEmerald else MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    leadingIcon,
                    contentDescription = null,
                    tint = if (selected) NeonEmerald else StoneLight,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) NeonEmerald else StoneLight,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CosmeticImportTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 108.dp,
    height: Dp = 126.dp
) {
    Surface(
        modifier = modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.5.dp, NeonEmerald)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = label,
                tint = NeonEmerald,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = NeonEmerald,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
