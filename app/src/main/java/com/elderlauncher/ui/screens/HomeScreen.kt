package com.elderlauncher.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elderlauncher.R
import com.elderlauncher.ui.components.BeveledStoneTabletButton
import com.elderlauncher.ui.components.GoldBlockTitle
import com.elderlauncher.ui.components.StoneEmeraldPanel
import com.elderlauncher.ui.theme.StoneLight

/**
 * Main Home Screen ("PLAY IN YOUR WAY") layered directly over the clean
 * Minecraft waterfall valley background with the cropped Steve & Alex voxel
 * diorama, golden block title with sparkles, and emerald-cornered JAVA / BEDROCK
 * stone-tablet buttons matching the asset pack.
 */
@Composable
fun HomeScreen(
    onOpenJavaManager: () -> Unit,
    onOpenBedrockManager: () -> Unit
) {
    StoneEmeraldPanel(
        modifier = Modifier
            .fillMaxSize()
            .testTag("main_showcase_screen"),
        showCornerGems = true,
        showVineAccents = true,
        backgroundColor = Color(0xFF0A2A1C),
        contentPadding = 0.dp
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isNarrow = maxWidth < 340.dp

            // Full-bleed clean Minecraft waterfall valley background
            Image(
                painter = painterResource(id = R.drawable.bg_minecraft_waterfall),
                contentDescription = "Sunlit Minecraft waterfall valley",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Crisp emerald vignette scrim so characters, gold title, and buttons pop cleanly
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x44051A12),
                                Color(0x28061F16),
                                Color(0xBA062116),
                                Color(0xEC04130D)
                            )
                        )
                    )
            )

            // Subtle EL BETA badge anchored near top-center
            Image(
                painter = painterResource(id = R.drawable.ic_elder_logo_beta),
                contentDescription = "Elder Launcher Beta badge",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 26.dp)
                    .size(if (isNarrow) 62.dp else 72.dp)
            )

            // Centerpiece Steve & Alex voxel diorama + PLAY IN YOUR WAY + mode buttons
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = if (isNarrow) 12.dp else 18.dp, vertical = 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_steve_alex_diorama),
                    contentDescription = "Steve and Alex on a voxel grass block",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(if (isNarrow) 210.dp else 258.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Box(contentAlignment = Alignment.Center) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isNarrow) 86.dp else 102.dp)
                    ) {
                        val sparkle = Color(0xFFFFE77A)
                        val pts = listOf(
                            Offset(size.width * 0.14f, size.height * 0.62f) to 5.dp.toPx(),
                            Offset(size.width * 0.21f, size.height * 0.80f) to 3.dp.toPx(),
                            Offset(size.width * 0.85f, size.height * 0.60f) to 5.dp.toPx(),
                            Offset(size.width * 0.78f, size.height * 0.82f) to 3.5.dp.toPx()
                        )
                        pts.forEach { (c, r) ->
                            drawRect(sparkle, Offset(c.x - r, c.y - r * 0.28f), Size(r * 2f, r * 0.56f))
                            drawRect(sparkle, Offset(c.x - r * 0.28f, c.y - r), Size(r * 0.56f, r * 2f))
                        }
                    }

                    GoldBlockTitle(
                        text = "PLAY IN YOUR\nWAY",
                        fontSize = if (isNarrow) 26.sp else 32.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 6.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BeveledStoneTabletButton(
                        text = "JAVA",
                        leadingIconRes = R.drawable.ic_item_java_cup,
                        onClick = onOpenJavaManager,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("java_edition_button")
                    )

                    Text(
                        text = "or",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = StoneLight,
                        fontWeight = FontWeight.Bold
                    )

                    BeveledStoneTabletButton(
                        text = "BEDROCK",
                        leadingIconRes = R.drawable.ic_item_bedrock,
                        onClick = onOpenBedrockManager,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bedrock_edition_button")
                    )
                }
            }
        }
    }
}
