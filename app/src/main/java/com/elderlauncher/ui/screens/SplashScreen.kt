package com.elderlauncher.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.elderlauncher.data.model.InitProgressState
import com.elderlauncher.ui.components.GoldBlockTitle
import com.elderlauncher.ui.components.StoneEmeraldPanel
import com.elderlauncher.ui.theme.AmberGold
import com.elderlauncher.ui.theme.EmeraldButtonBottom
import com.elderlauncher.ui.theme.EmeraldButtonTop
import com.elderlauncher.ui.theme.ForestBgDeep
import com.elderlauncher.ui.theme.NeonEmerald
import com.elderlauncher.ui.theme.StoneDark
import com.elderlauncher.ui.theme.StoneLight
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * 100% real Jetpack Compose Splash Screen:
 * - Clean, text-free waterfall voxel forest background (`img_splash_bg`)
 * - Real sandstone-brick & emerald corner frame (`StoneEmeraldPanel`)
 * - Real app icon badge + BETA pill + `ELDER LAUNCHER BETA` title
 * - Real animated emerald progress bar driven by actual startup initialization steps
 * - Real `Made by Hamid` / `Made in Pakistan` credits with vector Pakistan flag
 */
@Composable
fun SplashScreen(
    initState: InitProgressState,
    onFinished: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = initState.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "splash_init_progress"
    )
    val percent = (animatedProgress * 100f).roundToInt().coerceIn(0, 100)

    LaunchedEffect(initState.completed) {
        if (initState.completed) {
            delay(360L)
            onFinished()
        }
    }

    StoneEmeraldPanel(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (initState.completed) onFinished() }
            )
            .testTag("splash_screen"),
        showCornerGems = true,
        showVineAccents = true,
        backgroundColor = ForestBgDeep,
        contentPadding = 0.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Clean text-free, bar-free Minecraft waterfall valley background
            Image(
                painter = painterResource(id = R.drawable.bg_minecraft_waterfall),
                contentDescription = "Sunlit Minecraft waterfall valley background",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Subtle dark emerald scrim for crisp text & progress bar contrast
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x55061812),
                                Color(0x22061812),
                                Color(0xAA061812),
                                Color(0xE804120D)
                            )
                        )
                    )
            )

            // Centerpiece logo, title, and live progress bar
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_elder_logo_beta),
                    contentDescription = "Elder Launcher Beta logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(134.dp)
                        .clip(RoundedCornerShape(26.dp))
                )

                Spacer(modifier = Modifier.height(18.dp))

                GoldBlockTitle(
                    text = "ELDER LAUNCHER",
                    fontSize = 27.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                GoldBlockTitle(
                    text = "BETA",
                    fontSize = 19.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(54.dp))

                Text(
                    text = "${initState.statusText}  $percent%",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                    color = StoneLight,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("splash_status_text")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Real animated stone-framed emerald progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xCC221E19))
                        .border(2.5.dp, StoneLight, RoundedCornerShape(6.dp))
                        .padding(3.dp)
                        .testTag("splash_progress_bar")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction = animatedProgress.coerceAtLeast(0.03f))
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(EmeraldButtonBottom, EmeraldButtonTop, NeonEmerald)
                                )
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(Color(0x66FFFFFF))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = initState.detailText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD5EDE0),
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }

            // Bottom credits matching user branding
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "Made by Hamid",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                    color = Color(0xFFF3EFE6),
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Made in Pakistan",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                        color = AmberGold,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Image(
                        painter = painterResource(id = R.drawable.ic_pakistan_flag),
                        contentDescription = "Pakistan flag",
                        modifier = Modifier
                            .size(width = 22.dp, height = 14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .border(0.8.dp, StoneDark, RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}
