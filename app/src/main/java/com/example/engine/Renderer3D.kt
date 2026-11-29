package com.example.engine

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import com.example.model.GameState
import com.example.model.NpcEntity
import com.example.model.NpcType
import com.example.model.PropType
import com.example.model.Room
import com.example.model.WorldProp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private sealed class RenderBillboard(val distSq: Float) {
    class PropBill(val prop: WorldProp, distSq: Float) : RenderBillboard(distSq)
    class NpcBill(val npc: NpcEntity, distSq: Float) : RenderBillboard(distSq)
    class PhantomBill(val x: Float, val y: Float, distSq: Float) : RenderBillboard(distSq)
    class WingedEyeBill(val x: Float, val y: Float, val floatOffset: Float, val wingPhase: Float, val scale: Float, distSq: Float) : RenderBillboard(distSq)
}

@Composable
fun FirstPerson3DViewport(
    state: GameState,
    onLookDelta: (yawDelta: Float, pitchDelta: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val numRays = 160
    val zBuffer = remember { FloatArray(numRays) }
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
    val shapePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onLookDelta(dragAmount.x * 0.0048f, dragAmount.y * 0.55f)
                }
            }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val horizonY = ((h * 0.5f) + state.playerPitch + state.cameraBobbingY - (state.jumpHeightOffset * 1.4f))
            .coerceIn(4f, (h - 4f).coerceAtLeast(8f))
        val camOffsetX = state.cameraBobbingX
        val sysTime = System.currentTimeMillis()

        val roomHasLight = when {
            state.isBlackout && state.playerRoom != Room.FRIENDS_HOUSE -> false
            state.playerRoom == Room.BEDROOM -> state.isLightOn
            state.playerRoom == Room.DARK_STREET || state.playerRoom == Room.BACKYARD || state.playerRoom == Room.BASEMENT -> false
            state.playerRoom == Room.FRIENDS_HOUSE -> true
            else -> state.isLightOn || state.battery > 20f
        }
        val panicFactor = ((100f - state.sanity) / 100f).coerceIn(0f, 1f)
        val nightVisionOn = state.isNightVisionActive && state.hasNightVision && state.battery > 0f
        val baseAmbient = when {
            nightVisionOn -> 0.72f
            state.playerRoom == Room.FRIENDS_HOUSE -> 0.80f
            state.playerRoom == Room.DARK_STREET || state.playerRoom == Room.BACKYARD || state.playerRoom == Room.BASEMENT -> 0.08f
            roomHasLight -> (0.58f * state.lightFlickerIntensity).coerceIn(0.05f, 1f)
            else -> 0.07f
        }

        val isGlitchNight = state.currentNight == 11

        // 1. 3D Ceiling / Night Sky & Perspective Textured Floor
        drawCeilingAndFloor(w, h, horizonY, state.playerRoom, baseAmbient, state.isFlashlightOn, sysTime, isGlitchNight)

        val dirX = cos(state.playerYaw)
        val dirY = sin(state.playerYaw)
        val sanityBreath = if (panicFactor > 0.35f) sin(sysTime * 0.0045f) * 0.055f * panicFactor else 0f
        val fovScale = (state.fovScale + sanityBreath).coerceIn(0.54f, 0.88f)
        val planeX = -dirY * fovScale
        val planeY = dirX * fovScale
        val colW = w / numRays.toFloat()

        // 2. 3D Raycasted Walls with Procedural Material Seams & Lighting
        for (i in 0 until numRays) {
            val cameraX = 2f * i / numRays.toFloat() - 1f
            val rayDirX = dirX + planeX * cameraX
            val rayDirY = dirY + planeY * cameraX

            var mapX = state.playerX.toInt()
            var mapY = state.playerY.toInt()

            val deltaDistX = if (abs(rayDirX) < 1e-6f) 1e6f else abs(1f / rayDirX)
            val deltaDistY = if (abs(rayDirY) < 1e-6f) 1e6f else abs(1f / rayDirY)

            val stepX: Int
            val stepY: Int
            var sideDistX: Float
            var sideDistY: Float

            if (rayDirX < 0f) {
                stepX = -1
                sideDistX = (state.playerX - mapX) * deltaDistX
            } else {
                stepX = 1
                sideDistX = (mapX + 1f - state.playerX) * deltaDistX
            }
            if (rayDirY < 0f) {
                stepY = -1
                sideDistY = (state.playerY - mapY) * deltaDistY
            } else {
                stepY = 1
                sideDistY = (mapY + 1f - state.playerY) * deltaDistY
            }

            var hit = 0
            var side = 0
            var steps = 0
            while (hit == 0 && steps < 48) {
                if (sideDistX < sideDistY) {
                    sideDistX += deltaDistX
                    mapX += stepX
                    side = 0
                } else {
                    sideDistY += deltaDistY
                    mapY += stepY
                    side = 1
                }
                hit = WorldMap3D.getTile(mapX, mapY, state.isDoorClosed)
                steps++
            }

            val perpWallDist = if (side == 0) {
                (sideDistX - deltaDistX).coerceAtLeast(0.12f)
            } else {
                (sideDistY - deltaDistY).coerceAtLeast(0.12f)
            }
            zBuffer[i] = perpWallDist

            var wallX = if (side == 0) {
                state.playerY + perpWallDist * rayDirY
            } else {
                state.playerX + perpWallDist * rayDirX
            }
            wallX -= kotlin.math.floor(wallX)

            val wallHeightFactor = if (hit == 7) 0.72f else 0.94f // Outdoor fences are shorter so night sky shows!
            val glitchDistort = if (isGlitchNight) sin(sysTime * 0.007f + i * 0.16f) * (h * 0.08f) else 0f
            val lineHeight = (h * wallHeightFactor) / perpWallDist + glitchDistort
            val glitchFloat = if (isGlitchNight) sin(sysTime * 0.004f + mapX * 1.7f + mapY * 1.1f) * 18f else 0f
            val drawStart = horizonY - lineHeight * 0.5f + (if (hit == 7) lineHeight * 0.14f else 0f) + glitchFloat
            val xPos = i * colW + camOffsetX

            val centerFactor = (1f - abs(cameraX) * 1.9f).coerceIn(0f, 1f)
            val flashBoost = if (state.isFlashlightOn && state.battery > 0f) {
                centerFactor * centerFactor * (1.30f / (1f + perpWallDist * 0.17f))
            } else 0f

            val distAttenuation = (1f / (1f + perpWallDist * perpWallDist * 0.028f)).coerceIn(0.05f, 1f)
            val sideShade = if (side == 1) 0.76f else 1.0f
            val light = ((baseAmbient * distAttenuation + flashBoost) * sideShade).coerceIn(0.03f, 1.0f)

            val baseWallColor = wallBaseColor(hit)
            val seam = when {
                wallX < 0.045f || wallX > 0.955f -> 0.56f
                hit == 12 && (wallX in 0.23f..0.26f || wallX in 0.73f..0.76f) -> 0.72f
                abs(wallX - 0.5f) < 0.025f -> 0.84f
                else -> 1.0f
            }

            val nightTintR = if (nightVisionOn) (baseWallColor.red * 0.25f + 0.08f) else baseWallColor.red
            val nightTintG = if (nightVisionOn) (baseWallColor.green * 0.70f + 0.32f).coerceIn(0f, 1f) else baseWallColor.green
            val nightTintB = if (nightVisionOn) (baseWallColor.blue * 0.30f + 0.06f) else baseWallColor.blue
            val dreadShift = if (panicFactor > 0.55f && state.dangerLevel > 0.25f) panicFactor * 0.28f else 0f

            val litR = ((nightTintR + dreadShift) * light * seam).coerceIn(0f, 1f)
            val litG = ((nightTintG * (1f - dreadShift * 0.4f)) * light * seam).coerceIn(0f, 1f)
            val litB = ((nightTintB * (1f - dreadShift * 0.4f)) * light * seam).coerceIn(0f, 1f)

            // 3D Chromatic Aberration & Glitched reality wall slices in Night 11
            if (isGlitchNight && i % 3 == 0) {
                drawRect(
                    color = Color(0xFF06B6D4).copy(alpha = 0.28f),
                    topLeft = Offset(xPos - 3.2f, drawStart),
                    size = Size(colW + 1.2f, lineHeight)
                )
                drawRect(
                    color = Color(0xFFF43F5E).copy(alpha = 0.28f),
                    topLeft = Offset(xPos + 3.2f, drawStart),
                    size = Size(colW + 1.2f, lineHeight)
                )
            }

            drawRect(
                color = Color(litR, litG, litB, 1f),
                topLeft = Offset(xPos, drawStart),
                size = Size(colW + 1.2f, lineHeight)
            )

            // Crown Molding + Wainscoting Mid-rail + Baseboard Plinth
            val trimColor = Color(litR * 0.52f, litG * 0.52f, litB * 0.52f, 1f)
            drawRect(
                color = trimColor,
                topLeft = Offset(xPos, drawStart),
                size = Size(colW + 1.2f, lineHeight * 0.065f)
            )
            drawRect(
                color = Color(litR * 0.72f, litG * 0.72f, litB * 0.72f, 1f),
                topLeft = Offset(xPos, drawStart + lineHeight * 0.62f),
                size = Size(colW + 1.2f, lineHeight * 0.035f)
            )
            drawRect(
                color = trimColor,
                topLeft = Offset(xPos, drawStart + lineHeight * 0.89f),
                size = Size(colW + 1.2f, lineHeight * 0.11f)
            )

            // Locked Bedroom Door red indicator bar
            if (hit == 9 && wallX in 0.40f..0.60f) {
                drawRect(
                    color = Color(0xFFEF4444).copy(alpha = (0.45f + light * 0.55f).coerceIn(0f, 1f)),
                    topLeft = Offset(xPos, drawStart + lineHeight * 0.44f),
                    size = Size(colW + 1f, lineHeight * 0.13f)
                )
            }
        }

        // 3. Z-Sort 3D Props, Family Volumetric 3D Characters, and Coop Friend
        val billboards = ArrayList<RenderBillboard>(48)
        for (prop in WorldMap3D.worldProps) {
            var px = prop.x
            var py = prop.y
            if (isGlitchNight) {
                // Night 11: All furniture and props out of place ("tudo fora do lugar")!
                when (prop.type) {
                    PropType.FRIDGE -> { px = 10.5f; py = 13.0f } // Fridge in Living Room
                    PropType.SMART_TV -> { px = 10.5f; py = 21.0f } // TV in Dark Street
                    PropType.PARENTS_BED -> { px = 18.8f; py = 8.0f } // Parents Bed in Kitchen
                    PropType.MICROWAVE -> { px = 10.5f; py = 8.4f } // Microwave in Hallway
                    PropType.CAR_KEYS -> { px = 3.8f; py = 2.5f } // Car keys in Bathroom
                    PropType.CURSED_PAINTING -> { px = 3.8f; py = 7.5f } // Cursed Painting in Bedroom
                    PropType.CLOSET -> { px = 18.8f; py = 17.5f } // Closet in Garage
                    PropType.PC_MONITOR -> { px = 3.8f; py = 13.2f } // PC in Basement
                    PropType.LANDLINE_PHONE -> { px = 10.5f; py = 2.5f } // Phone in Sister Room
                    PropType.ARCADE_CONSOLE -> { px = 2.5f; py = 7.5f } // Arcade in Bedroom
                    PropType.FIRE_ALARM -> { px = 4.5f; py = 13.2f } // Fire Alarm in Basement
                    PropType.ROUTER -> { px = 4.2f; py = 2.5f } // Router in Bathroom
                    PropType.POWER_BREAKER -> { px = 17.5f; py = 8.0f } // Power Breaker in Kitchen
                    PropType.KITCHEN_SINK -> { px = 18.8f; py = 13.2f } // Kitchen Sink in Parents Room
                    PropType.OLD_RADIO -> { px = 8.5f; py = 21.0f } // Old Radio in Dark Street
                    PropType.ENERGY_STASH -> { px = 20.8f; py = 7.5f } // Energy stash in Kitchen
                    PropType.DELIVERY_BOX -> { px = 10.5f; py = 13.5f } // Delivery box in Living Room
                    PropType.HAUNTED_MIRROR -> { px = 10.5f; py = 7.5f } // Mirror in Hallway
                    PropType.MEDICINE_CABINET -> { px = 2.5f; py = 8.5f } // Meds in Bedroom
                    else -> {
                        px = (prop.x + sin(prop.y * 3.1f) * 2.2f).coerceIn(1.5f, 26f)
                        py = (prop.y + cos(prop.x * 2.7f) * 2.2f).coerceIn(1.5f, 22f)
                    }
                }
            }
            val dx = px - state.playerX
            val dy = py - state.playerY
            billboards.add(RenderBillboard.PropBill(prop.copy(x = px, y = py), dx * dx + dy * dy))
        }

        // Floating Winged Eyes in 3D ("olhos com asas") for Night 11 or sleep paralysis!
        if (isGlitchNight || state.isSleepParalyzed) {
            val eyeAnchors = listOf(
                3.8f to 8.4f,   // Bedroom
                10.5f to 8.4f,  // Hallway
                18.8f to 8.0f,  // Kitchen
                10.5f to 13.2f, // Living room
                3.8f to 13.2f,  // Basement
                10.5f to 21.2f, // Dark Street
                10.5f to 2.5f,  // Sister room
                18.8f to 13.2f  // Parents room
            )
            for ((idx, pos) in eyeAnchors.withIndex()) {
                val angle = sysTime * 0.0008f + idx * 0.78f
                val ex = pos.first + sin(angle) * 1.5f
                val ey = pos.second + cos(angle) * 1.5f
                val edx = ex - state.playerX
                val edy = ey - state.playerY
                val wingPhase = (sysTime * 0.018f + idx * 1.4f)
                val floatOffset = sin(sysTime * 0.003f + idx * 1.1f) * 0.25f - 0.20f
                billboards.add(
                    RenderBillboard.WingedEyeBill(
                        x = ex,
                        y = ey,
                        floatOffset = floatOffset,
                        wingPhase = wingPhase,
                        scale = 0.9f + (idx % 3) * 0.25f,
                        distSq = edx * edx + edy * edy
                    )
                )
            }
        }
        for (npc in state.npcs) {
            val dx = npc.x - state.playerX
            val dy = npc.y - state.playerY
            billboards.add(RenderBillboard.NpcBill(npc, dx * dx + dy * dy))
        }
        val activeCoopList = when {
            !state.isMultiplayer || !state.isMultiplayerConnected -> emptyList()
            state.remotePlayers.isNotEmpty() -> state.remotePlayers.filter { it.isAlive }
            state.coopPlayer.isAlive -> listOf(state.coopPlayer)
            else -> emptyList()
        }
        for (cp in activeCoopList) {
            val dx = cp.x - state.playerX
            val dy = cp.y - state.playerY
            val badge = when {
                cp.isDowned -> "SOCORRO! (${cp.name.take(10)})"
                cp.isHiding -> "ESCONDIDO (${cp.name.take(10)})"
                else -> cp.name.take(14)
            }
            billboards.add(
                RenderBillboard.NpcBill(
                    NpcEntity(
                        id = cp.id,
                        type = NpcType.COOP_FRIEND,
                        x = cp.x,
                        y = cp.y,
                        yaw = cp.yaw,
                        currentRoom = cp.room,
                        speechBubble = badge
                    ),
                    dx * dx + dy * dy
                )
            )
        }
        if (state.phantomWatcherActive) {
            val pdx = state.phantomWatcherX - state.playerX
            val pdy = state.phantomWatcherY - state.playerY
            billboards.add(RenderBillboard.PhantomBill(state.phantomWatcherX, state.phantomWatcherY, pdx * pdx + pdy * pdy))
        }
        billboards.sortByDescending { it.distSq }

        val invDet = 1f / (planeX * dirY - dirX * planeY)

        // 4. Render Z-Buffered Procedural 3D Props, Family Characters, Phantom Hallucinations & Winged Eyes
        for (item in billboards) {
            val wx = when (item) {
                is RenderBillboard.PropBill -> item.prop.x
                is RenderBillboard.NpcBill -> item.npc.x
                is RenderBillboard.PhantomBill -> item.x
                is RenderBillboard.WingedEyeBill -> item.x
            }
            val wy = when (item) {
                is RenderBillboard.PropBill -> item.prop.y
                is RenderBillboard.NpcBill -> item.npc.y
                is RenderBillboard.PhantomBill -> item.y
                is RenderBillboard.WingedEyeBill -> item.y
            }

            val dx = wx - state.playerX
            val dy = wy - state.playerY
            val transformX = invDet * (dirY * dx - dirX * dy)
            val transformY = invDet * (-planeY * dx + planeX * dy)
            if (transformY <= 0.25f) continue

            val screenX = (w * 0.5f) * (1f + transformX / transformY) + camOffsetX
            val baseScaleH = (h * 0.85f) / transformY

            val spriteW: Float
            val spriteH: Float
            when (item) {
                is RenderBillboard.PropBill -> {
                    spriteW = baseScaleH * item.prop.width * 0.74f
                    spriteH = baseScaleH * item.prop.height * 0.70f
                }
                is RenderBillboard.NpcBill -> {
                    spriteW = baseScaleH * 0.74f
                    spriteH = baseScaleH * 0.90f
                }
                is RenderBillboard.PhantomBill -> {
                    spriteW = baseScaleH * 0.68f
                    spriteH = baseScaleH * 1.08f
                }
                is RenderBillboard.WingedEyeBill -> {
                    spriteW = baseScaleH * 1.15f * item.scale
                    spriteH = baseScaleH * 0.80f * item.scale
                }
            }

            val leftPx = screenX - spriteW * 0.5f
            val rightPx = screenX + spriteW * 0.5f
            if (rightPx < 0f || leftPx > w) continue

            val startCol = ((leftPx - camOffsetX) / colW).toInt().coerceIn(0, numRays - 1)
            val endCol = ((rightPx - camOffsetX) / colW).toInt().coerceIn(0, numRays - 1)

            var visStart = -1
            var visEnd = -1
            for (c in startCol..endCol) {
                if (transformY < zBuffer[c] + 0.14f) {
                    if (visStart == -1) visStart = c
                    visEnd = c
                }
            }
            if (visStart == -1) continue

            val clipLeft = visStart * colW + camOffsetX
            val clipRight = (visEnd + 1) * colW + camOffsetX

            val centerScreenRatio = abs((screenX - w * 0.5f) / (w * 0.5f)).coerceIn(0f, 1f)
            val flashHit = if (state.isFlashlightOn && state.battery > 0f && centerScreenRatio < 0.48f) {
                (1f - centerScreenRatio / 0.48f) * (1.25f / (1f + transformY * 0.2f))
            } else 0f
            val entityLight = (baseAmbient * (1f / (1f + transformY * 0.15f)) + flashHit).coerceIn(0.08f, 1.0f)

            when (item) {
                is RenderBillboard.PropBill -> {
                    drawProceduralProp3D(
                        prop = item.prop,
                        isNearby = state.nearbyProp?.id == item.prop.id,
                        screenX = screenX,
                        horizonY = horizonY,
                        spriteW = spriteW,
                        spriteH = spriteH,
                        transformY = transformY,
                        light = entityLight,
                        clipLeft = clipLeft,
                        clipRight = clipRight,
                        state = state,
                        sysTime = sysTime,
                        shapePaint = shapePaint,
                        labelPaint = labelPaint
                    )
                }
                is RenderBillboard.NpcBill -> {
                    val viewAngle = atan2(item.npc.y - state.playerY, item.npc.x - state.playerX)
                    drawVolumetricCharacter3D(
                        npc = item.npc,
                        screenX = screenX,
                        horizonY = horizonY,
                        spriteSize = spriteW,
                        transformY = transformY,
                        viewAngle = viewAngle,
                        light = entityLight,
                        clipLeft = clipLeft,
                        clipRight = clipRight,
                        sysTime = sysTime,
                        shapePaint = shapePaint,
                        labelPaint = labelPaint
                    )
                }
                is RenderBillboard.PhantomBill -> {
                    drawPhantomWatcher3D(
                        screenX = screenX,
                        horizonY = horizonY,
                        spriteW = spriteW,
                        spriteH = spriteH,
                        transformY = transformY,
                        clipLeft = clipLeft,
                        clipRight = clipRight,
                        sysTime = sysTime,
                        shapePaint = shapePaint,
                        labelPaint = labelPaint
                    )
                }
                is RenderBillboard.WingedEyeBill -> {
                    drawProceduralWingedEye3D(
                        screenX = screenX,
                        horizonY = horizonY + item.floatOffset * (h * 0.35f),
                        spriteW = spriteW,
                        spriteH = spriteH,
                        transformY = transformY,
                        clipLeft = clipLeft,
                        clipRight = clipRight,
                        wingPhase = item.wingPhase,
                        sysTime = sysTime,
                        shapePaint = shapePaint,
                        labelPaint = labelPaint
                    )
                }
            }
        }

        // 5. Volumetric Flashlight Beam Cone + Dust Motes (bypass heavy darkness in Night Vision)
        if (nightVisionOn) {
            drawRect(color = Color(0x3614532D), size = size)
            drawRect(
                color = Color(0xFF22C55E).copy(alpha = 0.22f),
                topLeft = Offset(18f, 18f),
                size = Size((w - 36f).coerceAtLeast(1f), (h - 36f).coerceAtLeast(1f)),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
            )
        } else if (!roomHasLight && state.isFlashlightOn && state.battery > 0f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0x30000000),
                        Color(0xE2000000)
                    ),
                    center = Offset(w * 0.5f + camOffsetX, h * 0.5f),
                    radius = minOf(w, h) * 0.64f
                ),
                size = size
            )
            for (d in 0 until 12) {
                val dx = w * 0.5f + sin(sysTime * 0.0008f + d * 1.7f) * (w * 0.24f)
                val dy = h * 0.5f + cos(sysTime * 0.0005f + d * 2.3f) * (h * 0.24f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = (d % 3 + 1.5f),
                    center = Offset(dx, dy)
                )
            }
        } else if (!roomHasLight) {
            drawRect(color = Color(0xDC020307), size = size)
        }

        // 6. First-Person 3D Held Flashlight Viewmodel (bottom-right)
        drawFirstPersonFlashlightViewmodel(
            w = w,
            h = h,
            bobX = camOffsetX,
            bobY = state.cameraBobbingY,
            flashlightOn = state.isFlashlightOn && state.battery > 0f
        )

        // 7. Analog + Psychological Horror VHS Scanlines, Chromatic Tears & Sanity Vignette
        drawAnalogHorrorPostFx(
            w = w,
            h = h,
            dangerLevel = state.dangerLevel,
            noiseLevel = state.noiseLevel,
            sanity = state.sanity,
            whisperText = state.phantomWhisperText,
            sysTime = sysTime,
            labelPaint = labelPaint,
            isGlitchNight = isGlitchNight
        )
    }
}

private fun wallBaseColor(tile: Int): Color = when (tile) {
    1 -> Color(0xFF312E81) // Bedroom deep indigo
    2 -> Color(0xFF475569) // Hallway concrete
    3 -> Color(0xFF0F766E) // Kitchen ceramic teal
    4 -> Color(0xFF9D174D) // Sister room rose
    5 -> Color(0xFF334155) // Living room slate
    6 -> Color(0xFF581C87) // Parents room royal plum
    7 -> Color(0xFF143524) // Outdoor pine fence
    8 -> Color(0xFF1D4ED8) // Friends house neon blue
    9 -> Color(0xFF78350F) // Closed Bedroom Door
    10 -> Color(0xFF0E7490) // Bathroom sky tile
    11 -> Color(0xFF27272A) // Basement dark concrete
    12 -> Color(0xFF713F12) // Garage brick/wood
    else -> Color(0xFF1E293B)
}

private fun DrawScope.drawCeilingAndFloor(
    w: Float,
    h: Float,
    horizonY: Float,
    room: Room,
    ambient: Float,
    flashlightOn: Boolean,
    sysTime: Long,
    isGlitchNight: Boolean = false
) {
    if (isGlitchNight) {
        // Night 11: Dimensional Vortex Sky & Glitched Cyber Abyss Floor!
        val vortexPulse = 0.5f + 0.5f * sin(sysTime * 0.003f)
        val ceilTop = Color(0xFF2E0854)
        val ceilBottom = Color(0xFF090014)
        drawRect(
            brush = Brush.verticalGradient(listOf(ceilTop, ceilBottom), startY = 0f, endY = horizonY),
            topLeft = Offset.Zero,
            size = Size(w, horizonY)
        )
        // Cosmic dimensional cracks and falling matrix glitch code
        for (i in 0 until 24) {
            val cx = ((i * 197 + (sysTime / 30L)) % (w.toInt())).toFloat()
            val cy = ((i * 131 + (sysTime / 20L)) % (horizonY.toInt().coerceAtLeast(10))).toFloat()
            val color = if (i % 2 == 0) Color(0xFFEC4899) else Color(0xFF06B6D4)
            drawRect(
                color = color.copy(alpha = 0.35f * vortexPulse + 0.2f),
                topLeft = Offset(cx, cy),
                size = Size(if (i % 3 == 0) 18f else 6f, 3f)
            )
        }

        // Glitched Cosmic Abyss Floor
        val floorTop = Color(0xFF0F001A)
        val floorBottom = Color(0xFF4C0519)
        val floorEnd = h.coerceAtLeast(horizonY + 2f)
        drawRect(
            brush = Brush.verticalGradient(listOf(floorTop, floorBottom), startY = horizonY, endY = floorEnd),
            topLeft = Offset(0f, horizonY),
            size = Size(w, (h - horizonY).coerceAtLeast(0f))
        )
        // Surreal glowing perspective grid
        val floorSpan = (h - horizonY).coerceAtLeast(1f)
        for (p in -6..6) {
            val startX = w * 0.5f + p * (w * 0.04f) + sin(sysTime * 0.005f + p) * 12f
            val endX = w * 0.5f + p * (w * 0.26f) + sin(sysTime * 0.005f + p) * 24f
            val gridColor = if (p % 2 == 0) Color(0xFF06B6D4) else Color(0xFFEC4899)
            drawLine(
                color = gridColor.copy(alpha = 0.18f + 0.10f * vortexPulse),
                start = Offset(startX, horizonY),
                end = Offset(endX, h),
                strokeWidth = 2.5f
            )
        }
        for (row in 1..6) {
            val frac = (row * row) / 36f
            val py = horizonY + floorSpan * frac
            drawLine(
                color = Color(0xFFF43F5E).copy(alpha = 0.20f + 0.12f * vortexPulse),
                start = Offset(0f, py),
                end = Offset(w, py),
                strokeWidth = 2f
            )
        }
        return
    }
    val isOutdoors = room == Room.DARK_STREET || room == Room.BACKYARD
    val ceilTop = when {
        isOutdoors -> Color(0xFF02040D)
        room == Room.FRIENDS_HOUSE -> Color(0xFF1E1B4B)
        room == Room.BASEMENT -> Color(0xFF070204)
        else -> Color(0xFF060913)
    }
    val ceilBottom = when {
        isOutdoors -> Color(0xFF0B162C)
        else -> Color(0xFF161E2E).copy(alpha = (0.35f + ambient * 0.65f).coerceIn(0.22f, 1f))
    }

    drawRect(
        brush = Brush.verticalGradient(listOf(ceilTop, ceilBottom), startY = 0f, endY = horizonY),
        topLeft = Offset.Zero,
        size = Size(w, horizonY)
    )

    // Starry sky + glowing moon outdoors
    if (isOutdoors) {
        drawCircle(
            color = Color(0xFFFDE68A).copy(alpha = 0.85f),
            radius = minOf(w, h) * 0.055f,
            center = Offset(w * 0.78f, horizonY * 0.28f)
        )
        for (s in 0 until 18) {
            val sx = ((s * 173 + 41) % 997) / 997f * w
            val sy = ((s * 97 + 19) % 503) / 503f * (horizonY * 0.8f)
            val twinkle = 0.35f + 0.4f * sin(sysTime * 0.002f + s)
            drawCircle(color = Color.White.copy(alpha = twinkle.coerceIn(0.1f, 0.9f)), radius = 2f, center = Offset(sx, sy))
        }
    }

    val floorTop = Color(0xFF080A0F)
    val floorBottom = when (room) {
        Room.KITCHEN, Room.BATHROOM -> Color(0xFF1E293B)
        Room.SISTER_ROOM -> Color(0xFF3B0722)
        Room.PARENTS_ROOM -> Color(0xFF2E1065)
        Room.BASEMENT -> Color(0xFF1C1917)
        Room.GARAGE -> Color(0xFF292524)
        Room.DARK_STREET, Room.BACKYARD -> Color(0xFF0C1813)
        Room.FRIENDS_HOUSE -> Color(0xFF172554)
        else -> Color(0xFF1B1926)
    }.let {
        Color(
            red = (it.red * (0.35f + ambient * 0.65f)).coerceIn(0f, 1f),
            green = (it.green * (0.35f + ambient * 0.65f)).coerceIn(0f, 1f),
            blue = (it.blue * (0.35f + ambient * 0.65f)).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    val floorEnd = h.coerceAtLeast(horizonY + 2f)
    drawRect(
        brush = Brush.verticalGradient(listOf(floorTop, floorBottom), startY = horizonY, endY = floorEnd),
        topLeft = Offset(0f, horizonY),
        size = Size(w, (h - horizonY).coerceAtLeast(0f))
    )

    val floorSpan = (h - horizonY).coerceAtLeast(1f)
    if (room == Room.DARK_STREET) {
        // Realistic Brazilian asphalt road with dashed yellow center lines and sidewalk curbs
        // Asphalt dark road body
        drawRect(
            color = Color(0xFF14171A),
            topLeft = Offset(0f, horizonY),
            size = Size(w, floorSpan)
        )
        // Sidewalk curbs (meio-fio) on both sides
        val leftCurbEnd = w * 0.18f
        val rightCurbStart = w * 0.82f
        drawRect(
            color = Color(0xFF334155),
            topLeft = Offset(0f, horizonY),
            size = Size(leftCurbEnd, floorSpan)
        )
        drawRect(
            color = Color(0xFF334155),
            topLeft = Offset(rightCurbStart, horizonY),
            size = Size(w - rightCurbStart, floorSpan)
        )
        // White curb line (calçamento)
        drawLine(
            color = Color(0xFFE2E8F0).copy(alpha = 0.4f * ambient + 0.2f),
            start = Offset(w * 0.44f, horizonY),
            end = Offset(leftCurbEnd, h),
            strokeWidth = 3f
        )
        drawLine(
            color = Color(0xFFE2E8F0).copy(alpha = 0.4f * ambient + 0.2f),
            start = Offset(w * 0.56f, horizonY),
            end = Offset(rightCurbStart, h),
            strokeWidth = 3f
        )
        // Dashed yellow center lines (faixa amarela contínua/tracejada de rua real)
        for (i in 0..5) {
            val y1 = horizonY + floorSpan * (0.05f + i * 0.18f)
            val y2 = horizonY + floorSpan * (0.13f + i * 0.18f)
            val cx1 = w * 0.5f
            val cx2 = w * 0.5f
            if (y2 <= h) {
                drawLine(
                    color = Color(0xFFFACC15).copy(alpha = 0.85f),
                    start = Offset(cx1, y1),
                    end = Offset(cx2, y2),
                    strokeWidth = (3f + i * 2.2f)
                )
            }
        }
    } else {
        // Perspective floor tiles/planks lines for 3D depth perception
        for (p in -4..4) {
            val startX = w * 0.5f + p * (w * 0.04f)
            val endX = w * 0.5f + p * (w * 0.24f)
            drawLine(
                color = Color.White.copy(alpha = 0.04f * ambient + 0.02f),
                start = Offset(startX, horizonY),
                end = Offset(endX, h),
                strokeWidth = 2f
            )
        }
        for (row in 1..4) {
            val frac = (row * row) / 18f
            val py = horizonY + floorSpan * frac
            drawLine(
                color = Color.White.copy(alpha = 0.035f * ambient + 0.015f),
                start = Offset(0f, py),
                end = Offset(w, py),
                strokeWidth = 1.5f
            )
        }
    }

    if (flashlightOn) {
        drawOval(
            brush = Brush.radialGradient(
                listOf(Color(0x28FFFBEB), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.86f),
                radius = w * 0.28f
            ),
            topLeft = Offset(w * 0.22f, h * 0.68f),
            size = Size(w * 0.56f, h * 0.36f)
        )
    }
}

private fun DrawScope.drawProceduralProp3D(
    prop: WorldProp,
    isNearby: Boolean,
    screenX: Float,
    horizonY: Float,
    spriteW: Float,
    spriteH: Float,
    transformY: Float,
    light: Float,
    clipLeft: Float,
    clipRight: Float,
    state: GameState,
    sysTime: Long,
    shapePaint: Paint,
    labelPaint: Paint
) {
    val isGlitch = state.currentNight == 11
    val floatZ = if (isGlitch) sin(sysTime * 0.0035f + prop.x * 2.8f) * (spriteH * 0.38f) - (spriteH * 0.28f) else 0f
    val floorY = horizonY + (size.height * 0.46f) / transformY + floatZ
    val topY = floorY - spriteH
    val left = screenX - spriteW * 0.5f
    val right = screenX + spriteW * 0.5f

    drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        nc.save()
        nc.clipRect(clipLeft, 0f, clipRight, size.height)

        // Floor shadow
        shapePaint.color = android.graphics.Color.argb((140 * light).toInt(), 0, 0, 0)
        nc.drawOval(left - spriteW * 0.1f, floorY - spriteH * 0.06f, right + spriteW * 0.1f, floorY + spriteH * 0.08f, shapePaint)

        if (isGlitch) {
            shapePaint.color = android.graphics.Color.argb(130, 236, 72, 153)
            nc.drawRoundRect(left - 4f, topY - 4f, right + 4f, floorY + 4f, 12f, 12f, shapePaint)
        }

        val accent = prop.type.accentColor
        val depthShift = spriteW * 0.14f

        // 3D Extruded Side Depth Face
        shapePaint.color = Color(accent.red * light * 0.30f, accent.green * light * 0.30f, accent.blue * light * 0.30f, 0.96f).toArgb()
        nc.drawRoundRect(left + depthShift, topY + depthShift * 0.35f, right + depthShift, floorY, 10f, 10f, shapePaint)

        // 3D Top Bevel Face
        shapePaint.color = Color(accent.red * light * 0.42f, accent.green * light * 0.42f, accent.blue * light * 0.42f, 0.96f).toArgb()
        nc.drawRoundRect(left, topY - depthShift * 0.22f, right + depthShift, topY + depthShift * 0.35f, 8f, 8f, shapePaint)

        // Front 3D Cabinet / Prop Face
        shapePaint.color = Color(accent.red * light * 0.58f, accent.green * light * 0.58f, accent.blue * light * 0.58f, 0.98f).toArgb()
        nc.drawRoundRect(left, topY, right, floorY, 10f, 10f, shapePaint)

        // Prop-Specific Procedural 3D Details (Zero Emoji Tofu!)
        when (prop.type) {
            PropType.FRIDGE, PropType.FRIENDS_FRIDGE -> {
                // Steel fridge horizontal freezer line + glowing vertical handles
                shapePaint.color = Color(0.85f * light, 0.92f * light, 1f * light, 0.9f).toArgb()
                nc.drawRect(left + spriteW * 0.06f, topY + spriteH * 0.34f, right - spriteW * 0.06f, topY + spriteH * 0.37f, shapePaint)
                nc.drawRoundRect(left + spriteW * 0.12f, topY + spriteH * 0.12f, left + spriteW * 0.20f, topY + spriteH * 0.28f, 4f, 4f, shapePaint)
                nc.drawRoundRect(left + spriteW * 0.12f, topY + spriteH * 0.44f, left + spriteW * 0.20f, topY + spriteH * 0.72f, 4f, 4f, shapePaint)
            }
            PropType.PC_MONITOR, PropType.SMART_TV -> {
                // Glowing CRT/TV Screen with live scan line
                val screenGlow = if (prop.type == PropType.SMART_TV && state.tvDistracted) Color(0xFF38BDF8) else Color(0xFF22C55E)
                shapePaint.color = screenGlow.copy(alpha = 0.75f * light + 0.2f).toArgb()
                nc.drawRoundRect(left + spriteW * 0.1f, topY + spriteH * 0.12f, right - spriteW * 0.1f, topY + spriteH * 0.65f, 6f, 6f, shapePaint)
                shapePaint.color = android.graphics.Color.argb(110, 0, 20, 0)
                val scanOffset = ((sysTime / 25) % 10) / 10f
                val scanY = topY + spriteH * (0.14f + scanOffset * 0.48f)
                nc.drawRect(left + spriteW * 0.1f, scanY, right - spriteW * 0.1f, scanY + 4f, shapePaint)
            }
            PropType.BED_PLAYER, PropType.PARENTS_BED -> {
                // Pillow + Blanket Stripes
                shapePaint.color = Color(0.95f * light, 0.95f * light, 1f * light, 0.95f).toArgb()
                nc.drawRoundRect(left + spriteW * 0.14f, topY + spriteH * 0.12f, right - spriteW * 0.14f, topY + spriteH * 0.34f, 10f, 10f, shapePaint)
                shapePaint.color = Color(0.25f * light, 0.35f * light, 0.85f * light, 0.95f).toArgb()
                nc.drawRoundRect(left + spriteW * 0.08f, topY + spriteH * 0.38f, right - spriteW * 0.08f, floorY - spriteH * 0.08f, 8f, 8f, shapePaint)
            }
            PropType.ESCAPE_WINDOW -> {
                // Night sky glass panes
                shapePaint.color = Color(0.06f, 0.16f, 0.35f, 0.95f).toArgb()
                nc.drawRect(left + spriteW * 0.1f, topY + spriteH * 0.1f, right - spriteW * 0.1f, floorY - spriteH * 0.1f, shapePaint)
                shapePaint.color = Color(0.75f * light, 0.85f * light, 0.95f * light, 0.9f).toArgb()
                nc.drawRect(screenX - 3f, topY + spriteH * 0.1f, screenX + 3f, floorY - spriteH * 0.1f, shapePaint)
                nc.drawRect(left + spriteW * 0.1f, topY + spriteH * 0.48f, right - spriteW * 0.1f, topY + spriteH * 0.52f, shapePaint)
            }
            PropType.POWER_BREAKER, PropType.ROUTER, PropType.MICROWAVE -> {
                // Glowing Status LEDs
                val ledColor = if (prop.type == PropType.POWER_BREAKER && !state.breakerFixed) android.graphics.Color.RED else android.graphics.Color.GREEN
                shapePaint.color = ledColor
                nc.drawCircle(left + spriteW * 0.28f, topY + spriteH * 0.32f, (spriteW * 0.08f).coerceAtLeast(3f), shapePaint)
                nc.drawCircle(left + spriteW * 0.50f, topY + spriteH * 0.32f, (spriteW * 0.08f).coerceAtLeast(3f), shapePaint)
                shapePaint.color = android.graphics.Color.DKGRAY
                nc.drawRect(left + spriteW * 0.15f, topY + spriteH * 0.48f, right - spriteW * 0.15f, topY + spriteH * 0.78f, shapePaint)
            }
            PropType.FIRE_ALARM -> {
                val pulse = if (state.isFireAlarmActive && (sysTime / 200) % 2 == 0L) 1f else 0.5f
                shapePaint.color = Color(1f * pulse, 0.15f, 0.15f, 1f).toArgb()
                nc.drawCircle(screenX, topY + spriteH * 0.45f, spriteW * 0.28f, shapePaint)
            }
            PropType.HAUNTED_MIRROR -> {
                // Reflective dark glass + eerie cracks + phantom eyes flash when sanity is low
                shapePaint.color = Color(0.62f * light, 0.72f * light, 0.80f * light, 0.95f).toArgb()
                nc.drawRoundRect(left + spriteW * 0.10f, topY + spriteH * 0.08f, right - spriteW * 0.10f, floorY - spriteH * 0.10f, 8f, 8f, shapePaint)
                shapePaint.color = Color(0.06f, 0.10f, 0.15f, 0.92f).toArgb()
                nc.drawRoundRect(left + spriteW * 0.16f, topY + spriteH * 0.14f, right - spriteW * 0.16f, floorY - spriteH * 0.16f, 6f, 6f, shapePaint)
                if (state.sanity < 65f || ((sysTime / 450L) % 5L == 0L)) {
                    shapePaint.color = android.graphics.Color.argb(190, 239, 68, 68)
                    nc.drawCircle(screenX - spriteW * 0.11f, topY + spriteH * 0.40f, (spriteW * 0.045f).coerceAtLeast(2.5f), shapePaint)
                    nc.drawCircle(screenX + spriteW * 0.11f, topY + spriteH * 0.40f, (spriteW * 0.045f).coerceAtLeast(2.5f), shapePaint)
                }
            }
            PropType.LANDLINE_PHONE -> {
                val ringFlash = if (state.phoneRinging && ((sysTime / 140L) % 2L == 0L)) 1f else 0.35f
                shapePaint.color = Color(0.12f, 0.12f, 0.14f, 0.95f).toArgb()
                nc.drawRoundRect(left + spriteW * 0.14f, topY + spriteH * 0.22f, right - spriteW * 0.14f, floorY - spriteH * 0.16f, 8f, 8f, shapePaint)
                shapePaint.color = Color(1f * ringFlash, 0.1f, 0.1f, 1f).toArgb()
                nc.drawCircle(screenX, topY + spriteH * 0.44f, (spriteW * 0.14f).coerceAtLeast(4f), shapePaint)
            }
            PropType.TAPE_RECORDER -> {
                shapePaint.color = Color(0.10f, 0.06f, 0.18f, 0.96f).toArgb()
                nc.drawRoundRect(left + spriteW * 0.10f, topY + spriteH * 0.22f, right - spriteW * 0.10f, floorY - spriteH * 0.12f, 6f, 6f, shapePaint)
                shapePaint.color = Color(0.85f * light, 0.45f * light, 1f * light, 0.92f).toArgb()
                nc.drawCircle(left + spriteW * 0.34f, topY + spriteH * 0.46f, (spriteW * 0.11f).coerceAtLeast(3f), shapePaint)
                nc.drawCircle(left + spriteW * 0.66f, topY + spriteH * 0.46f, (spriteW * 0.11f).coerceAtLeast(3f), shapePaint)
            }
            PropType.MEDICINE_CABINET -> {
                shapePaint.color = Color(0.92f * light, 0.98f * light, 0.98f * light, 0.96f).toArgb()
                nc.drawRoundRect(left + spriteW * 0.12f, topY + spriteH * 0.10f, right - spriteW * 0.12f, floorY - spriteH * 0.12f, 8f, 8f, shapePaint)
                shapePaint.color = android.graphics.Color.rgb(220, 38, 38)
                nc.drawRect(screenX - spriteW * 0.06f, topY + spriteH * 0.30f, screenX + spriteW * 0.06f, topY + spriteH * 0.62f, shapePaint)
                nc.drawRect(screenX - spriteW * 0.16f, topY + spriteH * 0.41f, screenX + spriteW * 0.16f, topY + spriteH * 0.51f, shapePaint)
            }
            PropType.KITCHEN_SINK -> {
                // Stainless steel basin + curved chrome faucet + animated water drip
                shapePaint.color = Color(0.75f * light, 0.85f * light, 0.92f * light, 0.95f).toArgb()
                nc.drawRoundRect(left + spriteW * 0.10f, topY + spriteH * 0.44f, right - spriteW * 0.10f, topY + spriteH * 0.62f, 6f, 6f, shapePaint)
                shapePaint.color = Color(0.10f, 0.25f, 0.40f, 0.9f).toArgb()
                nc.drawRoundRect(left + spriteW * 0.18f, topY + spriteH * 0.47f, right - spriteW * 0.18f, topY + spriteH * 0.58f, 4f, 4f, shapePaint)
                shapePaint.color = Color(0.88f * light, 0.94f * light, 1f * light, 0.96f).toArgb()
                nc.drawRect(screenX - spriteW * 0.05f, topY + spriteH * 0.20f, screenX + spriteW * 0.05f, topY + spriteH * 0.46f, shapePaint)
                val dropY = topY + spriteH * (0.34f + ((sysTime / 45L) % 12L) / 60f)
                shapePaint.color = Color(0.22f, 0.74f, 0.97f, 0.95f).toArgb()
                nc.drawCircle(screenX, dropY, (spriteW * 0.055f).coerceAtLeast(3f), shapePaint)
            }
            PropType.OLD_RADIO -> {
                val staticOn = state.radioHaunting && ((sysTime / 120L) % 2L == 0L)
                shapePaint.color = Color(0.32f * light, 0.20f * light, 0.08f * light, 0.96f).toArgb()
                nc.drawRoundRect(left + spriteW * 0.10f, topY + spriteH * 0.24f, right - spriteW * 0.10f, floorY - spriteH * 0.12f, 8f, 8f, shapePaint)
                shapePaint.color = if (staticOn) Color(0.98f, 0.75f, 0.14f, 1f).toArgb() else Color(0.45f * light, 0.32f * light, 0.08f * light, 0.9f).toArgb()
                nc.drawRect(left + spriteW * 0.18f, topY + spriteH * 0.34f, right - spriteW * 0.18f, topY + spriteH * 0.48f, shapePaint)
                shapePaint.color = android.graphics.Color.argb(140, 20, 12, 8)
                nc.drawCircle(screenX, topY + spriteH * 0.68f, (spriteW * 0.16f).coerceAtLeast(4f), shapePaint)
            }
            PropType.CURSED_PAINTING -> {
                shapePaint.color = Color(0.28f * light, 0.16f * light, 0.08f * light, 0.98f).toArgb()
                nc.drawRoundRect(left + spriteW * 0.06f, topY + spriteH * 0.08f, right - spriteW * 0.06f, floorY - spriteH * 0.12f, 6f, 6f, shapePaint)
                shapePaint.color = Color(0.08f, 0.04f, 0.05f, 0.96f).toArgb()
                nc.drawRect(left + spriteW * 0.14f, topY + spriteH * 0.15f, right - spriteW * 0.14f, floorY - spriteH * 0.19f, shapePaint)
                val eyeAlpha = if (state.sanity < 80f) 235 else 155
                shapePaint.color = android.graphics.Color.argb(eyeAlpha, 239, 68, 68)
                val gazeShift = sin(sysTime * 0.002f) * spriteW * 0.03f
                nc.drawCircle(screenX - spriteW * 0.11f + gazeShift, topY + spriteH * 0.42f, (spriteW * 0.05f).coerceAtLeast(2.5f), shapePaint)
                nc.drawCircle(screenX + spriteW * 0.11f + gazeShift, topY + spriteH * 0.42f, (spriteW * 0.05f).coerceAtLeast(2.5f), shapePaint)
            }
            PropType.STREET_SIGN -> {
                // Realistic Brazilian street plaque with real street name and neighborhood
                // Metallic pole
                shapePaint.color = Color(0.28f * light, 0.30f * light, 0.35f * light, 0.98f).toArgb()
                nc.drawRect(screenX - spriteW * 0.045f, topY + spriteH * 0.38f, screenX + spriteW * 0.045f, floorY, shapePaint)

                // Blue street plaque body
                val plateLeft = left + spriteW * 0.04f
                val plateRight = right - spriteW * 0.04f
                val plateTop = topY + spriteH * 0.08f
                val plateBottom = topY + spriteH * 0.46f

                // Outer border
                shapePaint.color = Color(0.95f, 0.95f, 0.95f, 0.95f).toArgb()
                nc.drawRoundRect(plateLeft - 2f, plateTop - 2f, plateRight + 2f, plateBottom + 2f, 6f, 6f, shapePaint)

                // Dark royal blue background
                shapePaint.color = Color(0.04f, 0.22f, 0.58f, 0.98f).toArgb()
                nc.drawRoundRect(plateLeft, plateTop, plateRight, plateBottom, 5f, 5f, shapePaint)

                // Yellow mini accent stripe
                shapePaint.color = Color(0.96f, 0.78f, 0.12f, 0.95f).toArgb()
                nc.drawRect(plateLeft + 4f, plateTop + 3f, plateLeft + 12f, plateBottom - 3f, shapePaint)

                // Text on street sign
                val stName = state.userRealStreetName ?: "RUA DA MEIA-NOITE"
                val bairro = state.userRealNeighborhood ?: "BAIRRO SILENCIOSO"
                val oldAlign = labelPaint.textAlign
                labelPaint.textAlign = Paint.Align.LEFT
                labelPaint.color = android.graphics.Color.WHITE
                labelPaint.textSize = (spriteW * 0.085f).coerceIn(9f, 15f)
                nc.drawText("RUA", plateLeft + 18f, plateTop + (plateBottom - plateTop) * 0.32f, labelPaint)

                labelPaint.textSize = (spriteW * 0.11f).coerceIn(11f, 19f)
                val displayStreet = if (stName.length > 18) stName.take(16) + ".." else stName
                nc.drawText(displayStreet.uppercase(), plateLeft + 18f, plateTop + (plateBottom - plateTop) * 0.62f, labelPaint)

                labelPaint.textSize = (spriteW * 0.075f).coerceIn(8f, 13f)
                labelPaint.color = android.graphics.Color.LTGRAY
                val displayBairro = if (bairro.length > 20) bairro.take(18) + ".." else bairro
                nc.drawText(displayBairro.uppercase(), plateLeft + 18f, plateTop + (plateBottom - plateTop) * 0.88f, labelPaint)
                labelPaint.textAlign = oldAlign
            }
            PropType.STREET_LAMP -> {
                // Realistic concrete urban street pole with curved arm, hanging wires, amber sodium light
                // Tall concrete pole
                shapePaint.color = Color(0.38f * light, 0.40f * light, 0.42f * light, 0.98f).toArgb()
                nc.drawRoundRect(screenX - spriteW * 0.08f, topY + spriteH * 0.18f, screenX + spriteW * 0.08f, floorY, 4f, 4f, shapePaint)

                // Metal curved arm extending to the side
                shapePaint.color = Color(0.20f * light, 0.22f * light, 0.24f * light, 0.98f).toArgb()
                nc.drawRect(screenX - spriteW * 0.08f, topY + spriteH * 0.14f, screenX + spriteW * 0.42f, topY + spriteH * 0.19f, shapePaint)

                // Sodium vapor luminaire / lantern
                shapePaint.color = Color(0.98f, 0.75f, 0.14f, 0.95f).toArgb()
                nc.drawOval(screenX + spriteW * 0.26f, topY + spriteH * 0.18f, screenX + spriteW * 0.44f, topY + spriteH * 0.24f, shapePaint)

                // Glowing amber cone beneath
                shapePaint.color = android.graphics.Color.argb((70 * light).toInt(), 251, 191, 36)
                nc.drawOval(screenX + spriteW * 0.10f, floorY - spriteH * 0.10f, screenX + spriteW * 0.60f, floorY + spriteH * 0.10f, shapePaint)

                // Overhead hanging power cables
                shapePaint.color = Color(0.12f * light, 0.12f * light, 0.14f * light, 0.85f).toArgb()
                nc.drawLine(left - spriteW * 0.5f, topY + spriteH * 0.22f, screenX, topY + spriteH * 0.25f, shapePaint)
                nc.drawLine(screenX, topY + spriteH * 0.25f, right + spriteW * 0.5f, topY + spriteH * 0.22f, shapePaint)
            }
            PropType.BAKERY_CORNER -> {
                // Padaria da Esquina facade with warm glowing vitrine window and sign
                shapePaint.color = Color(0.55f * light, 0.28f * light, 0.12f * light, 0.98f).toArgb()
                nc.drawRoundRect(left, topY, right, floorY, 8f, 8f, shapePaint)
                // Warm glowing storefront window
                shapePaint.color = Color(0.98f, 0.85f, 0.45f, 0.95f).toArgb()
                nc.drawRoundRect(left + spriteW * 0.12f, topY + spriteH * 0.25f, right - spriteW * 0.12f, topY + spriteH * 0.75f, 6f, 6f, shapePaint)
                // Awning (toldo listrado)
                shapePaint.color = Color(0.85f, 0.22f, 0.12f, 0.98f).toArgb()
                nc.drawRect(left - 4f, topY, right + 4f, topY + spriteH * 0.22f, shapePaint)
            }
            PropType.BUS_STOP -> {
                // Ponto de ônibus shelter with glass wall and bench
                shapePaint.color = Color(0.20f * light, 0.25f * light, 0.30f * light, 0.95f).toArgb()
                nc.drawRect(left, topY, right, floorY, shapePaint)
                shapePaint.color = Color(0.35f, 0.65f, 0.90f, 0.55f).toArgb()
                nc.drawRoundRect(left + spriteW * 0.10f, topY + spriteH * 0.15f, right - spriteW * 0.10f, floorY - spriteH * 0.20f, 4f, 4f, shapePaint)
            }
            PropType.CORNER_STORE -> {
                // Mercado da esquina with green storefront and roll-up metal shutter
                shapePaint.color = Color(0.12f * light, 0.38f * light, 0.20f * light, 0.98f).toArgb()
                nc.drawRoundRect(left, topY, right, floorY, 8f, 8f, shapePaint)
                shapePaint.color = Color(0.85f * light, 0.90f * light, 0.92f * light, 0.90f).toArgb()
                nc.drawRect(left + spriteW * 0.15f, topY + spriteH * 0.30f, right - spriteW * 0.15f, floorY - spriteH * 0.10f, shapePaint)
            }
            else -> {
                // Slatted cabinet / door handle / emblem bar
                shapePaint.color = Color(1f * light, 0.9f * light, 0.6f * light, 0.85f).toArgb()
                nc.drawCircle(right - spriteW * 0.22f, topY + spriteH * 0.5f, (spriteW * 0.08f).coerceAtLeast(3f), shapePaint)
                shapePaint.color = Color(0f, 0f, 0f, 0.28f).toArgb()
                nc.drawRect(left + spriteW * 0.15f, topY + spriteH * 0.16f, right - spriteW * 0.15f, topY + spriteH * 0.36f, shapePaint)
            }
        }

        if (isNearby) {
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = 4.5f
            shapePaint.color = android.graphics.Color.YELLOW
            nc.drawRoundRect(left, topY, right, floorY, 10f, 10f, shapePaint)
            shapePaint.style = Paint.Style.FILL
        }

        if (transformY < 6.0f) {
            labelPaint.textSize = (spriteW * 0.15f).coerceIn(12f, 25f)
            labelPaint.color = if (isNearby) android.graphics.Color.YELLOW else android.graphics.Color.WHITE
            nc.drawText(prop.type.label.uppercase(), screenX, topY - 12f, labelPaint)
        }
        nc.restore()
    }
}

private fun DrawScope.drawVolumetricCharacter3D(
    npc: NpcEntity,
    screenX: Float,
    horizonY: Float,
    spriteSize: Float,
    transformY: Float,
    viewAngle: Float,
    light: Float,
    clipLeft: Float,
    clipRight: Float,
    sysTime: Long,
    shapePaint: Paint,
    labelPaint: Paint
) {
    val speedRate = if (npc.isRunning) 0.016f else 0.008f
    val walkPhase = sysTime * speedRate + npc.animPhase
    val relYaw = npc.yaw - (viewAngle + PI.toFloat())
    val floorY = horizonY + (size.height * 0.46f) / transformY
    val charScale = spriteSize * 0.62f

    drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        nc.save()
        nc.clipRect(clipLeft, 0f, clipRight, size.height)

        drawArticulatedCharacter3D(
            drawScope = this,
            type = npc.type,
            centerX = screenX,
            groundY = floorY,
            scale = charScale,
            relYaw = relYaw,
            pitch = 0.08f,
            walkPhase = walkPhase,
            isRunning = npc.isRunning,
            light = light,
            sysTime = sysTime,
            shapePaint = shapePaint,
            headOnly = false
        )

        if (transformY < 8.2f) {
            labelPaint.textSize = (spriteSize * 0.145f).coerceIn(12f, 26f)
            labelPaint.color = if (npc.type.isHostile) android.graphics.Color.rgb(255, 95, 95) else android.graphics.Color.rgb(120, 255, 165)
            val tag = npc.speechBubble ?: npc.type.displayName.uppercase()
            nc.drawText(tag, screenX, floorY - charScale * 1.92f, labelPaint)
        }
        nc.restore()
    }
}

private fun DrawScope.drawFirstPersonFlashlightViewmodel(
    w: Float,
    h: Float,
    bobX: Float,
    bobY: Float,
    flashlightOn: Boolean
) {
    val baseX = w * 0.78f + bobX * 1.4f
    val baseY = h * 0.84f + bobY * 1.4f
    val bodyW = minOf(w, h) * 0.16f
    val bodyH = minOf(w, h) * 0.075f

    // 3D Flashlight Barrel angled toward center
    drawOval(
        color = Color(0xFF1F2937),
        topLeft = Offset(baseX - bodyW * 0.5f, baseY - bodyH * 0.5f),
        size = Size(bodyW, bodyH)
    )
    drawCircle(
        color = if (flashlightOn) Color(0xFFFEF08A) else Color(0xFF4B5563),
        radius = bodyH * 0.42f,
        center = Offset(baseX - bodyW * 0.38f, baseY)
    )
    if (flashlightOn) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x55FEF08A), Color.Transparent),
                center = Offset(baseX - bodyW * 0.45f, baseY),
                radius = bodyW * 0.9f
            ),
            radius = bodyW * 0.9f,
            center = Offset(baseX - bodyW * 0.45f, baseY)
        )
    }
}

private fun DrawScope.drawPhantomWatcher3D(
    screenX: Float,
    horizonY: Float,
    spriteW: Float,
    spriteH: Float,
    transformY: Float,
    clipLeft: Float,
    clipRight: Float,
    sysTime: Long,
    shapePaint: Paint,
    labelPaint: Paint
) {
    val floorY = horizonY + (size.height * 0.46f) / transformY
    val topY = floorY - spriteH
    val sway = sin(sysTime * 0.008f) * spriteW * 0.08f

    drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        nc.save()
        nc.clipRect(clipLeft, 0f, clipRight, size.height)

        // Winged entity body & feathered wings ("olhos com asas")
        shapePaint.shader = null
        shapePaint.style = Paint.Style.FILL
        val wingFlap = sin(sysTime * 0.02f) * spriteW * 0.18f
        shapePaint.color = android.graphics.Color.argb(215, 30, 8, 12)
        nc.drawOval(screenX - spriteW * 0.85f - wingFlap, topY + spriteH * 0.12f, screenX - spriteW * 0.12f, topY + spriteH * 0.58f, shapePaint)
        nc.drawOval(screenX + spriteW * 0.12f, topY + spriteH * 0.12f, screenX + spriteW * 0.85f + wingFlap, topY + spriteH * 0.58f, shapePaint)

        // Void central head
        shapePaint.color = android.graphics.Color.argb(245, 8, 3, 6)
        nc.drawCircle(screenX + sway, topY + spriteH * 0.28f, spriteW * 0.28f, shapePaint)

        // Giant glowing blood-red iris with vertical slit pupil
        val eyePulse = 0.70f + 0.30f * sin(sysTime * 0.025f)
        shapePaint.color = Color(0.96f, 0.12f, 0.18f, eyePulse).toArgb()
        nc.drawCircle(screenX + sway, topY + spriteH * 0.28f, spriteW * 0.14f, shapePaint)

        shapePaint.color = android.graphics.Color.argb(255, 0, 0, 0)
        nc.drawRect(screenX + sway - 3.5f, topY + spriteH * 0.18f, screenX + sway + 3.5f, topY + spriteH * 0.38f, shapePaint)

        // Multiple smaller floating eyes around ("olhos por todo lugar")
        for (i in 0 until 6) {
            val angle = sysTime * 0.005f + i * 1.047f
            val orbitX = screenX + cos(angle) * (spriteW * 0.65f)
            val orbitY = topY + spriteH * 0.22f + sin(angle * 1.3f) * (spriteH * 0.42f)
            shapePaint.color = android.graphics.Color.argb(230, 239, 68, 68)
            nc.drawCircle(orbitX, orbitY, spriteW * 0.07f, shapePaint)
            shapePaint.color = android.graphics.Color.argb(255, 0, 0, 0)
            nc.drawCircle(orbitX, orbitY, spriteW * 0.025f, shapePaint)
        }

        if (transformY < 9.5f) {
            labelPaint.textSize = (spriteW * 0.13f).coerceIn(11f, 22f)
            labelPaint.color = android.graphics.Color.argb(230, 239, 68, 68)
            nc.drawText("OLHOS COM ASAS", screenX + sway, topY - 8f, labelPaint)
        }
        nc.restore()
    }
}

private fun DrawScope.drawProceduralWingedEye3D(
    screenX: Float,
    horizonY: Float,
    spriteW: Float,
    spriteH: Float,
    transformY: Float,
    clipLeft: Float,
    clipRight: Float,
    wingPhase: Float,
    sysTime: Long,
    shapePaint: Paint,
    labelPaint: Paint
) {
    val floorY = horizonY + (size.height * 0.46f) / transformY
    val topY = floorY - spriteH
    val eyeCenterY = topY + spriteH * 0.45f
    val eyeRadius = spriteW * 0.22f

    drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        nc.save()
        nc.clipRect(clipLeft, 0f, clipRight, size.height)

        // 1. Volumetric Floor Shadow
        shapePaint.color = android.graphics.Color.argb(85, 0, 0, 0)
        nc.drawOval(screenX - eyeRadius * 1.8f, floorY - 6f, screenX + eyeRadius * 1.8f, floorY + 6f, shapePaint)

        // 2. Feathered Wings (Dynamic 3D Flapping)
        val flapAngle = sin(wingPhase) * 0.45f
        shapePaint.style = Paint.Style.FILL

        // Left Wing
        nc.save()
        nc.translate(screenX - eyeRadius * 0.65f, eyeCenterY)
        nc.rotate(-32f + flapAngle * 42f)
        for (f in 0..3) {
            val fLen = spriteW * (0.64f - f * 0.08f)
            val fWidth = spriteH * 0.16f
            val fOffset = -f * (fWidth * 0.55f)
            shapePaint.color = if (f % 2 == 0) android.graphics.Color.argb(220, 32, 10, 18) else android.graphics.Color.argb(240, 16, 4, 10)
            nc.drawOval(-fLen, fOffset - fWidth * 0.5f, 0f, fOffset + fWidth * 0.5f, shapePaint)
            shapePaint.color = android.graphics.Color.argb(130, 220, 38, 38)
            nc.drawLine(-fLen * 0.88f, fOffset, 0f, fOffset, shapePaint)
        }
        nc.restore()

        // Right Wing
        nc.save()
        nc.translate(screenX + eyeRadius * 0.65f, eyeCenterY)
        nc.rotate(32f - flapAngle * 42f)
        for (f in 0..3) {
            val fLen = spriteW * (0.64f - f * 0.08f)
            val fWidth = spriteH * 0.16f
            val fOffset = -f * (fWidth * 0.55f)
            shapePaint.color = if (f % 2 == 0) android.graphics.Color.argb(220, 32, 10, 18) else android.graphics.Color.argb(240, 16, 4, 10)
            nc.drawOval(0f, fOffset - fWidth * 0.5f, fLen, fOffset + fWidth * 0.5f, shapePaint)
            shapePaint.color = android.graphics.Color.argb(130, 220, 38, 38)
            nc.drawLine(0f, fOffset, fLen * 0.88f, fOffset, shapePaint)
        }
        nc.restore()

        // 3. Central Eyeball with Red Veins
        shapePaint.color = android.graphics.Color.argb(245, 238, 225, 228)
        nc.drawCircle(screenX, eyeCenterY, eyeRadius, shapePaint)

        shapePaint.color = android.graphics.Color.argb(170, 220, 38, 38)
        shapePaint.strokeWidth = 2.2f
        for (v in 0 until 8) {
            val vAngle = v * (Math.PI / 4.0)
            val vx1 = screenX + cos(vAngle).toFloat() * (eyeRadius * 0.5f)
            val vy1 = eyeCenterY + sin(vAngle).toFloat() * (eyeRadius * 0.5f)
            val vx2 = screenX + cos(vAngle).toFloat() * eyeRadius
            val vy2 = eyeCenterY + sin(vAngle).toFloat() * eyeRadius
            nc.drawLine(vx1, vy1, vx2, vy2, shapePaint)
        }

        // 4. Glowing Iris
        val pulse = 0.85f + 0.15f * sin(sysTime * 0.015f)
        shapePaint.color = Color(0.92f, 0.15f, 0.25f, pulse).toArgb()
        nc.drawCircle(screenX, eyeCenterY, eyeRadius * 0.54f, shapePaint)

        shapePaint.color = Color(0.98f, 0.40f, 0.15f, pulse).toArgb()
        nc.drawCircle(screenX, eyeCenterY, eyeRadius * 0.36f, shapePaint)

        // 5. Vertical Tracking Pupil
        shapePaint.color = android.graphics.Color.argb(255, 0, 0, 0)
        val pupilW = eyeRadius * 0.13f
        val pupilH = eyeRadius * 0.42f
        nc.drawOval(screenX - pupilW, eyeCenterY - pupilH, screenX + pupilW, eyeCenterY + pupilH, shapePaint)

        // 6. Corneal Glint
        shapePaint.color = android.graphics.Color.argb(230, 255, 255, 255)
        nc.drawCircle(screenX - eyeRadius * 0.22f, eyeCenterY - eyeRadius * 0.22f, eyeRadius * 0.11f, shapePaint)

        // Label in 3D
        if (transformY < 8.5f) {
            labelPaint.textSize = (spriteW * 0.13f).coerceIn(11f, 22f)
            labelPaint.color = android.graphics.Color.argb(240, 248, 113, 113)
            nc.drawText("OLHO COM ASAS 3D", screenX, topY - 8f, labelPaint)
        }
        nc.restore()
    }
}

private fun DrawScope.drawAnalogHorrorPostFx(
    w: Float,
    h: Float,
    dangerLevel: Float,
    noiseLevel: Float,
    sanity: Float,
    whisperText: String?,
    sysTime: Long,
    labelPaint: Paint,
    isGlitchNight: Boolean = false
) {
    val lineStep = if (isGlitchNight) 6f else 10f
    var y = 0f
    while (y < h) {
        drawLine(
            color = if (isGlitchNight && ((y / 6f).toInt() % 4 == 0)) Color(0xFFEC4899).copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.12f),
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = 1.4f
        )
        y += lineStep
    }

    val sanityStress = ((82f - sanity).coerceAtLeast(0f) / 82f).coerceIn(0f, 1f)
    val intensity = maxOf(dangerLevel, (noiseLevel - 45f).coerceAtLeast(0f) / 55f, sanityStress * 0.92f, if (isGlitchNight) 0.65f else 0f).coerceIn(0f, 1f)
    if (intensity > 0.08f) {
        val glitchCount = (intensity * (if (isGlitchNight) 16 else 9)).toInt().coerceAtLeast(1)
        for (g in 0 until glitchCount) {
            val seed = ((sysTime / 55L) + g * 31L) % 997L
            val gy = (seed / 997f) * h
            val gh = 4f + (seed % 14)
            val shift = ((seed % 42) - 21) * intensity
            drawRect(
                color = when {
                    isGlitchNight && g % 3 == 0 -> Color(0xFFA855F7).copy(alpha = 0.38f)
                    g % 2 == 0 -> Color(0xFFEF4444).copy(alpha = 0.25f * intensity)
                    else -> Color(0xFF38BDF8).copy(alpha = 0.22f * intensity)
                },
                topLeft = Offset(shift, gy),
                size = Size(w, gh)
            )
        }
    }

    // Subliminal Psychological Horror Flash Text
    val activeSubliminal = whisperText ?: when {
        isGlitchNight && ((sysTime / 320L) % 3L == 0L) -> "0x3AM // REALIDADE CORROMPIDA // TUDO FORA DO LUGAR"
        isGlitchNight && ((sysTime / 320L) % 3L == 1L) -> "ANOMALIA: ENCONTRE A SAÍDA NA RUA ESCURA!"
        sanity < 68f && ((sysTime / 290L) % 6L == 0L) -> "NÃO SE MEXA... ELA ESTÁ OUVINDO"
        else -> null
    }
    if (activeSubliminal != null) {
        drawIntoCanvas { canvas ->
            labelPaint.textSize = (minOf(w, h) * 0.048f).coerceIn(18f, 38f)
            labelPaint.color = if (isGlitchNight) android.graphics.Color.argb(220, 236, 72, 153) else android.graphics.Color.argb(165, 248, 113, 113)
            canvas.nativeCanvas.drawText(
                activeSubliminal,
                w * 0.5f + sin(sysTime * 0.03f) * 10f,
                h * 0.24f,
                labelPaint
            )
        }
    }

    if (sanity < 75f) {
        val eyeCount = ((75f - sanity) / 10f).toInt().coerceIn(1, 10)
        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            val p = android.graphics.Paint().apply { style = android.graphics.Paint.Style.FILL }
            for (e in 0 until eyeCount) {
                val ex = ((e * 1739L + sysTime / 45L) % (w.toInt())).toFloat()
                val ey = ((e * 823L + (sysTime / 30L) * (e + 1)) % (h.toInt())).toFloat()
                p.color = android.graphics.Color.argb((130 + e * 14).coerceAtMost(245), 239, 68, 68)
                nc.drawOval(ex - 24f, ey - 14f, ex + 24f, ey + 14f, p)
                p.color = android.graphics.Color.argb(255, 220, 20, 20)
                nc.drawCircle(ex, ey, 9f, p)
                p.color = android.graphics.Color.argb(255, 0, 0, 0)
                nc.drawCircle(ex, ey, 3f, p)
            }
        }
    }

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFF7F1D1D).copy(alpha = 0.12f + intensity * 0.50f),
                Color.Black.copy(alpha = (0.62f + sanityStress * 0.24f).coerceIn(0.6f, 0.90f))
            ),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = maxOf(w, h) * 0.65f
        ),
        size = size
    )
}
