package com.elderlauncher.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import com.elderlauncher.R
import com.elderlauncher.data.model.CapePreset
import com.elderlauncher.data.model.SkinModel
import com.elderlauncher.data.model.SkinPreset
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real-time textured 3D voxel Minecraft character renderer supporting:
 * - Authentic Steve (4px Classic arms) & Alex (3px Slim arms) proportions
 * - Real 64×64 and legacy 64×32 Minecraft skin `.png` UV texture sampling
 * - Outer overlay layers (hat, jacket, sleeves, pants) toggled cleanly
 * - Real 3D cape geometry sampling custom cape `.png` textures (64×32 UV or full bitmap)
 *   as well as verbatim upstream Cubiq `assets/capes/` PNG textures and `elder_beta.png`
 * - Painter's-algorithm depth sorting with directional voxel shading
 */
@Composable
fun MinecraftCharacterStage(
    preset: SkinPreset,
    customSkinBitmap: Bitmap?,
    skinModel: SkinModel,
    capePreset: CapePreset,
    customCapeBitmap: Bitmap?,
    angleDegrees: Float,
    showOverlayLayer: Boolean = true,
    zoomScale: Float = 1.0f,
    showIndoorStageBackdrop: Boolean = false,
    showGrassTufts: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedSkinBitmap = remember(preset.id, customSkinBitmap) {
        if (customSkinBitmap != null && !customSkinBitmap.isRecycled) {
            customSkinBitmap
        } else {
            loadPresetSkinBitmap(context, preset)
        }
    }
    val flutterTransition = rememberInfiniteTransition(label = "cape_flutter")
    val capeFlutterOffset by flutterTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cape_flutter_tilt"
    )
    val builtInCapeBitmap = remember(capePreset.id) {
        loadBuiltInCapeBitmap(context, capePreset.id)
    }
    val activeCapeBitmap = remember(customCapeBitmap, builtInCapeBitmap, capePreset.isNone) {
        when {
            customCapeBitmap != null && !customCapeBitmap.isRecycled -> customCapeBitmap
            capePreset.isNone -> null
            else -> builtInCapeBitmap
        }
    }

    val modelParts = remember(resolvedSkinBitmap, skinModel, showOverlayLayer) {
        buildCharacterParts(resolvedSkinBitmap, skinModel, showOverlayLayer)
    }
    val capePart = remember(activeCapeBitmap, capePreset) {
        if (customCapeBitmap != null || !capePreset.isNone) {
            buildCapeBox(activeCapeBitmap, capePreset)
        } else null
    }

    Canvas(modifier = modifier) {
        if (showIndoorStageBackdrop) {
            drawIndoorDressingRoomBackdrop()
        }

        val cx = size.width / 2f
        val safeZoom = zoomScale.coerceIn(0.68f, 1.50f)
        val baseScale = minOf(size.height / 42f, size.width / 26f).coerceAtLeast(3.2f)
        val scale = baseScale * safeZoom
        val groundY = if (showIndoorStageBackdrop) size.height * 0.77f else size.height * 0.80f

        val yawRad = Math.toRadians(angleDegrees.toDouble())
        val pitchRad = Math.toRadians(-9.0)
        val cosY = cos(yawRad).toFloat()
        val sinY = sin(yawRad).toFloat()
        val cosP = cos(pitchRad).toFloat()
        val sinP = sin(pitchRad).toFloat()

        // Pixel-textured isometric grass & dirt block pedestal
        val pedW = scale * 16.5f
        val pedH = scale * 4.4f
        val pedTopY = groundY + scale * 0.35f
        val pedHalfDepth = scale * 2.5f

        // Ground shadow beneath the floating/seated dirt pedestal
        drawOval(
            color = Color(0x4005160E),
            topLeft = Offset(cx - pedW * 0.54f, pedTopY + pedH + scale * 0.4f),
            size = Size(pedW * 1.08f, scale * 3.8f)
        )

        val topDiamond = Path().apply {
            moveTo(cx, pedTopY - pedHalfDepth)
            lineTo(cx + pedW * 0.5f, pedTopY)
            lineTo(cx, pedTopY + pedHalfDepth)
            lineTo(cx - pedW * 0.5f, pedTopY)
            close()
        }
        drawPath(topDiamond, Color(0xFF6AB844))
        // Subtle pixel grass sheen on top face
        val innerDiamond = Path().apply {
            moveTo(cx, pedTopY - pedHalfDepth * 0.72f)
            lineTo(cx + pedW * 0.36f, pedTopY)
            lineTo(cx, pedTopY + pedHalfDepth * 0.72f)
            lineTo(cx - pedW * 0.36f, pedTopY)
            close()
        }
        drawPath(innerDiamond, Color(0xFF7FCC50))

        // Left dirt face
        val leftPed = Path().apply {
            moveTo(cx - pedW * 0.5f, pedTopY)
            lineTo(cx, pedTopY + pedHalfDepth)
            lineTo(cx, pedTopY + pedHalfDepth + pedH)
            lineTo(cx - pedW * 0.5f, pedTopY + pedH)
            close()
        }
        drawPath(leftPed, Color(0xFF7B5434))
        // Right dirt face (shaded)
        val rightPed = Path().apply {
            moveTo(cx + pedW * 0.5f, pedTopY)
            lineTo(cx, pedTopY + pedHalfDepth)
            lineTo(cx, pedTopY + pedHalfDepth + pedH)
            lineTo(cx + pedW * 0.5f, pedTopY + pedH)
            close()
        }
        drawPath(rightPed, Color(0xFF5B3B22))

        // Pixelated grass overhang + dirt speckles along pedestal faces
        val segs = 8
        for (i in 0 until segs) {
            val t0 = i.toFloat() / segs
            val t1 = (i + 1).toFloat() / segs
            val lipH = scale * (0.75f + if (i % 2 == 0) 0.35f else 0f + if (i % 3 == 0) 0.25f else 0f)
            // Left face grass rim
            val lx0 = (cx - pedW * 0.5f) + (pedW * 0.5f) * t0
            val ly0 = pedTopY + pedHalfDepth * t0
            val lx1 = (cx - pedW * 0.5f) + (pedW * 0.5f) * t1
            val ly1 = pedTopY + pedHalfDepth * t1
            drawPath(
                Path().apply {
                    moveTo(lx0, ly0); lineTo(lx1, ly1)
                    lineTo(lx1, ly1 + lipH); lineTo(lx0, ly0 + lipH)
                    close()
                },
                if (i % 2 == 0) Color(0xFF5FA838) else Color(0xFF52942E)
            )
            // Right face grass rim
            val rx0 = cx + (pedW * 0.5f) * t0
            val ry0 = pedTopY + pedHalfDepth * (1f - t0)
            val rx1 = cx + (pedW * 0.5f) * t1
            val ry1 = pedTopY + pedHalfDepth * (1f - t1)
            val rLipH = scale * (0.75f + if (i % 2 == 1) 0.35f else 0f)
            drawPath(
                Path().apply {
                    moveTo(rx0, ry0); lineTo(rx1, ry1)
                    lineTo(rx1, ry1 + rLipH); lineTo(rx0, ry0 + rLipH)
                    close()
                },
                if (i % 2 == 0) Color(0xFF4A852A) else Color(0xFF3E7022)
            )
            // Dirt noise blocks
            if (i % 2 == 0) {
                val dy = pedH * (0.42f + (i % 3) * 0.16f)
                drawRect(Color(0xFF634127), Offset(lx0, ly0 + dy), Size(scale * 1.1f, scale * 0.9f))
                drawRect(Color(0xFF4A2F1B), Offset(rx0, ry0 + dy * 0.9f), Size(scale * 1.1f, scale * 0.9f))
            } else {
                val dy = pedH * (0.60f - (i % 3) * 0.12f)
                drawRect(Color(0xFF8C623E), Offset(lx0, ly0 + dy), Size(scale * 0.95f, scale * 0.85f))
                drawRect(Color(0xFF6B482C), Offset(rx0, ry0 + dy * 1.05f), Size(scale * 0.9f, scale * 0.8f))
            }
        }

        // Small grass tufts around corners matching reference pedestal
        if (showGrassTufts) {
            val tuftColor = Color(0xFF4D912C)
            val tuftLight = Color(0xFF77C446)
            listOf(
                Offset(cx - pedW * 0.36f, pedTopY - scale * 0.4f),
                Offset(cx + pedW * 0.34f, pedTopY - scale * 0.35f),
                Offset(cx - pedW * 0.24f, pedTopY + pedHalfDepth * 0.32f),
                Offset(cx + pedW * 0.26f, pedTopY + pedHalfDepth * 0.28f)
            ).forEachIndexed { idx, base ->
                val bladeW = scale * 0.28f
                val bladeH = scale * (1.25f + (idx % 2) * 0.4f)
                drawRect(tuftColor, Offset(base.x - bladeW * 1.5f, base.y - bladeH * 0.85f), Size(bladeW, bladeH * 0.85f))
                drawRect(tuftLight, Offset(base.x - bladeW * 0.2f, base.y - bladeH), Size(bladeW, bladeH))
                drawRect(tuftColor, Offset(base.x + bladeW * 1.1f, base.y - bladeH * 0.72f), Size(bladeW, bladeH * 0.72f))
            }
        }

        // Character contact shadow
        drawOval(
            color = Color(0x4E000000),
            topLeft = Offset(cx - scale * 5.2f, pedTopY - scale * 1.05f),
            size = Size(scale * 10.4f, scale * 2.15f)
        )

        data class ProjectedVec(val x: Float, val y: Float, val z: Float)
        fun project(vx: Float, vy: Float, vz: Float): ProjectedVec {
            // Rotate around Y (yaw), then slight X tilt (pitch)
            val rx = vx * cosY + vz * sinY
            val rz0 = -vx * sinY + vz * cosY
            val ry = vy * cosP - rz0 * sinP
            val rz = vy * sinP + rz0 * cosP
            return ProjectedVec(
                x = cx + rx * scale,
                y = groundY - ry * scale,
                z = rz
            )
        }

        // Collect whole textured 3D faces with average Z depth for painter's sorting.
        data class RenderQuad(
            val p0: ProjectedVec,
            val p1: ProjectedVec,
            val p2: ProjectedVec,
            val p3: ProjectedVec,
            val depth: Float,
            val texture: FaceGrid,
            val shade: Float
        )

        val quads = ArrayList<RenderQuad>(96)
        val allBoxes = if (capePart != null) modelParts + capePart else modelParts

        allBoxes.forEach { box ->
            val x0 = box.cx - box.w / 2f
            val x1 = box.cx + box.w / 2f
            val y0 = box.cy - box.h / 2f
            val y1 = box.cy + box.h / 2f
            val z0 = box.cz - box.d / 2f
            val z1 = box.cz + box.d / 2f

            fun emitFace(
                facePixels: FaceGrid?,
                shade: Float,
                nx: Float, ny: Float, nz: Float,
                cornerFn: (u: Float, v: Float) -> Triple<Float, Float, Float>
            ) {
                if (facePixels == null) return
                // Backface culling in rotated view space
                val rnz0 = -nx * sinY + nz * cosY
                val rnz = ny * sinP + rnz0 * cosP
                if (rnz <= -0.02f) return

                val c0 = cornerFn(0f, 0f)
                val c1 = cornerFn(1f, 0f)
                val c2 = cornerFn(1f, 1f)
                val c3 = cornerFn(0f, 1f)
                val p0 = project(c0.first, c0.second, c0.third)
                val p1 = project(c1.first, c1.second, c1.third)
                val p2 = project(c2.first, c2.second, c2.third)
                val p3 = project(c3.first, c3.second, c3.third)
                val depth = (p0.z + p1.z + p2.z + p3.z) * 0.25f + box.depthBias
                quads.add(RenderQuad(p0, p1, p2, p3, depth, facePixels, shade))
            }

            // Optional slight backward tilt with subtle animated flutter for cape
            val capeTilt = if (box.tiltZPerUnitY > 0f) box.tiltZPerUnitY + capeFlutterOffset else 0f
            fun tilt(x: Float, y: Float, z: Float): Triple<Float, Float, Float> {
                return if (capeTilt == 0f) Triple(x, y, z)
                else Triple(x, y, z - (y1 - y) * capeTilt)
            }

            // Front (+Z)
            emitFace(box.front, 1.00f, 0f, 0f, 1f) { u, v ->
                tilt(x0 + (x1 - x0) * u, y1 - (y1 - y0) * v, z1)
            }
            // Back (-Z)
            emitFace(box.back, 0.88f, 0f, 0f, -1f) { u, v ->
                tilt(x1 - (x1 - x0) * u, y1 - (y1 - y0) * v, z0)
            }
            // Right (+X)
            emitFace(box.right, 0.82f, 1f, 0f, 0f) { u, v ->
                tilt(x1, y1 - (y1 - y0) * v, z1 - (z1 - z0) * u)
            }
            // Left (-X)
            emitFace(box.left, 0.82f, -1f, 0f, 0f) { u, v ->
                tilt(x0, y1 - (y1 - y0) * v, z0 + (z1 - z0) * u)
            }
            // Top (+Y)
            emitFace(box.top, 1.05f, 0f, 1f, 0f) { u, v ->
                tilt(x0 + (x1 - x0) * u, y1, z0 + (z1 - z0) * v)
            }
            // Bottom (-Y)
            emitFace(box.bottom, 0.68f, 0f, -1f, 0f) { u, v ->
                tilt(x0 + (x1 - x0) * u, y0, z1 - (z1 - z0) * v)
            }
        }

        quads.sortBy { it.depth }
        val androidCanvas = drawContext.canvas.nativeCanvas
        val texturePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isFilterBitmap = false
            isDither = false
        }
        val vertices = FloatArray(8)
        val shadeFilters = mutableMapOf<Float, ColorMatrixColorFilter>()
        for (q in quads) {
            vertices[0] = q.p0.x
            vertices[1] = q.p0.y
            vertices[2] = q.p1.x
            vertices[3] = q.p1.y
            vertices[4] = q.p3.x
            vertices[5] = q.p3.y
            vertices[6] = q.p2.x
            vertices[7] = q.p2.y
            texturePaint.colorFilter = shadeFilters.getOrPut(q.shade) {
                ColorMatrixColorFilter(
                    floatArrayOf(
                        q.shade, 0f, 0f, 0f, 0f,
                        0f, q.shade, 0f, 0f, 0f,
                        0f, 0f, q.shade, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            androidCanvas.drawBitmapMesh(q.texture.bitmap, 1, 1, vertices, 0, null, 0, texturePaint)
        }
    }
}

private class FaceGrid(val w: Int, val h: Int, val pixels: IntArray) {
    val bitmap: Bitmap by lazy(LazyThreadSafetyMode.NONE) {
        Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }
}

private class VoxelBox(
    val cx: Float,
    val cy: Float,
    val cz: Float,
    val w: Float,
    val h: Float,
    val d: Float,
    val front: FaceGrid?,
    val back: FaceGrid?,
    val left: FaceGrid?,
    val right: FaceGrid?,
    val top: FaceGrid?,
    val bottom: FaceGrid?,
    val depthBias: Float = 0f,
    val tiltZPerUnitY: Float = 0f
)

private fun sampleUvRegion(
    bitmap: Bitmap,
    u: Int,
    v: Int,
    w: Int,
    h: Int,
    mirrorX: Boolean = false
): FaceGrid {
    val scaleX = bitmap.width / 64f
    val scaleY = if (bitmap.height == bitmap.width / 2) bitmap.height / 32f else bitmap.height / 64f
    val out = IntArray(w * h)
    for (row in 0 until h) {
        val py = ((v + row + 0.5f) * scaleY).toInt().coerceIn(0, bitmap.height - 1)
        for (col in 0 until w) {
            val srcCol = if (mirrorX) (w - 1 - col) else col
            val px = ((u + srcCol + 0.5f) * scaleX).toInt().coerceIn(0, bitmap.width - 1)
            out[row * w + col] = bitmap.getPixel(px, py)
        }
    }
    return FaceGrid(w, h, out)
}

private fun sampleFullBitmap(bitmap: Bitmap, w: Int, h: Int): FaceGrid {
    val out = IntArray(w * h)
    for (row in 0 until h) {
        val py = ((row + 0.5f) * bitmap.height / h).toInt().coerceIn(0, bitmap.height - 1)
        for (col in 0 until w) {
            val px = ((col + 0.5f) * bitmap.width / w).toInt().coerceIn(0, bitmap.width - 1)
            out[row * w + col] = bitmap.getPixel(px, py)
        }
    }
    return FaceGrid(w, h, out)
}

private fun solidFace(w: Int, h: Int, color: Color): FaceGrid {
    val argb = color.toArgb()
    return FaceGrid(w, h, IntArray(w * h) { argb })
}

private fun buildCharacterParts(
    skin: Bitmap,
    model: SkinModel,
    showOverlay: Boolean
): List<VoxelBox> {
    val isModern64x64 = skin.height >= skin.width * 0.9f
    val armW = if (model == SkinModel.SLIM) 3 else 4
    val armOffsetX = 4f + armW / 2f

    val parts = mutableListOf<VoxelBox>()

    // Head (8×8×8, centered at Y=28)
    parts.add(
        VoxelBox(
            cx = 0f, cy = 28f, cz = 0f, w = 8f, h = 8f, d = 8f,
            front = sampleUvRegion(skin, 8, 8, 8, 8),
            back = sampleUvRegion(skin, 24, 8, 8, 8),
            left = sampleUvRegion(skin, 16, 8, 8, 8),
            right = sampleUvRegion(skin, 0, 8, 8, 8),
            top = sampleUvRegion(skin, 8, 0, 8, 8),
            bottom = sampleUvRegion(skin, 16, 0, 8, 8)
        )
    )
    // Torso (8×12×4, centered at Y=18)
    parts.add(
        VoxelBox(
            cx = 0f, cy = 18f, cz = 0f, w = 8f, h = 12f, d = 4f,
            front = sampleUvRegion(skin, 20, 20, 8, 12),
            back = sampleUvRegion(skin, 32, 20, 8, 12),
            left = sampleUvRegion(skin, 28, 20, 4, 12),
            right = sampleUvRegion(skin, 16, 20, 4, 12),
            top = sampleUvRegion(skin, 20, 16, 8, 4),
            bottom = sampleUvRegion(skin, 28, 16, 8, 4)
        )
    )
    // Right Arm (viewer's left at -X)
    parts.add(
        VoxelBox(
            cx = -armOffsetX, cy = 18f, cz = 0f, w = armW.toFloat(), h = 12f, d = 4f,
            front = sampleUvRegion(skin, 44, 20, armW, 12),
            back = sampleUvRegion(skin, 44 + armW + 4, 20, armW, 12),
            left = sampleUvRegion(skin, 44 + armW, 20, 4, 12),
            right = sampleUvRegion(skin, 40, 20, 4, 12),
            top = sampleUvRegion(skin, 44, 16, armW, 4),
            bottom = sampleUvRegion(skin, 44 + armW, 16, armW, 4)
        )
    )
    // Left Arm (viewer's right at +X)
    if (isModern64x64) {
        parts.add(
            VoxelBox(
                cx = armOffsetX, cy = 18f, cz = 0f, w = armW.toFloat(), h = 12f, d = 4f,
                front = sampleUvRegion(skin, 36, 52, armW, 12),
                back = sampleUvRegion(skin, 36 + armW + 4, 52, armW, 12),
                left = sampleUvRegion(skin, 36 + armW, 52, 4, 12),
                right = sampleUvRegion(skin, 32, 52, 4, 12),
                top = sampleUvRegion(skin, 36, 48, armW, 4),
                bottom = sampleUvRegion(skin, 36 + armW, 48, armW, 4)
            )
        )
    } else {
        parts.add(
            VoxelBox(
                cx = armOffsetX, cy = 18f, cz = 0f, w = armW.toFloat(), h = 12f, d = 4f,
                front = sampleUvRegion(skin, 44, 20, armW, 12, mirrorX = true),
                back = sampleUvRegion(skin, 44 + armW + 4, 20, armW, 12, mirrorX = true),
                left = sampleUvRegion(skin, 40, 20, 4, 12, mirrorX = true),
                right = sampleUvRegion(skin, 44 + armW, 20, 4, 12, mirrorX = true),
                top = sampleUvRegion(skin, 44, 16, armW, 4, mirrorX = true),
                bottom = sampleUvRegion(skin, 44 + armW, 16, armW, 4, mirrorX = true)
            )
        )
    }
    // Right Leg (viewer's left at -2)
    parts.add(
        VoxelBox(
            cx = -2f, cy = 6f, cz = 0f, w = 4f, h = 12f, d = 4f,
            front = sampleUvRegion(skin, 4, 20, 4, 12),
            back = sampleUvRegion(skin, 12, 20, 4, 12),
            left = sampleUvRegion(skin, 8, 20, 4, 12),
            right = sampleUvRegion(skin, 0, 20, 4, 12),
            top = sampleUvRegion(skin, 4, 16, 4, 4),
            bottom = sampleUvRegion(skin, 8, 16, 4, 4)
        )
    )
    // Left Leg (viewer's right at +2)
    if (isModern64x64) {
        parts.add(
            VoxelBox(
                cx = 2f, cy = 6f, cz = 0f, w = 4f, h = 12f, d = 4f,
                front = sampleUvRegion(skin, 20, 52, 4, 12),
                back = sampleUvRegion(skin, 28, 52, 4, 12),
                left = sampleUvRegion(skin, 24, 52, 4, 12),
                right = sampleUvRegion(skin, 16, 52, 4, 12),
                top = sampleUvRegion(skin, 20, 48, 4, 4),
                bottom = sampleUvRegion(skin, 24, 48, 4, 4)
            )
        )
    } else {
        parts.add(
            VoxelBox(
                cx = 2f, cy = 6f, cz = 0f, w = 4f, h = 12f, d = 4f,
                front = sampleUvRegion(skin, 4, 20, 4, 12, mirrorX = true),
                back = sampleUvRegion(skin, 12, 20, 4, 12, mirrorX = true),
                left = sampleUvRegion(skin, 0, 20, 4, 12, mirrorX = true),
                right = sampleUvRegion(skin, 8, 20, 4, 12, mirrorX = true),
                top = sampleUvRegion(skin, 4, 16, 4, 4, mirrorX = true),
                bottom = sampleUvRegion(skin, 8, 16, 4, 4, mirrorX = true)
            )
        )
    }

    if (showOverlay) {
        // Hat layer
        parts.add(
            VoxelBox(
                cx = 0f, cy = 28f, cz = 0f, w = 8.9f, h = 8.9f, d = 8.9f,
                front = sampleUvRegion(skin, 40, 8, 8, 8),
                back = sampleUvRegion(skin, 56, 8, 8, 8),
                left = sampleUvRegion(skin, 48, 8, 8, 8),
                right = sampleUvRegion(skin, 32, 8, 8, 8),
                top = sampleUvRegion(skin, 40, 0, 8, 8),
                bottom = sampleUvRegion(skin, 48, 0, 8, 8),
                depthBias = 0.25f
            )
        )
        if (isModern64x64) {
            // Jacket overlay
            parts.add(
                VoxelBox(
                    cx = 0f, cy = 18f, cz = 0f, w = 8.5f, h = 12.5f, d = 4.5f,
                    front = sampleUvRegion(skin, 20, 36, 8, 12),
                    back = sampleUvRegion(skin, 32, 36, 8, 12),
                    left = sampleUvRegion(skin, 28, 36, 4, 12),
                    right = sampleUvRegion(skin, 16, 36, 4, 12),
                    top = sampleUvRegion(skin, 20, 32, 8, 4),
                    bottom = sampleUvRegion(skin, 28, 32, 8, 4),
                    depthBias = 0.2f
                )
            )
            // Right Sleeve overlay (40,36)
            parts.add(
                VoxelBox(
                    cx = -armOffsetX, cy = 18f, cz = 0f, w = armW + 0.45f, h = 12.45f, d = 4.45f,
                    front = sampleUvRegion(skin, 44, 36, armW, 12),
                    back = sampleUvRegion(skin, 44 + armW + 4, 36, armW, 12),
                    left = sampleUvRegion(skin, 44 + armW, 36, 4, 12),
                    right = sampleUvRegion(skin, 40, 36, 4, 12),
                    top = sampleUvRegion(skin, 44, 32, armW, 4),
                    bottom = sampleUvRegion(skin, 44 + armW, 32, armW, 4),
                    depthBias = 0.18f
                )
            )
            // Left Sleeve overlay (48,52)
            parts.add(
                VoxelBox(
                    cx = armOffsetX, cy = 18f, cz = 0f, w = armW + 0.45f, h = 12.45f, d = 4.45f,
                    front = sampleUvRegion(skin, 52, 52, armW, 12),
                    back = sampleUvRegion(skin, 52 + armW + 4, 52, armW, 12),
                    left = sampleUvRegion(skin, 52 + armW, 52, 4, 12),
                    right = sampleUvRegion(skin, 48, 52, 4, 12),
                    top = sampleUvRegion(skin, 52, 48, armW, 4),
                    bottom = sampleUvRegion(skin, 52 + armW, 48, armW, 4),
                    depthBias = 0.18f
                )
            )
            // Right Pants overlay (0,36)
            parts.add(
                VoxelBox(
                    cx = -2f, cy = 6f, cz = 0f, w = 4.45f, h = 12.45f, d = 4.45f,
                    front = sampleUvRegion(skin, 4, 36, 4, 12),
                    back = sampleUvRegion(skin, 12, 36, 4, 12),
                    left = sampleUvRegion(skin, 8, 36, 4, 12),
                    right = sampleUvRegion(skin, 0, 36, 4, 12),
                    top = sampleUvRegion(skin, 4, 32, 4, 4),
                    bottom = sampleUvRegion(skin, 8, 32, 4, 4),
                    depthBias = 0.16f
                )
            )
            // Left Pants overlay (0,52)
            parts.add(
                VoxelBox(
                    cx = 2f, cy = 6f, cz = 0f, w = 4.45f, h = 12.45f, d = 4.45f,
                    front = sampleUvRegion(skin, 4, 52, 4, 12),
                    back = sampleUvRegion(skin, 12, 52, 4, 12),
                    left = sampleUvRegion(skin, 8, 52, 4, 12),
                    right = sampleUvRegion(skin, 0, 52, 4, 12),
                    top = sampleUvRegion(skin, 4, 48, 4, 4),
                    bottom = sampleUvRegion(skin, 8, 48, 4, 4),
                    depthBias = 0.16f
                )
            )
        }
    }
    return parts
}

private val presetSkinCache = android.util.LruCache<String, Bitmap>(16)
private val builtInCapeCache = android.util.LruCache<String, Bitmap>(16)
private val builtInCapeThumbCache = android.util.LruCache<String, Bitmap>(16)
private val frontCharacterThumbCache = android.util.LruCache<String, Bitmap>(24)

/**
 * Resolves the crisp 64×64 UV skin bitmap for a built-in preset from bundled assets
 * (`steve`, `alex`, `elder_adventurer`, `noor`, `ari`, `sunny`, `efe`), falling back
 * to the procedural UV generator for secondary presets (`cyber`, `nether`).
 */
fun loadPresetSkinBitmap(context: android.content.Context, preset: SkinPreset): Bitmap {
    presetSkinCache.get(preset.id)?.takeUnless(Bitmap::isRecycled)?.let { return it }
    val assetPath = when (preset.id) {
        "preset_steve" -> "skins/steve.png"
        "preset_alex" -> "skins/alex.png"
        "preset_emerald" -> "skins/elder_adventurer.png"
        "preset_noor" -> "skins/noor.png"
        "preset_ari" -> "skins/ari.png"
        "preset_sunny" -> "skins/sunny.png"
        "preset_efe" -> "skins/efe.png"
        "preset_kai" -> "skins/kai.png"
        "preset_makena" -> "skins/makena.png"
        "preset_zuri" -> "skins/zuri.png"
        else -> null
    }
    val bmp = assetPath?.let { loadAssetBitmap(context, it) } ?: buildProceduralSkinBitmap(preset)
    presetSkinCache.put(preset.id, bmp)
    return bmp
}

/**
 * Loads the verbatim 64×32 UV cape sheet from `assets/capes/` (9 upstream Cubiq-Launcher
 * capes + preserved Elder Launcher `elder_beta.png`), falling back to `R.drawable.cape_elder_beta`
 * only for `cape_emerald`.
 */
fun loadBuiltInCapeBitmap(context: android.content.Context, capeId: String): Bitmap? {
    builtInCapeCache.get(capeId)?.takeUnless(Bitmap::isRecycled)?.let { return it }
    val assetPath = when (capeId) {
        "cape_emerald", "cape_obsidian" -> "capes/elder_beta.png"
        "cape_crimson" -> "capes/migrator.png"
        "cape_gold" -> "capes/15th_anniversary.png"
        "cape_cherry" -> "capes/cherry.png"
        "cape_vanilla" -> "capes/vanilla.png"
        "cape_sapphire", "cape_minecon_2011" -> "capes/minecon_2011.png"
        "cape_minecon_2012" -> "capes/minecon_2012.png"
        "cape_minecon_2013" -> "capes/minecon_2013.png"
        "cape_minecon_2015" -> "capes/minecon_2015.png"
        "cape_minecon_2016" -> "capes/minecon_2016.png"
        else -> null
    }
    val fromAsset = assetPath?.let { loadAssetBitmap(context, it) }
    val resolved = fromAsset ?: if (capeId == "cape_emerald" || capeId == "cape_obsidian") {
        runCatching {
            BitmapFactory.decodeResource(
                context.resources,
                R.drawable.cape_elder_beta,
                BitmapFactory.Options().apply { inScaled = false }
            )
        }.getOrNull()
    } else null
    if (resolved != null) builtInCapeCache.put(capeId, resolved)
    return resolved
}

/**
 * Extracts a crisp 10×16 front cape thumbnail directly in memory from a verbatim 64×32
 * UV cape sheet (without altering the source asset on disk).
 */
fun loadBuiltInCapeThumbnailBitmap(context: android.content.Context, capeId: String): Bitmap? {
    builtInCapeThumbCache.get(capeId)?.takeUnless(Bitmap::isRecycled)?.let { return it }
    val sheet = loadBuiltInCapeBitmap(context, capeId) ?: return null
    val thumb = if (sheet.width >= 11 && sheet.height >= 17 && sheet.height == sheet.width / 2) {
        val sx = sheet.width / 64f
        val sy = sheet.height / 32f
        val x = (1 * sx).toInt().coerceIn(0, sheet.width - 1)
        val y = (1 * sy).toInt().coerceIn(0, sheet.height - 1)
        val w = (10 * sx).toInt().coerceIn(1, sheet.width - x)
        val h = (16 * sy).toInt().coerceIn(1, sheet.height - y)
        runCatching { Bitmap.createBitmap(sheet, x, y, w, h) }.getOrNull() ?: sheet
    } else {
        sheet
    }
    builtInCapeThumbCache.put(capeId, thumb)
    return thumb
}

/**
 * Composites a crisp 16×32 front-facing character sprite directly from a 64×64 (or 64×32)
 * Minecraft skin UV sheet, including outer overlay layers (hat, jacket, sleeves, pants).
 */
fun buildFrontCharacterThumbnailBitmap(skin: Bitmap, model: SkinModel): Bitmap {
    val cacheKey = "${System.identityHashCode(skin)}_${skin.generationId}_${model.name}"
    frontCharacterThumbCache.get(cacheKey)?.takeUnless(Bitmap::isRecycled)?.let { return it }
    val out = Bitmap.createBitmap(16, 32, Bitmap.Config.ARGB_8888)
    out.eraseColor(android.graphics.Color.TRANSPARENT)
    val isModern = skin.height >= skin.width * 0.9f
    val armW = if (model == SkinModel.SLIM) 3 else 4
    val scaleX = skin.width / 64f
    val scaleY = if (skin.height == skin.width / 2) skin.height / 32f else skin.height / 64f

    fun blit(su: Int, sv: Int, sw: Int, sh: Int, dx: Int, dy: Int, mirrorX: Boolean = false, overlay: Boolean = false) {
        for (row in 0 until sh) {
            val py = ((sv + row + 0.5f) * scaleY).toInt().coerceIn(0, skin.height - 1)
            for (col in 0 until sw) {
                val sc = if (mirrorX) (sw - 1 - col) else col
                val px = ((su + sc + 0.5f) * scaleX).toInt().coerceIn(0, skin.width - 1)
                val color = skin.getPixel(px, py)
                val alpha = android.graphics.Color.alpha(color)
                if (alpha == 0) continue
                val tx = dx + col
                val ty = dy + row
                if (tx in 0 until 16 && ty in 0 until 32) {
                    if (!overlay || alpha == 255) {
                        out.setPixel(tx, ty, color)
                    } else {
                        val dst = out.getPixel(tx, ty)
                        val a = alpha / 255f
                        val inv = 1f - a
                        val r = (android.graphics.Color.red(color) * a + android.graphics.Color.red(dst) * inv).toInt().coerceIn(0, 255)
                        val g = (android.graphics.Color.green(color) * a + android.graphics.Color.green(dst) * inv).toInt().coerceIn(0, 255)
                        val b = (android.graphics.Color.blue(color) * a + android.graphics.Color.blue(dst) * inv).toInt().coerceIn(0, 255)
                        out.setPixel(tx, ty, android.graphics.Color.argb(255, r, g, b))
                    }
                }
            }
        }
    }

    val rightArmX = if (model == SkinModel.SLIM) 1 else 0
    val leftArmX = 12
    // Base layers
    blit(8, 8, 8, 8, 4, 0)                      // Head
    blit(20, 20, 8, 12, 4, 8)                   // Torso
    blit(44, 20, armW, 12, rightArmX, 8)        // Right arm (viewer left)
    if (isModern) {
        blit(36, 52, armW, 12, leftArmX, 8)     // Left arm (viewer right)
        blit(20, 52, 4, 12, 8, 20)              // Left leg
    } else {
        blit(44, 20, armW, 12, leftArmX, 8, mirrorX = true)
        blit(4, 20, 4, 12, 8, 20, mirrorX = true)
    }
    blit(4, 20, 4, 12, 4, 20)                   // Right leg

    // Overlay layers
    blit(40, 8, 8, 8, 4, 0, overlay = true)     // Hat
    if (isModern) {
        blit(20, 36, 8, 12, 4, 8, overlay = true)             // Jacket
        blit(44, 36, armW, 12, rightArmX, 8, overlay = true)  // Right sleeve
        blit(52, 52, armW, 12, leftArmX, 8, overlay = true)   // Left sleeve
        blit(4, 36, 4, 12, 4, 20, overlay = true)             // Right pants
        blit(4, 52, 4, 12, 8, 20, overlay = true)             // Left pants
    }
    frontCharacterThumbCache.put(cacheKey, out)
    return out
}

private fun loadAssetBitmap(context: android.content.Context, assetPath: String): Bitmap? {
    return runCatching {
        context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(
                stream,
                null,
                BitmapFactory.Options().apply { inScaled = false }
            )
        }
    }.getOrNull()
}

private fun buildCapeBox(capeBitmap: Bitmap?, preset: CapePreset): VoxelBox {
    val isStandardCapeSheet = capeBitmap != null && capeBitmap.width == 64 && capeBitmap.height == 32
    val backFace: FaceGrid
    val frontFace: FaceGrid
    val edgeColor: Color = if (preset.isNone) Color(0xFF1A3A2B) else preset.primaryColor

    if (capeBitmap != null) {
        if (isStandardCapeSheet) {
            backFace = sampleUvRegion(capeBitmap, 1, 1, 10, 16)
            val sampledFront = sampleUvRegion(capeBitmap, 12, 1, 10, 16)
            val hasOpaqueFront = sampledFront.pixels.any { android.graphics.Color.alpha(it) > 0 }
            frontFace = if (hasOpaqueFront) sampledFront else backFace
        } else {
            val sampled = sampleFullBitmap(capeBitmap, 10, 16)
            backFace = sampled
            frontFace = sampled
        }
    } else {
        val pixels = IntArray(10 * 16) { preset.primaryColor.toArgb() }
        val accentArgb = preset.accentColor.toArgb()
        for (y in 4..10) {
            for (x in 3..6) {
                pixels[y * 10 + x] = accentArgb
            }
        }
        backFace = FaceGrid(10, 16, pixels)
        frontFace = FaceGrid(10, 16, pixels)
    }

    return VoxelBox(
        cx = 0f, cy = 16f, cz = -2.6f,
        w = 10f, h = 16f, d = 0.9f,
        front = frontFace,
        back = backFace,
        left = solidFace(1, 16, edgeColor),
        right = solidFace(1, 16, edgeColor),
        top = solidFace(10, 1, edgeColor),
        bottom = solidFace(10, 1, edgeColor),
        tiltZPerUnitY = 0.16f
    )
}

/**
 * Generates an authentic 64×64 Minecraft UV skin bitmap for built-in presets so Steve,
 * Alex, Emerald Knight, Cyber Miner, and Nether Explorer use the exact same UV renderer
 * as custom imported `.png` skins.
 */
private fun buildProceduralSkinBitmap(preset: SkinPreset): Bitmap {
    val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(android.graphics.Color.TRANSPARENT)

    fun fill(x: Int, y: Int, w: Int, h: Int, color: Color) {
        val c = color.toArgb()
        for (yy in y until (y + h).coerceAtMost(64)) {
            for (xx in x until (x + w).coerceAtMost(64)) {
                bmp.setPixel(xx, yy, c)
            }
        }
    }

    val skin = preset.skinTone
    val skinShade = Color(
        red = (skin.red * 0.90f).coerceIn(0f, 1f),
        green = (skin.green * 0.90f).coerceIn(0f, 1f),
        blue = (skin.blue * 0.90f).coerceIn(0f, 1f)
    )
    val shirt = preset.shirtColor
    val shirtShade = Color(
        red = (shirt.red * 0.85f).coerceIn(0f, 1f),
        green = (shirt.green * 0.85f).coerceIn(0f, 1f),
        blue = (shirt.blue * 0.85f).coerceIn(0f, 1f)
    )
    val pants = preset.pantsColor
    val hair = preset.hairColor
    val accent = preset.accentColor
    val eyeColor = if (preset.id == "preset_alex") Color(0xFF2D6B2A) else Color(0xFF3E2D8C)

    // Head base
    fill(0, 0, 32, 16, skin)
    fill(8, 0, 8, 8, hair)     // top
    fill(0, 8, 8, 4, hair)     // right hair
    fill(16, 8, 8, 4, hair)    // left hair
    fill(24, 8, 8, 6, hair)    // back hair
    fill(8, 8, 8, 2, hair)     // bangs
    // Face eyes + nose + smile
    fill(9, 12, 1, 1, Color.White)
    fill(10, 12, 1, 1, eyeColor)
    fill(13, 12, 1, 1, eyeColor)
    fill(14, 12, 1, 1, Color.White)
    fill(11, 13, 2, 1, skinShade)
    fill(10, 14, 4, 1, Color(0xFF6B3E26))

    // Torso
    fill(16, 16, 24, 16, shirt)
    fill(32, 20, 8, 12, shirtShade)
    fill(22, 21, 4, 2, accent) // chest emblem / collar detail
    if (preset.id == "preset_emerald" || preset.id == "preset_cyber") {
        fill(20, 29, 8, 2, accent) // belt accent
    }

    // Arms (Right 40..55, 16..31; Left 32..47, 48..63)
    val armW = if (preset.model == SkinModel.SLIM) 3 else 4
    fill(40, 16, 16, 6, shirt)
    fill(40, 22, 16, 10, skin)
    fill(32, 48, 16, 6, shirt)
    fill(32, 54, 16, 10, skin)

    // Legs (Right 0..15, 16..31; Left 16..31, 48..63)
    val boot = Color(0xFF423A36)
    fill(0, 16, 16, 14, pants)
    fill(0, 30, 16, 2, boot)
    fill(16, 48, 16, 14, pants)
    fill(16, 62, 16, 2, boot)

    // Authentic character details & outer overlay layers matching Dressing Room showcase
    when (preset.id) {
        "preset_emerald" -> {
            // Elder Adventurer: wide explorer hat brim, emerald tunic with gold trim & brown leather belt
            fill(40, 0, 8, 8, Color(0xFF285842))   // hat top overlay
            fill(32, 8, 32, 3, Color(0xFF1E4432))  // hat band
            fill(40, 10, 8, 1, accent)             // gold hat trim
            fill(20, 20, 8, 12, Color(0xFF145B43))
            fill(23, 20, 2, 12, accent)            // gold vertical trim
            fill(20, 28, 8, 2, Color(0xFF5A3B22))  // leather belt
            fill(23, 28, 2, 2, accent)             // buckle
            fill(44, 20, armW, 4, accent)          // gold shoulder trim
            fill(36, 52, armW, 4, accent)
            fill(44, 28, armW, 3, Color(0xFF4A311D)) // leather bracers
            fill(36, 60, armW, 3, Color(0xFF4A311D))
        }
        "preset_noor" -> {
            // Noor: dreads/braids hair, dark shirt under red striped open jacket
            fill(8, 8, 8, 3, Color(0xFF241812))
            fill(0, 8, 8, 8, Color(0xFF2A1D16))
            fill(16, 8, 8, 8, Color(0xFF2A1D16))
            fill(24, 8, 8, 10, Color(0xFF241812))
            // Inner dark shirt
            fill(22, 20, 4, 12, Color(0xFF22282B))
            // Red open jacket flanks & stripes
            fill(20, 20, 2, 12, Color(0xFFA82C26))
            fill(26, 20, 2, 12, Color(0xFFA82C26))
            fill(20, 23, 2, 1, Color(0xFF401614))
            fill(26, 23, 2, 1, Color(0xFF401614))
            fill(20, 36, 8, 12, Color(0x00000000))
            fill(40, 16, 16, 10, Color(0xFF9E2B25)) // red jacket sleeves
            fill(32, 48, 16, 10, Color(0xFF9E2B25))
            fill(0, 28, 16, 4, Color(0xFF6B3E26))   // boots
            fill(16, 60, 16, 4, Color(0xFF6B3E26))
        }
        "preset_ari" -> {
            // Ari: orange hair, amber/yellow vest over teal shirt, teal pants
            fill(0, 8, 8, 6, hair)
            fill(16, 8, 8, 6, hair)
            fill(24, 8, 8, 8, hair)
            fill(20, 20, 8, 12, Color(0xFFD99A36))
            fill(22, 20, 4, 12, Color(0xFFE8B44D))
            fill(20, 29, 8, 2, Color(0xFF6B4226))
            fill(40, 16, 16, 4, Color(0xFF469E99))
            fill(32, 48, 16, 4, Color(0xFF469E99))
            fill(40, 20, 16, 12, skin)
            fill(32, 52, 16, 12, skin)
            fill(0, 28, 16, 4, Color(0xFF5A3D28))
            fill(16, 60, 16, 4, Color(0xFF5A3D28))
        }
        "preset_sunny" -> {
            // Sunny: black hair, green tee, blue overalls, signature silver robotic left arm
            fill(8, 8, 8, 3, Color(0xFF1A1B20))
            fill(20, 20, 8, 3, Color(0xFF438A3F))   // green shirt neck
            fill(20, 23, 8, 9, Color(0xFF30538C))   // blue overalls bib
            fill(21, 20, 1, 4, Color(0xFF30538C))   // strap L
            fill(26, 20, 1, 4, Color(0xFF30538C))   // strap R
            fill(21, 23, 1, 1, Color(0xFFE8C850))   // brass button
            fill(26, 23, 1, 1, Color(0xFFE8C850))
            // Prosthetic metallic arm on left side
            fill(32, 48, 16, 16, Color(0xFF9EA8B0))
            fill(32, 56, 16, 2, Color(0xFF606870))
            fill(32, 60, 16, 2, Color(0xFF3AD8FF).copy(alpha = 0.85f))
            // Shoes
            fill(0, 29, 16, 3, Color(0xFFE0E4E8))
            fill(16, 61, 16, 3, Color(0xFFE0E4E8))
        }
        "preset_efe" -> {
            // Efe: purple bob hair + teal cardigan + gold necklace + dark purple pants + gold shoes
            fill(8, 0, 8, 8, Color(0xFF8350A8))
            fill(0, 8, 8, 7, Color(0xFF7B4A9E))
            fill(16, 8, 8, 7, Color(0xFF7B4A9E))
            fill(24, 8, 8, 9, Color(0xFF6C3E8E))
            fill(20, 20, 8, 12, Color(0xFF4EA8A4))
            fill(23, 20, 2, 12, Color(0xFFE2E6EC))
            fill(22, 22, 4, 2, Color(0xFFE8C84A))   // gold necklace
            fill(40, 16, 16, 9, Color(0xFF4EA8A4))
            fill(32, 48, 16, 9, Color(0xFF4EA8A4))
            fill(0, 29, 16, 3, Color(0xFFE0C24D))
            fill(16, 61, 16, 3, Color(0xFFE0C24D))
        }
    }

    return bmp
}

/**
 * Procedural sunlit indoor Minecraft stone-brick Dressing Room stage backdrop:
 * angled stone walls, ceiling rafters with glowing skylights, emerald-gold banners,
 * crafting table & chests, soft sunlit diagonal shafts, and vignette.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawIndoorDressingRoomBackdrop() {
    val w = size.width
    val h = size.height
    val horizonY = h * 0.62f

    // Base warm-cool stone-brick room wall gradient
    drawRect(
        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = listOf(Color(0xFF3E352A), Color(0xFF4F554D), Color(0xFF2E382F)),
            startY = 0f,
            endY = horizonY
        ),
        size = Size(w, horizonY)
    )
    // Ceiling timber deck & skylights
    val ceilingH = h * 0.24f
    drawRect(
        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = listOf(Color(0xFF4C331E), Color(0xFF6F4D2E)),
            startY = 0f,
            endY = ceilingH
        ),
        size = Size(w, ceilingH)
    )
    // Timber ceiling beams
    val beamColor = Color(0xFF3B2412)
    for (i in 0..3) {
        val bx = w * (0.12f + i * 0.25f)
        drawLine(beamColor, Offset(w * 0.5f + (bx - w * 0.5f) * 0.45f, ceilingH), Offset(bx, 0f), strokeWidth = w * 0.028f)
    }
    // Glowing skylight windows
    listOf(0.18f, 0.50f, 0.82f).forEach { fx ->
        val sw = w * 0.20f
        val sh = ceilingH * 0.44f
        drawRect(
            color = Color(0xFFDFF4FF),
            topLeft = Offset(w * fx - sw / 2f, ceilingH * 0.24f),
            size = Size(sw, sh)
        )
        drawRect(
            color = Color(0xFF5D4026),
            topLeft = Offset(w * fx - sw / 2f, ceilingH * 0.24f),
            size = Size(sw, sh),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
        )
    }

    // Subtle stone-brick courses across back wall
    val brickRows = 7
    val rowH = (horizonY - ceilingH) / brickRows
    for (r in 0 until brickRows) {
        val y = ceilingH + r * rowH
        drawLine(Color(0x33202820), Offset(0f, y), Offset(w, y), strokeWidth = 2f)
        val offset = if (r % 2 == 0) 0f else w * 0.06f
        var x = offset
        while (x < w) {
            drawLine(Color(0x281D241E), Offset(x, y), Offset(x, y + rowH), strokeWidth = 2f)
            x += w * 0.12f
        }
    }

    // Left and right emerald-gold hanging wall banners
    listOf(w * 0.18f, w * 0.82f).forEach { bx ->
        val bw = w * 0.11f
        val bh = h * 0.20f
        val topY = ceilingH + h * 0.06f
        drawRect(Color(0xFF145E44), Offset(bx - bw / 2f, topY), Size(bw, bh))
        drawRect(
            Color(0xFFE0B84D),
            Offset(bx - bw / 2f, topY),
            Size(bw, bh),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
        )
        // Gold diamond center emblem
        drawPath(
            Path().apply {
                moveTo(bx, topY + bh * 0.26f)
                lineTo(bx + bw * 0.28f, topY + bh * 0.50f)
                lineTo(bx, topY + bh * 0.74f)
                lineTo(bx - bw * 0.28f, topY + bh * 0.50f)
                close()
            },
            color = Color(0xFFE8C65A)
        )
    }

    // Crafting table & chests flanking the back wall floor line
    val propW = w * 0.13f
    val propH = h * 0.09f
    // Left chest
    drawRect(Color(0xFF8C5824), Offset(w * 0.05f, horizonY - propH * 0.8f), Size(propW, propH * 0.8f))
    drawRect(Color(0xFF563414), Offset(w * 0.05f, horizonY - propH * 0.8f), Size(propW, propH * 0.8f), style = androidx.compose.ui.graphics.drawscope.Stroke(2.5f))
    drawRect(Color(0xFFD8D8DC), Offset(w * 0.05f + propW * 0.44f, horizonY - propH * 0.5f), Size(propW * 0.12f, propH * 0.2f))
    // Right crafting table + chest
    drawRect(Color(0xFF7D5328), Offset(w * 0.82f, horizonY - propH * 0.9f), Size(propW, propH * 0.9f))
    drawRect(Color(0xFF4A2E14), Offset(w * 0.82f, horizonY - propH * 0.9f), Size(propW, propH * 0.24f))
    drawRect(Color(0xFF4A2E14), Offset(w * 0.82f, horizonY - propH * 0.9f), Size(propW, propH * 0.9f), style = androidx.compose.ui.graphics.drawscope.Stroke(2.5f))

    // Mossy stone floor sloping toward viewer
    drawRect(
        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = listOf(Color(0xFF4E5E48), Color(0xFF28422F), Color(0xFF13261C)),
            startY = horizonY,
            endY = h
        ),
        topLeft = Offset(0f, horizonY),
        size = Size(w, h - horizonY)
    )
    // Soft sunlit floor circle spotlight under pedestal
    drawOval(
        brush = androidx.compose.ui.graphics.Brush.radialGradient(
            colors = listOf(Color(0x66B8E68C), Color(0x00102A1D)),
            center = Offset(w * 0.5f, h * 0.78f),
            radius = w * 0.42f
        ),
        topLeft = Offset(w * 0.08f, h * 0.65f),
        size = Size(w * 0.84f, h * 0.26f)
    )

    // Soft diagonal sunbeams from skylight
    drawPath(
        Path().apply {
            moveTo(w * 0.36f, ceilingH * 0.5f)
            lineTo(w * 0.64f, ceilingH * 0.5f)
            lineTo(w * 0.76f, h * 0.82f)
            lineTo(w * 0.24f, h * 0.82f)
            close()
        },
        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = listOf(Color(0x38FFF4C8), Color(0x00FFF4C8))
        )
    )

    // Gentle side/bottom vignette to frame the character clearly
    drawRect(
        brush = androidx.compose.ui.graphics.Brush.radialGradient(
            colors = listOf(Color.Transparent, Color(0x6606140E)),
            center = Offset(w * 0.5f, h * 0.48f),
            radius = maxOf(w, h) * 0.72f
        ),
        size = Size(w, h)
    )
}
