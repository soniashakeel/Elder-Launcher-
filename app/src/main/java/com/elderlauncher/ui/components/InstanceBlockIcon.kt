package com.elderlauncher.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elderlauncher.R
import com.elderlauncher.ui.theme.ForestBgDeep
import com.elderlauncher.ui.theme.ForestSurface
import com.elderlauncher.ui.theme.NeonEmerald
import com.elderlauncher.ui.theme.StoneLight

data class InstanceIconPreset(
    val id: String,
    val label: String,
    @DrawableRes val drawableRes: Int? = null
)

object LauncherInstanceIcons {
    const val DEFAULT_JAVA_ICON = "block_grass"
    const val DEFAULT_BEDROCK_ICON = "item_bedrock"

    /**
     * Combines:
     * - 10 Elder Launcher bundled `res/drawable-nodpi/ic_item_*.png` assets
     * - 12 verbatim upstream Cubiq-Launcher (`VivxKumar07/Cubiq-Launcher`, GPL-3.0)
     *   `block_*.png` drawables (`block_beacon` & `block_bedrock` from `LayerController`,
     *   plus 10 block PNGs from `CubiqLauncher/src/main/res/drawable`)
     * - 4 Compose Canvas pixel-art fallbacks for items/blocks with no upstream PNG
     *   (`item_diamond`, `item_ender_pearl`, `item_redstone`, `block_enchanting_table`).
     */
    val all: List<InstanceIconPreset> = listOf(
        InstanceIconPreset("block_grass", "Grass", R.drawable.block_grass),
        InstanceIconPreset("block_crafting_table", "Crafting", R.drawable.block_crafting_table),
        InstanceIconPreset("block_furnace", "Furnace", R.drawable.block_furnace),
        InstanceIconPreset("block_obsidian", "Obsidian", R.drawable.block_obsidian),
        InstanceIconPreset("block_beacon", "Beacon", R.drawable.block_beacon),
        InstanceIconPreset("block_bedrock", "Bedrock Block", R.drawable.block_bedrock),
        InstanceIconPreset("block_diamond_block", "Diamond Block", R.drawable.block_diamond_block),
        InstanceIconPreset("block_redstone", "Redstone Block", R.drawable.block_redstone),
        InstanceIconPreset("block_bookshelf", "Bookshelf", R.drawable.block_bookshelf),
        InstanceIconPreset("block_tnt", "TNT", R.drawable.block_tnt),
        InstanceIconPreset("block_command_block", "Command", R.drawable.block_command_block),
        InstanceIconPreset("block_netherite", "Netherite", R.drawable.block_netherite),
        InstanceIconPreset("item_chest", "Chest", R.drawable.ic_item_chest),
        InstanceIconPreset("item_emerald", "Emerald", R.drawable.ic_item_emerald),
        InstanceIconPreset("item_anvil", "Anvil", R.drawable.ic_item_anvil),
        InstanceIconPreset("item_bedrock", "Bedrock", R.drawable.ic_item_bedrock),
        InstanceIconPreset("item_book", "Book", R.drawable.ic_item_book),
        InstanceIconPreset("item_pickaxe", "Pickaxe", R.drawable.ic_item_pickaxe),
        InstanceIconPreset("item_sword", "Sword", R.drawable.ic_item_sword),
        InstanceIconPreset("item_torch", "Torch", R.drawable.ic_item_torch),
        InstanceIconPreset("item_java_cup", "Java Cup", R.drawable.ic_item_java_cup),
        InstanceIconPreset("item_gear", "Gear", R.drawable.ic_item_gear),
        InstanceIconPreset("item_diamond", "Diamond"),
        InstanceIconPreset("item_ender_pearl", "Ender Pearl"),
        InstanceIconPreset("item_redstone", "Redstone"),
        InstanceIconPreset("block_enchanting_table", "Enchanting")
    )

    fun presetFor(id: String?, fallback: String = DEFAULT_JAVA_ICON): InstanceIconPreset =
        all.firstOrNull { it.id == id } ?: all.firstOrNull { it.id == fallback } ?: all.first()
}

@Composable
fun InstanceBlockIcon(
    iconId: String,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    fallbackId: String = LauncherInstanceIcons.DEFAULT_JAVA_ICON
) {
    val preset = LauncherInstanceIcons.presetFor(iconId, fallbackId)
    if (preset.drawableRes != null) {
        Image(
            painter = painterResource(id = preset.drawableRes),
            contentDescription = "${preset.label} icon",
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
    } else {
        Canvas(modifier = modifier.size(size)) {
            val grid = pixelArtGridFor(preset.id)
            val rows = grid.size
            val cols = grid.firstOrNull()?.size ?: 1
            val cellW = this.size.width / cols
            val cellH = this.size.height / rows
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val color = grid[r][c]
                    if (color != Color.Transparent) {
                        drawRect(
                            color = color,
                            topLeft = Offset(c * cellW, r * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InstanceIconPickerRow(
    selectedIconId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Instance Icon",
            style = MaterialTheme.typography.labelLarge,
            color = StoneLight,
            fontWeight = FontWeight.Bold
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(LauncherInstanceIcons.all, key = { it.id }) { preset ->
                val selected = preset.id == selectedIconId
                Surface(
                    modifier = Modifier
                        .width(62.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(preset.id) }
                        .testTag("instance_icon_pick_${preset.id}"),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else ForestSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) NeonEmerald else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(ForestBgDeep, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            InstanceBlockIcon(iconId = preset.id, size = 26.dp)
                        }
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = if (selected) NeonEmerald else StoneLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

private fun decodeGrid(rows: List<String>, palette: Map<Char, Color>): List<List<Color>> =
    rows.map { row -> row.map { ch -> palette[ch] ?: Color.Transparent } }

private fun pixelArtGridFor(id: String): List<List<Color>> = when (id) {
    "block_crafting_table" -> decodeGrid(
        listOf(
            "OOTTTTOO",
            "OTBBBBTO",
            "WWDDDDWW",
            "WSSWWSSW",
            "WDDWWDDW",
            "WWWWWWWW",
            "WDDWWDDW",
            "ODDDDDDO"
        ),
        mapOf(
            'O' to Color(0xFF5D3A1A),
            'T' to Color(0xFFB57C47),
            'B' to Color(0xFF8B5A2B),
            'W' to Color(0xFF9C6B3B),
            'D' to Color(0xFF6B4226),
            'S' to Color(0xFF9DA5AD)
        )
    )
    "block_furnace" -> decodeGrid(
        listOf(
            "SSSSSSSS",
            "SDDDDDDS",
            "SDDDDDDS",
            "SDLLLLDS",
            "SLSSSSLS",
            "SDDFFDDS",
            "SDFFFFDS",
            "SSSSSSSS"
        ),
        mapOf(
            'S' to Color(0xFF7D7D7D),
            'D' to Color(0xFF4B4B4B),
            'L' to Color(0xFF2B2B2B),
            'F' to Color(0xFFFF8C24)
        )
    )
    "item_diamond" -> decodeGrid(
        listOf(
            "...CC...",
            "..CLLC..",
            ".CLWWLC.",
            "CLWCCWLC",
            "CLCCCCLC",
            ".CDCCDC.",
            "..CDDC..",
            "...DD..."
        ),
        mapOf(
            'C' to Color(0xFF2AD9D0),
            'L' to Color(0xFF7CF8F0),
            'W' to Color(0xFFE6FFFF),
            'D' to Color(0xFF15919B)
        )
    )
    "block_obsidian" -> decodeGrid(
        listOf(
            "DDBBDDDD",
            "DPPPBDDD",
            "DBBDDDDP",
            "DDDDPDDD",
            "DDDBBDPP",
            "DPDDDBDD",
            "DDPDDPDD",
            "DDBDDDDB"
        ),
        mapOf(
            'D' to Color(0xFF141020),
            'B' to Color(0xFF251B3B),
            'P' to Color(0xFF4E2D7F)
        )
    )
    "item_ender_pearl" -> decodeGrid(
        listOf(
            "..DDDD..",
            ".DTTTTD.",
            "DTLWWLTD",
            "DTTLLTTD",
            "DTCCCCDT",
            "DTCCCCDT",
            ".DCCCCD.",
            "..DDDD.."
        ),
        mapOf(
            'D' to Color(0xFF0A3A3A),
            'T' to Color(0xFF116D6B),
            'C' to Color(0xFF1EA098),
            'L' to Color(0xFF53E5CE),
            'W' to Color(0xFFC2FFF5)
        )
    )
    "item_redstone" -> decodeGrid(
        listOf(
            "...RR...",
            "..RLLR..",
            ".RRLWRR.",
            "RRLLLRRR",
            "DRRRRRRD",
            ".DRLLRD.",
            "..DRRD..",
            "...DD..."
        ),
        mapOf(
            'R' to Color(0xFFD61F1F),
            'L' to Color(0xFFFF5E4D),
            'W' to Color(0xFFFFB4A8),
            'D' to Color(0xFF7A0C0C)
        )
    )
    "block_enchanting_table" -> decodeGrid(
        listOf(
            ".BBYYBB.",
            ".BWWWWB.",
            "CCCCCCCC",
            "CRRGGCRC",
            "DDDDDDDD",
            "DOOPOODD",
            "DDDDPDDD",
            "DOOOOOOD"
        ),
        mapOf(
            'B' to Color(0xFF5C3415),
            'W' to Color(0xFFF3E6C6),
            'Y' to Color(0xFFFFD84D),
            'C' to Color(0xFFAA1E2E),
            'R' to Color(0xFF2AD9D0),
            'G' to Color(0xFF7CF8F0),
            'D' to Color(0xFF181127),
            'O' to Color(0xFF281C41),
            'P' to Color(0xFF5D3399)
        )
    )
    else -> decodeGrid( // block_grass default
        listOf(
            "GGGLGGGG",
            "GLGGGGGG",
            "GGGLGGLG",
            "GDDGGDDG",
            "DDDGDDDD",
            "DBDDDDDD",
            "DDDDBDDD",
            "DDBDDDBD"
        ),
        mapOf(
            'G' to Color(0xFF49A83B),
            'L' to Color(0xFF72D45A),
            'D' to Color(0xFF7D5331),
            'B' to Color(0xFF5B3A1E)
        )
    )
}
