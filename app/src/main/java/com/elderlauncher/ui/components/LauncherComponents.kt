package com.elderlauncher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elderlauncher.R
import com.elderlauncher.ui.theme.AmberGold
import com.elderlauncher.ui.theme.CrimsonDark
import com.elderlauncher.ui.theme.CrimsonRed
import com.elderlauncher.ui.theme.EmeraldButtonBottom
import com.elderlauncher.ui.theme.EmeraldButtonTop
import com.elderlauncher.ui.theme.ForestCard
import com.elderlauncher.ui.theme.GoldShadow
import com.elderlauncher.ui.theme.NeonEmerald
import com.elderlauncher.ui.theme.OnEmerald
import com.elderlauncher.ui.theme.StoneDark
import com.elderlauncher.ui.theme.StoneLight
import com.elderlauncher.ui.theme.StoneMid
import com.elderlauncher.ui.theme.StoneMortar
import com.elderlauncher.ui.theme.VineBright
import com.elderlauncher.ui.theme.VineDark

@Composable
fun GoldBlockTitle(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 22.sp,
    textAlign: TextAlign = TextAlign.Center
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = fontSize,
                lineHeight = fontSize * 1.2f,
                fontWeight = FontWeight.Bold
            ),
            color = GoldShadow,
            textAlign = textAlign,
            modifier = Modifier.offset(x = 2.dp, y = 2.5.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = fontSize,
                lineHeight = fontSize * 1.2f,
                fontWeight = FontWeight.Bold
            ),
            color = AmberGold,
            textAlign = textAlign
        )
    }
}

/**
 * Lightweight Canvas-drawn stone-brick bezel with optional corner emerald diamonds
 * and subtle vine leaves — fast on low-end GPUs with zero bitmap overhead.
 */
@Composable
fun StoneEmeraldPanel(
    modifier: Modifier = Modifier,
    showCornerGems: Boolean = true,
    showVineAccents: Boolean = false,
    useWaterfallBackground: Boolean = false,
    backdropScrimAlpha: Float = 0.78f,
    backgroundColor: Color = ForestCard,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val clickableMod = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }

    if (showCornerGems) {
        val brickH = ImageBitmap.imageResource(id = R.drawable.frame_brick_h)
        val brickV = ImageBitmap.imageResource(id = R.drawable.frame_brick_v)
        val gemCorner = ImageBitmap.imageResource(id = R.drawable.frame_corner_emerald)
        val sidePxDp = 14.dp
        val topBotPxDp = 16.dp

        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(backgroundColor)
                .drawWithContent {
                    drawContent()
                    val w = size.width.toInt()
                    val h = size.height.toInt()
                    val side = sidePxDp.roundToPx().coerceAtLeast(1)
                    val tb = topBotPxDp.roundToPx().coerceAtLeast(1)
                    val cornerSize = maxOf(side, tb) + 2.dp.roundToPx()

                    // Tile top and bottom real sandstone brick strips from user's artwork
                    val hTileW = (tb * (brickH.width.toFloat() / brickH.height.toFloat())).toInt().coerceAtLeast(16)
                    var x = cornerSize - 2
                    while (x < w - cornerSize + 2) {
                        val drawW = minOf(hTileW, w - cornerSize + 2 - x)
                        if (drawW > 0) {
                            val srcW = (brickH.width * (drawW.toFloat() / hTileW.toFloat())).toInt().coerceIn(1, brickH.width)
                            drawImage(
                                image = brickH,
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(srcW, brickH.height),
                                dstOffset = IntOffset(x, 0),
                                dstSize = IntSize(drawW, tb)
                            )
                            drawImage(
                                image = brickH,
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(srcW, brickH.height),
                                dstOffset = IntOffset(x, h - tb),
                                dstSize = IntSize(drawW, tb)
                            )
                        }
                        x += hTileW
                    }

                    // Tile left and right real sandstone brick strips from user's artwork
                    val vTileH = (side * (brickV.height.toFloat() / brickV.width.toFloat())).toInt().coerceAtLeast(16)
                    var y = cornerSize - 2
                    while (y < h - cornerSize + 2) {
                        val drawH = minOf(vTileH, h - cornerSize + 2 - y)
                        if (drawH > 0) {
                            val srcH = (brickV.height * (drawH.toFloat() / vTileH.toFloat())).toInt().coerceIn(1, brickV.height)
                            drawImage(
                                image = brickV,
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(brickV.width, srcH),
                                dstOffset = IntOffset(0, y),
                                dstSize = IntSize(side, drawH)
                            )
                            drawImage(
                                image = brickV,
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(brickV.width, srcH),
                                dstOffset = IntOffset(w - side, y),
                                dstSize = IntSize(side, drawH)
                            )
                        }
                        y += vTileH
                    }

                    // Crisp dark inner mortar line framing the content inside the bricks
                    drawRect(
                        color = StoneMortar.copy(alpha = 0.85f),
                        topLeft = Offset(side.toFloat(), tb.toFloat()),
                        size = Size((w - side * 2).toFloat().coerceAtLeast(0f), (h - tb * 2).toFloat().coerceAtLeast(0f)),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                    )

                    // Real corner emerald gems at all 4 corners from user's splash artwork
                    val dstCorner = IntSize(cornerSize, cornerSize)
                    drawImage(gemCorner, dstOffset = IntOffset(0, 0), dstSize = dstCorner)
                    drawImage(gemCorner, dstOffset = IntOffset(w - cornerSize, 0), dstSize = dstCorner)
                    drawImage(gemCorner, dstOffset = IntOffset(0, h - cornerSize), dstSize = dstCorner)
                    drawImage(gemCorner, dstOffset = IntOffset(w - cornerSize, h - cornerSize), dstSize = dstCorner)

                    if (showVineAccents) {
                        val leaf = 4.dp.toPx()
                        drawRect(VineDark, Offset(cornerSize + 6.dp.toPx(), tb.toFloat()), Size(leaf * 2.5f, leaf * 1.1f))
                        drawRect(VineBright, Offset(cornerSize + 10.dp.toPx(), tb + leaf * 0.6f), Size(leaf * 1.2f, leaf * 1.2f))
                        drawRect(VineDark, Offset(w - cornerSize - 18.dp.toPx(), tb.toFloat()), Size(leaf * 2.2f, leaf))
                        drawRect(VineBright, Offset(w - cornerSize - 14.dp.toPx(), tb + leaf * 0.5f), Size(leaf * 1.1f, leaf * 1.1f))
                    }
                }
                .then(clickableMod)
        ) {
            if (useWaterfallBackground) {
                Image(
                    painter = painterResource(id = R.drawable.bg_minecraft_waterfall),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF061B13).copy(alpha = backdropScrimAlpha.coerceIn(0f, 1f)),
                                    Color(0xFF082218).copy(alpha = (backdropScrimAlpha * 0.90f).coerceIn(0f, 1f)),
                                    Color(0xFF04130D).copy(alpha = (backdropScrimAlpha + 0.08f).coerceIn(0f, 1f))
                                )
                            )
                        )
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = sidePxDp, vertical = topBotPxDp)
                    .padding(contentPadding),
                content = content
            )
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(backgroundColor)
            .border(1.5.dp, StoneDark, RoundedCornerShape(10.dp))
            .drawWithContent {
                drawContent()
                val w = size.width
                val h = size.height
                val bevel = 1.5.dp.toPx()
                drawLine(StoneLight.copy(alpha = 0.55f), Offset(bevel, bevel), Offset(w - bevel, bevel), strokeWidth = bevel)
                drawLine(StoneMortar.copy(alpha = 0.75f), Offset(bevel, h - bevel), Offset(w - bevel, h - bevel), strokeWidth = bevel)
            }
            .then(clickableMod)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun StoneBorderStrip(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
    ) {
        val brickW = 24.dp.toPx()
        var x = 0f
        var toggle = false
        while (x < size.width) {
            drawRect(
                color = if (toggle) StoneMid else StoneLight,
                topLeft = Offset(x, 0f),
                size = Size(brickW - 1.dp.toPx(), size.height)
            )
            drawRect(
                color = StoneMortar,
                topLeft = Offset(x + brickW - 1.dp.toPx(), 0f),
                size = Size(1.dp.toPx(), size.height)
            )
            x += brickW
            toggle = !toggle
        }
    }
}

@Composable
fun EmeraldPlayButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 50.dp,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true
) {
    val bgBrush = Brush.verticalGradient(
        colors = if (enabled) listOf(EmeraldButtonTop, EmeraldButtonBottom)
        else listOf(Color(0xFF3E5E4F), Color(0xFF283F35))
    )
    Surface(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(8.dp))
            .background(bgBrush)
            .border(
                width = 1.5.dp,
                color = if (enabled) Color(0xFF8CFFC0) else Color(0xFF4F6B5E),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        color = Color.Transparent,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (enabled) OnEmerald else Color(0xFFB5C7BD),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 15.sp,
                    letterSpacing = 0.8.sp
                ),
                color = if (enabled) OnEmerald else Color(0xFFB5C7BD),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CrimsonResetButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp
) {
    Surface(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.verticalGradient(listOf(CrimsonRed, CrimsonDark)))
            .border(1.5.dp, Color(0xFFFF9A9A), RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick),
        color = Color.Transparent,
        shape = RoundedCornerShape(8.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ElderHeaderBar(
    title: String,
    subtitle: String?,
    showBack: Boolean,
    onBackClick: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBack) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("header_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.btn_back),
                        tint = StoneLight
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            } else {
                Image(
                    painter = painterResource(id = R.drawable.ic_elder_logo),
                    contentDescription = stringResource(R.string.cd_logo),
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = AmberGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailing != null) {
                Spacer(modifier = Modifier.width(6.dp))
                trailing()
            } else if (!showBack) {
                StatusPill(
                    text = stringResource(R.string.badge_beta),
                    containerColor = NeonEmerald,
                    contentColor = OnEmerald
                )
            }
        }
        StoneBorderStrip()
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = CircleShape
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ElderCard(
    modifier: Modifier = Modifier,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(clickableModifier),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), content = content)
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    badge: String? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = NeonEmerald,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (!badge.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(text = badge)
        }
    }
}

@Composable
fun ReadinessRow(
    label: String,
    value: String,
    ready: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (ready) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = if (ready) "Ready" else "Needs attention",
                tint = if (ready) NeonEmerald else AmberGold,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = if (ready) NeonEmerald else AmberGold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SettingToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    icon: ImageVector? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = NeonEmerald,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnEmerald,
                checkedTrackColor = NeonEmerald,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline
            )
        )
    }
}

@Composable
fun <T> OptionChipRow(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(option) },
                color = if (isSelected) NeonEmerald else MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    1.dp,
                    if (isSelected) Color(0xFF99FFC8) else MaterialTheme.colorScheme.outline
                )
            ) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelOf(option),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) OnEmerald else MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun QuickMetricChip(
    label: String,
    value: String,
    accent: Color = NeonEmerald,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, StoneDark.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Beveled stone-tablet button with emerald corner pixels matching the Elder Launcher asset pack
 * (used for JAVA / BEDROCK primary mode buttons).
 */
@Composable
fun BeveledStoneTabletButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIconRes: Int? = null,
    height: Dp = 54.dp
) {
    BoxWithConstraints(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(5.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFF6F0E4), Color(0xFFDAD0BC), Color(0xFFC2B59C))
                )
            )
            .border(2.dp, StoneDark, RoundedCornerShape(5.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val isCompact = maxWidth < 138.dp
        val isVeryCompact = maxWidth < 116.dp
        val baseFontSp = when {
            isVeryCompact -> 10.5f
            isCompact -> 11.5f
            else -> 13f
        }
        val fittedFontSize = (baseFontSp / if (isCompact && fontScale > 1.05f) fontScale else 1f).sp
        val iconSize = if (isVeryCompact) 15.dp else if (isCompact) 16.dp else 18.dp
        val gapWidth = if (isCompact) 3.dp else 4.dp
        val horizontalPad = if (isCompact) 6.dp else 8.dp
        val letterSpace = if (isCompact) 0.sp else 0.2.sp

        Canvas(modifier = Modifier.matchParentSize()) {
            val g = 7.dp.toPx()
            val darkGem = Color(0xFF0A7D43)
            val brightGem = Color(0xFF39F28E)
            val shine = Color(0xFFC0FFE0)
            val corners = listOf(
                Offset(1.dp.toPx(), 1.dp.toPx()),
                Offset(size.width - g - 1.dp.toPx(), 1.dp.toPx()),
                Offset(1.dp.toPx(), size.height - g - 1.dp.toPx()),
                Offset(size.width - g - 1.dp.toPx(), size.height - g - 1.dp.toPx())
            )
            corners.forEach { topLeft ->
                drawRect(darkGem, topLeft, Size(g, g))
                drawRect(brightGem, Offset(topLeft.x + 1.dp.toPx(), topLeft.y + 1.dp.toPx()), Size(g - 2.dp.toPx(), g - 2.dp.toPx()))
                drawRect(shine, Offset(topLeft.x + 1.5.dp.toPx(), topLeft.y + 1.5.dp.toPx()), Size(g * 0.35f, g * 0.35f))
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = horizontalPad)
        ) {
            if (leadingIconRes != null) {
                Image(
                    painter = painterResource(id = leadingIconRes),
                    contentDescription = null,
                    modifier = Modifier.size(iconSize)
                )
                Spacer(modifier = Modifier.width(gapWidth))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = fittedFontSize,
                    letterSpacing = letterSpace
                ),
                color = Color(0xFF1A201D),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Stone-framed credits badge matching the asset pack's CREDITS & SPECIAL BADGES panel.
 */
@Composable
fun CreditsBadgeCard(
    extraLine: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color(0xFFDCD3C2),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(2.dp, StoneDark)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val g = 7.dp.toPx()
                val darkGem = Color(0xFF0A7D43)
                val brightGem = Color(0xFF39F28E)
                val corners = listOf(
                    Offset(2.dp.toPx(), 2.dp.toPx()),
                    Offset(size.width - g - 2.dp.toPx(), 2.dp.toPx()),
                    Offset(2.dp.toPx(), size.height - g - 2.dp.toPx()),
                    Offset(size.width - g - 2.dp.toPx(), size.height - g - 2.dp.toPx())
                )
                corners.forEach { topLeft ->
                    drawRect(darkGem, topLeft, Size(g, g))
                    drawRect(brightGem, Offset(topLeft.x + 1.dp.toPx(), topLeft.y + 1.dp.toPx()), Size(g - 2.dp.toPx(), g - 2.dp.toPx()))
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Made by Hamid",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1F2421)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Made in Pakistan",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0F4D2A)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Image(
                        painter = painterResource(id = R.drawable.ic_pakistan_flag),
                        contentDescription = "Pakistan flag",
                        modifier = Modifier
                            .size(width = 20.dp, height = 13.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .border(0.6.dp, StoneDark, RoundedCornerShape(2.dp))
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Based on Cubiq Launcher (GPL-3.0)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF3E4541)
                )
                if (!extraLine.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = extraLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF1A5A35),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
