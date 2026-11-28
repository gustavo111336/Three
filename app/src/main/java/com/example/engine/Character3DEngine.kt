package com.example.engine

import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.NpcType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private enum class PartShape {
    SPHERE,
    OVAL_WIDE,
    OVAL_TALL,
    RING,
    CHINELO_3D,
    LOLLIPOP_STICK,
    FLASHLIGHT_3D
}

private class Prim3D(
    var x: Float,
    var y: Float,
    var z: Float,
    var r: Float,
    var color: Color,
    var shape: PartShape = PartShape.SPHERE,
    var shaded: Boolean = true,
    var secondaryColor: Color = Color.White,
    var angleHint: Float = 0f,
    var pz: Float = 0f,
    var sx: Float = 0f,
    var sy: Float = 0f,
    var sr: Float = 0f
)

private fun Color.scaleLight(factor: Float): Color = Color(
    red = (red * factor).coerceIn(0f, 1f),
    green = (green * factor).coerceIn(0f, 1f),
    blue = (blue * factor).coerceIn(0f, 1f),
    alpha = alpha
)

/**
 * Shared True-3D Articulated Character Renderer used BOTH in the First-Person 3D World
 * and in interactive 360-degree Turntable Menus, Cameras, Encounters, and Jumpscares.
 */
fun drawArticulatedCharacter3D(
    drawScope: DrawScope,
    type: NpcType,
    centerX: Float,
    groundY: Float,
    scale: Float,
    relYaw: Float,
    pitch: Float,
    walkPhase: Float,
    isRunning: Boolean,
    light: Float,
    sysTime: Long,
    shapePaint: Paint,
    headOnly: Boolean = false
) {
    val cosY = cos(relYaw)
    val sinY = sin(relYaw)
    val cosP = cos(pitch)
    val sinP = sin(pitch)

    val amp = if (headOnly) 0f else if (isRunning) 0.34f else 0.19f
    val legSwing = sin(walkPhase) * amp
    val armSwing = -legSwing * 1.15f
    val bob = if (headOnly) sin(walkPhase * 0.6f) * 0.02f else abs(cos(walkPhase)) * (if (isRunning) 0.065f else 0.03f)

    val skinTone = when (type) {
        NpcType.MOM -> Color(0xFFF3C6A5)
        NpcType.DAD -> Color(0xFFE6B692)
        NpcType.GRANDPA -> Color(0xFFDFB99B)
        NpcType.GRANDMA -> Color(0xFFF0C7AE)
        NpcType.OLDER_BROTHER -> Color(0xFFE9BA97)
        NpcType.SISTER -> Color(0xFFFAD2BA)
        NpcType.LITTLE_BROTHER_ENZO -> Color(0xFFF6C49E)
        NpcType.COOP_FRIEND -> Color(0xFFE8BC96)
    }

    val hairColor = when (type) {
        NpcType.MOM -> Color(0xFF3F1D14)
        NpcType.DAD -> Color(0xFF27272A)
        NpcType.GRANDPA, NpcType.GRANDMA -> Color(0xFFE2E8F0)
        NpcType.OLDER_BROTHER -> Color(0xFF1E1B4B)
        NpcType.SISTER -> Color(0xFF831843)
        NpcType.LITTLE_BROTHER_ENZO -> Color(0xFF9A3412)
        NpcType.COOP_FRIEND -> Color(0xFF0F172A)
    }

    val pivotY = if (headOnly) groundY - scale * 0.48f else groundY - scale * (0.94f + bob)
    val parts = ArrayList<Prim3D>(34)

    if (!headOnly) {
        // Legs & Shoes
        val shoeColor = Color(0xFF1E293B)
        val pantsColor = when (type) {
            NpcType.MOM -> Color(0xFF450A0A)
            NpcType.SISTER -> Color(0xFFBE185D)
            NpcType.COOP_FRIEND -> Color(0xFF064E3B)
            else -> Color(0xFF1F2937)
        }
        parts.add(Prim3D(-0.17f, 0.86f - abs(legSwing) * 0.14f, legSwing, 0.12f, shoeColor, PartShape.OVAL_WIDE))
        parts.add(Prim3D(0.17f, 0.86f - abs(legSwing) * 0.14f, -legSwing, 0.12f, shoeColor, PartShape.OVAL_WIDE))
        parts.add(Prim3D(-0.16f, 0.62f, legSwing * 0.65f, 0.13f, pantsColor, PartShape.OVAL_TALL))
        parts.add(Prim3D(0.16f, 0.62f, -legSwing * 0.65f, 0.13f, pantsColor, PartShape.OVAL_TALL))

        // 3D Torso & Shoulders
        parts.add(Prim3D(0f, 0.25f, 0f, 0.30f, type.baseColor, PartShape.OVAL_TALL))
        parts.add(Prim3D(0f, 0.04f, 0.04f, 0.28f, type.accentColor.scaleLight(0.88f), PartShape.OVAL_WIDE))
        parts.add(Prim3D(-0.26f, 0.02f, 0f, 0.15f, type.baseColor))
        parts.add(Prim3D(0.26f, 0.02f, 0f, 0.15f, type.baseColor))

        // Torso Details (Apron / Tie / Hoodie / Backpack)
        when (type) {
            NpcType.MOM -> parts.add(Prim3D(0f, 0.20f, 0.20f, 0.19f, Color(0xFFF8FAFC), PartShape.OVAL_TALL))
            NpcType.DAD -> parts.add(Prim3D(0f, 0.14f, 0.24f, 0.10f, Color(0xFFEF4444), PartShape.OVAL_TALL))
            NpcType.OLDER_BROTHER -> parts.add(Prim3D(0f, -0.08f, -0.22f, 0.22f, Color(0xFF4338CA), PartShape.OVAL_WIDE))
            NpcType.COOP_FRIEND -> parts.add(Prim3D(0f, 0.14f, -0.26f, 0.22f, Color(0xFF047857), PartShape.OVAL_TALL))
            else -> {}
        }

        // Arms & Hands
        parts.add(Prim3D(-0.37f, 0.18f, armSwing, 0.11f, type.accentColor, PartShape.OVAL_TALL))
        parts.add(Prim3D(-0.39f, 0.34f, armSwing * 1.25f, 0.095f, skinTone))

        val rightArmZ = if (type == NpcType.MOM && isRunning) 0.32f else -armSwing
        val rightHandY = if (type == NpcType.MOM) 0.10f - sin(sysTime * 0.01f) * 0.08f else 0.34f
        parts.add(Prim3D(0.37f, 0.16f, rightArmZ, 0.11f, type.accentColor, PartShape.OVAL_TALL))
        parts.add(Prim3D(0.40f, rightHandY, rightArmZ * 1.25f, 0.095f, skinTone))

        // Held 3D Character Props (spin naturally in 3D!)
        when (type) {
            NpcType.MOM -> {
                parts.add(
                    Prim3D(
                        x = 0.56f,
                        y = rightHandY - 0.16f,
                        z = rightArmZ + 0.24f,
                        r = 0.23f,
                        color = Color(0xFFEF4444),
                        shape = PartShape.CHINELO_3D,
                        secondaryColor = Color(0xFFFACC15),
                        angleHint = ((sysTime * 0.35f) % 360f)
                    )
                )
            }
            NpcType.DAD -> {
                parts.add(
                    Prim3D(
                        x = 0.44f,
                        y = 0.28f,
                        z = rightArmZ + 0.28f,
                        r = 0.16f,
                        color = Color(0xFFFACC15),
                        shape = PartShape.FLASHLIGHT_3D,
                        secondaryColor = Color(0xFFFEF08A)
                    )
                )
            }
            NpcType.SISTER -> {
                parts.add(
                    Prim3D(
                        x = 0.46f,
                        y = 0.16f,
                        z = 0.22f,
                        r = 0.17f,
                        color = Color(0xFFEC4899),
                        shape = PartShape.LOLLIPOP_STICK,
                        secondaryColor = Color(0xFFFCE7F3)
                    )
                )
            }
            NpcType.LITTLE_BROTHER_ENZO -> {
                val orbAngle = sysTime * 0.0045f
                parts.add(
                    Prim3D(
                        x = cos(orbAngle) * 0.54f,
                        y = -0.18f + sin(orbAngle * 2f) * 0.12f,
                        z = sin(orbAngle) * 0.54f,
                        r = 0.13f,
                        color = Color(0xFFFB923C),
                        secondaryColor = Color(0xFFFDE047)
                    )
                )
            }
            else -> {}
        }
    }

    val headY = if (headOnly) 0f else -0.44f
    val hScale = if (headOnly) 1.38f else 1.0f

    // Head Sphere
    parts.add(Prim3D(0f, headY, 0f, 0.34f * hScale, skinTone))

    // Left & Right Ears (visible on 3/4 and side profiles!)
    parts.add(Prim3D(-0.33f * hScale, headY + 0.02f, 0f, 0.085f * hScale, skinTone.scaleLight(0.88f)))
    parts.add(Prim3D(0.33f * hScale, headY + 0.02f, 0f, 0.085f * hScale, skinTone.scaleLight(0.88f)))

    // Back/Top Hair, Bun, Hood, or Cap (rotates realistically behind & around head)
    parts.add(Prim3D(0f, headY - 0.12f * hScale, -0.15f * hScale, 0.33f * hScale, hairColor))
    parts.add(Prim3D(0f, headY - 0.24f * hScale, 0.04f * hScale, 0.26f * hScale, hairColor, PartShape.OVAL_WIDE))
    when (type) {
        NpcType.MOM -> {
            // Mom's classic back bun & intense hair halo
            parts.add(Prim3D(0f, headY - 0.18f * hScale, -0.36f * hScale, 0.17f * hScale, hairColor))
        }
        NpcType.GRANDMA -> {
            parts.add(Prim3D(0f, headY - 0.28f * hScale, -0.26f * hScale, 0.18f * hScale, hairColor))
        }
        NpcType.SISTER -> {
            parts.add(Prim3D(-0.34f * hScale, headY - 0.16f * hScale, -0.10f * hScale, 0.15f * hScale, Color(0xFFF472B6)))
            parts.add(Prim3D(0.34f * hScale, headY - 0.16f * hScale, -0.10f * hScale, 0.15f * hScale, Color(0xFFF472B6)))
        }
        NpcType.LITTLE_BROTHER_ENZO -> {
            // Propeller Cap!
            parts.add(Prim3D(0f, headY - 0.32f * hScale, 0.04f * hScale, 0.25f * hScale, Color(0xFF2563EB), PartShape.OVAL_WIDE))
            parts.add(Prim3D(0f, headY - 0.44f * hScale, 0.04f * hScale, 0.10f * hScale, Color(0xFFFACC15), PartShape.OVAL_WIDE))
        }
        NpcType.OLDER_BROTHER, NpcType.COOP_FRIEND -> {
            val headphoneColor = if (type == NpcType.COOP_FRIEND) Color(0xFF38BDF8) else Color(0xFF6366F1)
            parts.add(Prim3D(-0.37f * hScale, headY, 0f, 0.10f * hScale, headphoneColor))
            parts.add(Prim3D(0.37f * hScale, headY, 0f, 0.10f * hScale, headphoneColor))
        }
        else -> {}
    }

    // 3D Protruding Nose (gives strong profile silhouette!)
    parts.add(Prim3D(0f, headY + 0.04f * hScale, 0.34f * hScale, 0.075f * hScale, skinTone.scaleLight(0.92f)))

    // Eyes & Pupils (placed on front hemisphere so head sphere naturally occludes them from behind!)
    val eyeZ = 0.29f * hScale
    val pupilZ = 0.34f * hScale
    val eyeX = 0.13f * hScale
    val eyeY = headY - 0.05f * hScale
    val pupilCol = if (type.isHostile) Color(0xFFDC2626) else Color(0xFF0F172A)

    parts.add(Prim3D(-eyeX, eyeY, eyeZ, 0.078f * hScale, Color.White, shaded = false))
    parts.add(Prim3D(eyeX, eyeY, eyeZ, 0.078f * hScale, Color.White, shaded = false))
    parts.add(Prim3D(-eyeX, eyeY, pupilZ, 0.042f * hScale, pupilCol, shaded = false))
    parts.add(Prim3D(eyeX, eyeY, pupilZ, 0.042f * hScale, pupilCol, shaded = false))

    if (type == NpcType.GRANDMA || type == NpcType.DAD) {
        val rim = if (type == NpcType.GRANDMA) Color(0xFFE2E8F0) else Color(0xFF1E293B)
        parts.add(Prim3D(-eyeX, eyeY, pupilZ + 0.01f, 0.10f * hScale, rim, PartShape.RING, shaded = false))
        parts.add(Prim3D(eyeX, eyeY, pupilZ + 0.01f, 0.10f * hScale, rim, PartShape.RING, shaded = false))
    }

    if (type == NpcType.GRANDPA) {
        parts.add(Prim3D(0f, headY + 0.11f * hScale, 0.33f * hScale, 0.11f * hScale, Color(0xFFE2E8F0), PartShape.OVAL_WIDE))
    }

    // Mouth
    val mouthColor = if (type.isHostile) Color(0xFF450A0A) else Color(0xFF1E293B)
    parts.add(
        Prim3D(
            x = 0f,
            y = headY + 0.17f * hScale,
            z = 0.30f * hScale,
            r = if (type.isHostile) 0.085f * hScale else 0.065f * hScale,
            color = mouthColor,
            shape = PartShape.OVAL_WIDE,
            shaded = false
        )
    )

    // 3D Transform & Perspective Projection
    val camDist = 4.0f
    for (p in parts) {
        val rx = p.x * cosY + p.z * sinY
        val rz = -p.x * sinY + p.z * cosY
        val py = p.y * cosP - rz * sinP
        val pz = p.y * sinP + rz * cosP
        val persp = camDist / (camDist + pz).coerceAtLeast(1.1f)
        p.pz = pz
        p.sx = centerX + rx * scale * persp
        p.sy = pivotY + py * scale * persp
        p.sr = p.r * scale * persp
    }

    // Painter's Algorithm Depth Sort (furthest back first, closest last)
    parts.sortByDescending { it.pz }

    drawScope.drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas

        // Ground shadow
        if (!headOnly) {
            shapePaint.shader = null
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = android.graphics.Color.argb((165 * light).toInt(), 0, 0, 0)
            nc.drawOval(
                centerX - scale * 0.56f,
                groundY - scale * 0.12f,
                centerX + scale * 0.56f,
                groundY + scale * 0.12f,
                shapePaint
            )
        }

        for (p in parts) {
            if (p.sr < 0.8f) continue
            val litColor = p.color.scaleLight(light)
            when (p.shape) {
                PartShape.SPHERE -> {
                    if (p.shaded && p.sr > 3f) {
                        val hi = Color(
                            red = (litColor.red + 0.28f * light).coerceIn(0f, 1f),
                            green = (litColor.green + 0.28f * light).coerceIn(0f, 1f),
                            blue = (litColor.blue + 0.28f * light).coerceIn(0f, 1f),
                            alpha = litColor.alpha
                        )
                        val sh = litColor.scaleLight(0.45f)
                        shapePaint.shader = RadialGradient(
                            p.sx - p.sr * 0.34f,
                            p.sy - p.sr * 0.34f,
                            p.sr * 1.35f,
                            intArrayOf(hi.toArgb(), litColor.toArgb(), sh.toArgb()),
                            floatArrayOf(0f, 0.58f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    } else {
                        shapePaint.shader = null
                        shapePaint.color = litColor.toArgb()
                    }
                    shapePaint.style = Paint.Style.FILL
                    nc.drawCircle(p.sx, p.sy, p.sr, shapePaint)
                }
                PartShape.OVAL_WIDE -> {
                    shapePaint.shader = null
                    shapePaint.style = Paint.Style.FILL
                    shapePaint.color = litColor.toArgb()
                    nc.drawOval(p.sx - p.sr * 1.25f, p.sy - p.sr * 0.72f, p.sx + p.sr * 1.25f, p.sy + p.sr * 0.72f, shapePaint)
                }
                PartShape.OVAL_TALL -> {
                    shapePaint.shader = null
                    shapePaint.style = Paint.Style.FILL
                    shapePaint.color = litColor.toArgb()
                    nc.drawOval(p.sx - p.sr * 0.82f, p.sy - p.sr * 1.22f, p.sx + p.sr * 0.82f, p.sy + p.sr * 1.22f, shapePaint)
                }
                PartShape.RING -> {
                    shapePaint.shader = null
                    shapePaint.style = Paint.Style.STROKE
                    shapePaint.strokeWidth = (p.sr * 0.22f).coerceAtLeast(1.8f)
                    shapePaint.color = litColor.toArgb()
                    nc.drawCircle(p.sx, p.sy, p.sr, shapePaint)
                    shapePaint.style = Paint.Style.FILL
                }
                PartShape.CHINELO_3D -> {
                    shapePaint.shader = null
                    shapePaint.style = Paint.Style.FILL
                    nc.save()
                    nc.translate(p.sx, p.sy)
                    nc.rotate(p.angleHint)
                    val cw = p.sr * 0.65f
                    val ch = p.sr * 1.20f
                    // Sole extrusion depth
                    shapePaint.color = litColor.scaleLight(0.48f).toArgb()
                    nc.drawRoundRect(-cw + 4f, -ch + 4f, cw + 4f, ch + 4f, cw * 0.7f, cw * 0.7f, shapePaint)
                    // Top red sole
                    shapePaint.color = litColor.toArgb()
                    nc.drawRoundRect(-cw, -ch, cw, ch, cw * 0.7f, cw * 0.7f, shapePaint)
                    // Gold Y-strap
                    shapePaint.style = Paint.Style.STROKE
                    shapePaint.strokeWidth = (p.sr * 0.16f).coerceAtLeast(2f)
                    shapePaint.color = p.secondaryColor.scaleLight(light).toArgb()
                    nc.drawLine(0f, -ch * 0.45f, -cw * 0.72f, ch * 0.25f, shapePaint)
                    nc.drawLine(0f, -ch * 0.45f, cw * 0.72f, ch * 0.25f, shapePaint)
                    shapePaint.style = Paint.Style.FILL
                    nc.restore()
                }
                PartShape.FLASHLIGHT_3D -> {
                    shapePaint.shader = null
                    shapePaint.style = Paint.Style.FILL
                    shapePaint.color = Color(0xFF334155).scaleLight(light).toArgb()
                    nc.drawRoundRect(p.sx - p.sr * 0.45f, p.sy - p.sr * 0.35f, p.sx + p.sr * 0.65f, p.sy + p.sr * 0.35f, 6f, 6f, shapePaint)
                    shapePaint.color = p.secondaryColor.scaleLight(light).toArgb()
                    nc.drawCircle(p.sx + p.sr * 0.6f, p.sy, p.sr * 0.36f, shapePaint)
                }
                PartShape.LOLLIPOP_STICK -> {
                    shapePaint.shader = null
                    shapePaint.style = Paint.Style.FILL
                    shapePaint.color = Color.White.scaleLight(light).toArgb()
                    nc.drawRect(p.sx - 2f, p.sy, p.sx + 2f, p.sy + p.sr * 1.8f, shapePaint)
                    shapePaint.color = litColor.toArgb()
                    nc.drawCircle(p.sx, p.sy, p.sr, shapePaint)
                    shapePaint.style = Paint.Style.STROKE
                    shapePaint.strokeWidth = (p.sr * 0.22f).coerceAtLeast(1.5f)
                    shapePaint.color = p.secondaryColor.scaleLight(light).toArgb()
                    nc.drawCircle(p.sx, p.sy, p.sr * 0.52f, shapePaint)
                    shapePaint.style = Paint.Style.FILL
                }
            }
        }
        shapePaint.shader = null
        shapePaint.style = Paint.Style.FILL
    }
}

/**
 * Interactive 3D Character Turntable Stage — automatically rotates 360° in real 3D
 * AND lets the player drag horizontally/vertically to inspect every angle of the character.
 */
@Composable
fun TurntableCharacter3D(
    type: NpcType,
    modifier: Modifier = Modifier,
    autoSpinSpeed: Float = 0.018f,
    headOnly: Boolean = false,
    isRunning: Boolean = false,
    enableDragSpin: Boolean = true,
    scaleMultiplier: Float = 1.0f
) {
    val inf = rememberInfiniteTransition(label = "char3d_${type.name}")
    val timeTick by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(7200, easing = LinearEasing)),
        label = "turntable_yaw"
    )
    val walkTick by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(if (isRunning) 480 else 920, easing = LinearEasing)),
        label = "turntable_walk"
    )
    var dragYawOffset by remember(type) { mutableFloatStateOf(0f) }
    var dragPitchOffset by remember(type) { mutableFloatStateOf(0.12f) }
    val shapePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }

    val dragModifier = if (enableDragSpin) {
        modifier.pointerInput(type) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                dragYawOffset += dragAmount.x * 0.014f
                dragPitchOffset = (dragPitchOffset + dragAmount.y * 0.006f).coerceIn(-0.45f, 0.55f)
            }
        }
    } else modifier

    Canvas(modifier = dragModifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Spotlight pedestal beneath 3D character
        if (!headOnly) {
            drawOval(
                brush = Brush.radialGradient(
                    listOf(type.accentColor.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.88f),
                    radius = minOf(w, h) * 0.42f
                ),
                topLeft = Offset(w * 0.14f, h * 0.74f),
                size = Size(w * 0.72f, h * 0.24f)
            )
        }

        val unitScale = (minOf(w, h) * (if (headOnly) 0.56f else 0.43f)) * scaleMultiplier
        val groundY = if (headOnly) h * 0.78f else h * 0.87f
        val yaw = if (autoSpinSpeed > 0f) timeTick * (autoSpinSpeed / 0.018f) + dragYawOffset else dragYawOffset

        drawArticulatedCharacter3D(
            drawScope = this,
            type = type,
            centerX = w * 0.5f,
            groundY = groundY,
            scale = unitScale,
            relYaw = yaw,
            pitch = dragPitchOffset,
            walkPhase = walkTick,
            isRunning = isRunning,
            light = 1.0f,
            sysTime = System.currentTimeMillis(),
            shapePaint = shapePaint,
            headOnly = headOnly
        )
    }
}

/**
 * Full-bleed live 3D Analog Horror Hallway & Particle Backdrop for ALL Menus (zero static PNG walls).
 */
@Composable
fun Horror3DMenuBackdrop(
    accentColor: Color = Color(0xFFEF4444),
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "menu_bg_3d")
    val drift by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing)),
        label = "bg_drift"
    )
    val flicker by inf.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "bg_flicker"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Deep obsidian room gradient
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF030408), Color(0xFF0A0E17), Color(0xFF050609))
            ),
            size = size
        )

        val vanishX = w * 0.58f + sin(drift) * (w * 0.04f)
        val vanishY = h * 0.42f + cos(drift * 0.7f) * (h * 0.025f)

        // 3D Perspective Corridor Ribs & Floor Grid
        for (ring in 1..6) {
            val t = ring / 6f
            val boxW = w * (0.12f + t * 0.95f)
            val boxH = h * (0.10f + t * 0.92f)
            val left = vanishX - boxW * 0.5f
            val top = vanishY - boxH * 0.46f
            drawRect(
                color = accentColor.copy(alpha = (0.04f + (1f - t) * 0.12f) * flicker),
                topLeft = Offset(left, top),
                size = Size(boxW, boxH),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
            )
        }

        // Radial perspective beams
        val corners = listOf(Offset(0f, 0f), Offset(w, 0f), Offset(w, h), Offset(0f, h))
        corners.forEach { corner ->
            drawLine(
                color = Color.White.copy(alpha = 0.055f * flicker),
                start = Offset(vanishX, vanishY),
                end = corner,
                strokeWidth = 1.4f
            )
        }

        // Floor perspective lines
        for (col in -5..5) {
            drawLine(
                color = Color(0xFF38BDF8).copy(alpha = 0.06f * flicker),
                start = Offset(vanishX + col * 14f, vanishY),
                end = Offset(vanishX + col * (w * 0.22f), h),
                strokeWidth = 1.3f
            )
        }

        // Volumetric spotlight cone
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accentColor.copy(alpha = 0.18f * flicker), Color.Transparent),
                center = Offset(vanishX, vanishY),
                radius = maxOf(w, h) * 0.55f
            ),
            radius = maxOf(w, h) * 0.55f,
            center = Offset(vanishX, vanishY)
        )

        // Floating dust motes
        for (d in 0 until 20) {
            val px = ((d * 193 + 47) % 1000) / 1000f * w + sin(drift + d) * 18f
            val py = ((d * 311 + 83) % 1000) / 1000f * h + cos(drift * 0.8f + d) * 14f
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = 1.5f + (d % 3),
                center = Offset(px, py)
            )
        }

        // Subtle CRT Scanlines
        var sy = 0f
        while (sy < h) {
            drawLine(
                color = Color.Black.copy(alpha = 0.16f),
                start = Offset(0f, sy),
                end = Offset(w, sy),
                strokeWidth = 1.5f
            )
            sy += 8f
        }
    }
}

/**
 * 3D Tumbling Chinelo Canvas for Menus & Jumpscares (replaces flat PNGs!).
 */
@Composable
fun Chinelo3DStage(
    size: Dp = 76.dp,
    spinSpeedMillis: Int = 2400,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "chinelo_3d_spin")
    val yaw by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(spinSpeedMillis, easing = LinearEasing)),
        label = "chinelo_yaw"
    )
    val tilt by inf.animateFloat(
        initialValue = -0.35f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(spinSpeedMillis / 2), RepeatMode.Reverse),
        label = "chinelo_tilt"
    )
    val shapePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }

    Box(modifier = modifier.size(size)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width * 0.5f
            val cy = this.size.height * 0.5f
            val rxScale = cos(yaw)
            val cw = (this.size.width * 0.28f * abs(rxScale).coerceAtLeast(0.24f))
            val ch = this.size.height * 0.41f
            val depthDx = sin(yaw) * (this.size.width * 0.11f)

            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                nc.save()
                nc.translate(cx, cy)
                nc.rotate(tilt * 35f)

                // Extruded 3D sole thickness
                shapePaint.color = Color(0xFF7F1D1D).toArgb()
                nc.drawRoundRect(-cw + depthDx, -ch + 4f, cw + depthDx, ch + 4f, cw * 0.7f, cw * 0.7f, shapePaint)

                // Main crimson sole
                shapePaint.color = Color(0xFFEF4444).toArgb()
                nc.drawRoundRect(-cw, -ch, cw, ch, cw * 0.7f, cw * 0.7f, shapePaint)

                // Gold Y-strap when facing front
                if (rxScale >= -0.15f) {
                    shapePaint.style = Paint.Style.STROKE
                    shapePaint.strokeWidth = (this.size.width * 0.08f).coerceAtLeast(2.5f)
                    shapePaint.color = Color(0xFFFACC15).toArgb()
                    nc.drawLine(0f, -ch * 0.42f, -cw * 0.75f, ch * 0.25f, shapePaint)
                    nc.drawLine(0f, -ch * 0.42f, cw * 0.75f, ch * 0.25f, shapePaint)
                    shapePaint.style = Paint.Style.FILL
                }
                nc.restore()
            }
        }
    }
}
