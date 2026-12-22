package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AvatarAppearance
import com.example.data.EmoteType
import com.example.data.WardrobeCatalog
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AvatarFigure(
    appearance: AvatarAppearance,
    modifier: Modifier = Modifier,
    size: Dp = 140.dp,
    yawDegrees: Float = 0f,
    emote: EmoteType = EmoteType.NONE,
    showPedestal: Boolean = true
) {
    val infiniteTransition = rememberInfiniteTransition(label = "avatar_anim")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "avatar_phase"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_pulse"
    )

    val skin = WardrobeCatalog.parseColor(appearance.skinTone, Color(0xFFF1C27D))
    val hair = WardrobeCatalog.parseColor(appearance.hairColor, Color(0xFF22E4D6))
    val eyeColor = WardrobeCatalog.parseColor(appearance.eyeColor, Color(0xFF1D2448))
    val outfitItem = WardrobeCatalog.findItem(appearance.outfitId)
    val outfitPrimary = WardrobeCatalog.parseColor(outfitItem?.primaryHex ?: "#1A8C91")
    val outfitAccent = WardrobeCatalog.parseColor(outfitItem?.accentHex ?: "#22E4D6")
    val accItem = WardrobeCatalog.findItem(appearance.accessoryId)
    val accPrimary = WardrobeCatalog.parseColor(accItem?.primaryHex ?: "#FF5C8A")
    val accAccent = WardrobeCatalog.parseColor(accItem?.accentHex ?: "#FFC857")

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f

        val spinYaw = if (emote == EmoteType.SPIN) (sin(phase * 2f) * 38f) else 0f
        val effectiveYaw = (yawDegrees + spinYaw).coerceIn(-55f, 55f)
        val yawNorm = effectiveYaw / 55f // -1..1
        val parallax = yawNorm * w * 0.065f

        val breathe = sin(phase) * h * 0.012f
        val danceBounce = if (emote == EmoteType.DANCE) -kotlin.math.abs(sin(phase * 3f)) * h * 0.045f else 0f
        val danceTilt = if (emote == EmoteType.DANCE) sin(phase * 3f) * 7f else 0f
        val laughShake = if (emote == EmoteType.LAUGH) sin(phase * 9f) * h * 0.008f else 0f
        val bodyOffsetY = breathe + danceBounce + laughShake

        // Floor shadow & aura ring
        val footY = h * 0.90f
        if (showPedestal) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x80040612), Color.Transparent),
                    center = Offset(cx, footY),
                    radius = w * 0.34f
                ),
                topLeft = Offset(cx - w * 0.28f, footY - h * 0.045f),
                size = Size(w * 0.56f, h * 0.09f)
            )
            when (appearance.auraId) {
                "aura_pulse" -> {
                    val rw = w * 0.30f * pulse
                    drawOval(
                        color = Color(0xFF22E4D6).copy(alpha = (1.25f - pulse).coerceIn(0.25f, 0.75f)),
                        topLeft = Offset(cx - rw, footY - h * 0.048f),
                        size = Size(rw * 2f, h * 0.096f),
                        style = Stroke(width = w * 0.018f)
                    )
                }
                "aura_hearts" -> {
                    drawOval(
                        color = Color(0xFFFF5C8A).copy(alpha = 0.55f),
                        topLeft = Offset(cx - w * 0.32f, footY - h * 0.052f),
                        size = Size(w * 0.64f, h * 0.104f),
                        style = Stroke(width = w * 0.020f)
                    )
                    drawFloatingHeart(cx - w * 0.28f, h * 0.52f + sin(phase * 2f) * h * 0.03f, w * 0.055f, Color(0xFFFF5C8A))
                    drawFloatingHeart(cx + w * 0.26f, h * 0.38f + cos(phase * 2f) * h * 0.03f, w * 0.045f, Color(0xFFFF8FAB))
                }
                "aura_stars" -> {
                    drawOval(
                        brush = Brush.sweepGradient(
                            colors = listOf(Color(0xFFFFC857), Color(0xFF22E4D6), Color(0xFFFF5C8A), Color(0xFFFFC857)),
                            center = Offset(cx, footY)
                        ),
                        topLeft = Offset(cx - w * 0.33f, footY - h * 0.055f),
                        size = Size(w * 0.66f, h * 0.11f),
                        style = Stroke(width = w * 0.022f)
                    )
                    for (i in 0..2) {
                        val a = phase + i * (2f * PI.toFloat() / 3f)
                        val ox = cx + cos(a) * w * 0.34f
                        val oy = h * 0.55f + sin(a) * h * 0.08f
                        drawSparkle(ox, oy, w * 0.045f, if (i % 2 == 0) Color(0xFFFFC857) else Color(0xFF22E4D6))
                    }
                }
            }
        }

        rotate(degrees = danceTilt, pivot = Offset(cx, footY)) {
            // Back hair layer
            drawBackHair(appearance.hairStyle, cx - parallax * 0.35f, h * 0.30f + bodyOffsetY, w, h, hair)

            // Legs & shoes (3D shaded)
            val legW = w * 0.105f
            val legTop = h * 0.65f + bodyOffsetY
            val legH = h * 0.20f
            val legShade = Color(0xFF202642)
            val shoeColor = Color(0xFF14182D)
            // Left leg
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(legShade, Color(0xFF333D66)),
                    startX = cx - w * 0.14f,
                    endX = cx - w * 0.02f
                ),
                topLeft = Offset(cx - w * 0.125f - parallax * 0.2f, legTop),
                size = Size(legW, legH),
                cornerRadius = CornerRadius(w * 0.04f)
            )
            // Right leg
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFF333D66), legShade),
                    startX = cx + w * 0.02f,
                    endX = cx + w * 0.14f
                ),
                topLeft = Offset(cx + w * 0.02f - parallax * 0.2f, legTop),
                size = Size(legW, legH),
                cornerRadius = CornerRadius(w * 0.04f)
            )
            // Sneakers with neon sole trim
            for (side in listOf(-1f, 1f)) {
                val sx = cx + side * w * 0.075f - parallax * 0.2f - w * 0.06f
                drawRoundRect(
                    color = shoeColor,
                    topLeft = Offset(sx, h * 0.83f + bodyOffsetY),
                    size = Size(w * 0.125f, h * 0.062f),
                    cornerRadius = CornerRadius(w * 0.03f)
                )
                drawRoundRect(
                    color = outfitAccent,
                    topLeft = Offset(sx + w * 0.008f, h * 0.875f + bodyOffsetY),
                    size = Size(w * 0.11f, h * 0.015f),
                    cornerRadius = CornerRadius(w * 0.01f)
                )
            }

            // Arms
            val waveAngle = if (emote == EmoteType.WAVE) -48f + sin(phase * 6f) * 20f else 12f
            // Left arm
            rotate(degrees = if (emote == EmoteType.DANCE) -22f else -10f, pivot = Offset(cx - w * 0.17f, h * 0.47f + bodyOffsetY)) {
                drawRoundRect(
                    color = outfitPrimary,
                    topLeft = Offset(cx - w * 0.24f - parallax * 0.15f, h * 0.46f + bodyOffsetY),
                    size = Size(w * 0.088f, h * 0.21f),
                    cornerRadius = CornerRadius(w * 0.044f)
                )
                drawCircle(
                    color = skin,
                    radius = w * 0.04f,
                    center = Offset(cx - w * 0.196f - parallax * 0.15f, h * 0.675f + bodyOffsetY)
                )
            }
            // Right arm (waves!)
            rotate(degrees = waveAngle, pivot = Offset(cx + w * 0.17f, h * 0.47f + bodyOffsetY)) {
                drawRoundRect(
                    color = outfitPrimary,
                    topLeft = Offset(cx + w * 0.152f - parallax * 0.15f, h * 0.46f + bodyOffsetY),
                    size = Size(w * 0.088f, h * 0.21f),
                    cornerRadius = CornerRadius(w * 0.044f)
                )
                drawCircle(
                    color = skin,
                    radius = w * 0.04f,
                    center = Offset(cx + w * 0.196f - parallax * 0.15f, h * 0.675f + bodyOffsetY)
                )
            }

            // Torso / Outfit with 3D spherical lighting gradient
            val torsoTop = h * 0.44f + bodyOffsetY
            val torsoW = w * 0.34f
            val torsoH = h * 0.26f
            val torsoLeft = cx - torsoW / 2f
            val darkerPrimary = Color(
                red = (outfitPrimary.red * 0.68f).coerceIn(0f, 1f),
                green = (outfitPrimary.green * 0.68f).coerceIn(0f, 1f),
                blue = (outfitPrimary.blue * 0.72f).coerceIn(0f, 1f),
                alpha = 1f
            )
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(darkerPrimary, outfitPrimary, outfitPrimary, darkerPrimary),
                    startX = torsoLeft,
                    endX = torsoLeft + torsoW
                ),
                topLeft = Offset(torsoLeft, torsoTop),
                size = Size(torsoW, torsoH),
                cornerRadius = CornerRadius(w * 0.08f)
            )
            // Outfit accent details
            when (appearance.outfitId) {
                "outfit_cyber_vest" -> {
                    drawLine(
                        color = outfitAccent,
                        start = Offset(cx + parallax * 0.35f, torsoTop + h * 0.02f),
                        end = Offset(cx + parallax * 0.35f, torsoTop + torsoH - h * 0.02f),
                        strokeWidth = w * 0.02f,
                        cap = StrokeCap.Round
                    )
                    drawRoundRect(
                        color = outfitAccent.copy(alpha = 0.85f),
                        topLeft = Offset(cx - w * 0.12f + parallax * 0.25f, torsoTop + h * 0.07f),
                        size = Size(w * 0.24f, h * 0.022f),
                        cornerRadius = CornerRadius(w * 0.01f)
                    )
                }
                "outfit_gold_blazer", "outfit_sakura_coat" -> {
                    val lapel = Path().apply {
                        moveTo(cx - w * 0.09f + parallax * 0.3f, torsoTop)
                        lineTo(cx + parallax * 0.35f, torsoTop + h * 0.11f)
                        lineTo(cx + w * 0.09f + parallax * 0.3f, torsoTop)
                        close()
                    }
                    drawPath(lapel, color = outfitAccent.copy(alpha = 0.9f))
                    drawCircle(
                        color = outfitAccent,
                        radius = w * 0.018f,
                        center = Offset(cx + parallax * 0.35f, torsoTop + h * 0.16f)
                    )
                }
                else -> {
                    // Hoodie stripe / varsity chest band
                    drawRoundRect(
                        color = outfitAccent,
                        topLeft = Offset(cx - w * 0.09f + parallax * 0.3f, torsoTop + h * 0.065f),
                        size = Size(w * 0.18f, h * 0.028f),
                        cornerRadius = CornerRadius(w * 0.02f)
                    )
                    drawCircle(
                        color = outfitAccent.copy(alpha = 0.8f),
                        radius = w * 0.014f,
                        center = Offset(cx - w * 0.045f + parallax * 0.3f, torsoTop + h * 0.125f)
                    )
                    drawCircle(
                        color = outfitAccent.copy(alpha = 0.8f),
                        radius = w * 0.014f,
                        center = Offset(cx + w * 0.045f + parallax * 0.3f, torsoTop + h * 0.125f)
                    )
                }
            }

            // Neck
            drawRoundRect(
                color = Color(
                    red = (skin.red * 0.88f).coerceIn(0f, 1f),
                    green = (skin.green * 0.84f).coerceIn(0f, 1f),
                    blue = (skin.blue * 0.84f).coerceIn(0f, 1f)
                ),
                topLeft = Offset(cx - w * 0.05f, h * 0.39f + bodyOffsetY),
                size = Size(w * 0.10f, h * 0.07f),
                cornerRadius = CornerRadius(w * 0.03f)
            )

            // Head (stylized 3D shaded sphere)
            val headCy = h * 0.27f + bodyOffsetY
            val headR = w * 0.205f
            val skinHighlight = Color(
                red = (skin.red * 1.08f).coerceIn(0f, 1f),
                green = (skin.green * 1.06f).coerceIn(0f, 1f),
                blue = (skin.blue * 1.04f).coerceIn(0f, 1f)
            )
            val skinShadow = Color(
                red = (skin.red * 0.80f).coerceIn(0f, 1f),
                green = (skin.green * 0.76f).coerceIn(0f, 1f),
                blue = (skin.blue * 0.78f).coerceIn(0f, 1f)
            )
            // Ears
            drawCircle(color = skinShadow, radius = headR * 0.22f, center = Offset(cx - headR * 0.96f - parallax * 0.3f, headCy + headR * 0.06f))
            drawCircle(color = skinShadow, radius = headR * 0.22f, center = Offset(cx + headR * 0.96f - parallax * 0.3f, headCy + headR * 0.06f))
            // Main head shape
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(skinHighlight, skin, skinShadow),
                    center = Offset(cx - headR * 0.28f + parallax * 0.4f, headCy - headR * 0.28f),
                    radius = headR * 1.45f
                ),
                radius = headR,
                center = Offset(cx, headCy)
            )

            // Soft blush cheeks
            val faceX = cx + parallax
            drawOval(
                color = Color(0xFFFF6B8E).copy(alpha = 0.28f),
                topLeft = Offset(faceX - headR * 0.62f, headCy + headR * 0.14f),
                size = Size(headR * 0.30f, headR * 0.16f)
            )
            drawOval(
                color = Color(0xFFFF6B8E).copy(alpha = 0.28f),
                topLeft = Offset(faceX + headR * 0.32f, headCy + headR * 0.14f),
                size = Size(headR * 0.30f, headR * 0.16f)
            )

            // Eyes with natural blinking or laughing squint
            val blinkCycle = (phase / (2 * PI.toFloat()))
            val isBlinking = blinkCycle in 0.92f..0.96f
            val eyeY = headCy + headR * 0.02f
            val eyeSpread = headR * 0.38f
            if (isBlinking || emote == EmoteType.LAUGH) {
                for (side in listOf(-1f, 1f)) {
                    val ex = faceX + side * eyeSpread
                    drawArc(
                        color = eyeColor,
                        startAngle = 195f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset(ex - headR * 0.14f, eyeY - headR * 0.08f),
                        size = Size(headR * 0.28f, headR * 0.18f),
                        style = Stroke(width = w * 0.022f, cap = StrokeCap.Round)
                    )
                }
            } else {
                for (side in listOf(-1f, 1f)) {
                    val ex = faceX + side * eyeSpread
                    drawOval(
                        color = Color.White,
                        topLeft = Offset(ex - headR * 0.15f, eyeY - headR * 0.17f),
                        size = Size(headR * 0.30f, headR * 0.33f)
                    )
                    drawCircle(
                        color = eyeColor,
                        radius = headR * 0.12f,
                        center = Offset(ex + yawNorm * headR * 0.03f, eyeY + headR * 0.01f)
                    )
                    drawCircle(
                        color = Color(0xFF0A0D1C),
                        radius = headR * 0.065f,
                        center = Offset(ex + yawNorm * headR * 0.03f, eyeY + headR * 0.01f)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = headR * 0.042f,
                        center = Offset(ex - headR * 0.045f, eyeY - headR * 0.055f)
                    )
                }
            }

            // Friendly mouth
            val smilePath = Path().apply {
                val mw = if (emote == EmoteType.LAUGH) headR * 0.34f else headR * 0.24f
                moveTo(faceX - mw, headCy + headR * 0.42f)
                quadraticTo(
                    faceX,
                    headCy + headR * (if (emote == EmoteType.LAUGH) 0.70f else 0.58f),
                    faceX + mw,
                    headCy + headR * 0.42f
                )
            }
            drawPath(
                path = smilePath,
                color = Color(0xFF7B3344),
                style = Stroke(width = w * 0.022f, cap = StrokeCap.Round)
            )

            // Front Hair
            drawFrontHair(appearance.hairStyle, cx + parallax * 0.55f, headCy, headR, hair)

            // Accessories
            drawAccessory(appearance.accessoryId, cx + parallax * 0.75f, headCy, headR, accPrimary, accAccent)

            // Emote floating effects
            if (emote == EmoteType.HEART) {
                val rise = ((phase / (2 * PI.toFloat())) * h * 0.22f)
                drawFloatingHeart(cx + w * 0.28f, h * 0.28f - rise, w * 0.075f, Color(0xFFFF5C8A))
                drawFloatingHeart(cx - w * 0.26f, h * 0.22f - rise * 0.7f, w * 0.055f, Color(0xFFFF8FAB))
            } else if (emote == EmoteType.SPARKLE) {
                drawSparkle(cx - w * 0.32f, h * 0.24f + sin(phase * 3f) * h * 0.02f, w * 0.065f, Color(0xFFFFC857))
                drawSparkle(cx + w * 0.32f, h * 0.18f + cos(phase * 3f) * h * 0.02f, w * 0.055f, Color(0xFF22E4D6))
            }
        }
    }
}

private fun DrawScope.drawBackHair(
    style: String,
    cx: Float,
    headCy: Float,
    w: Float,
    h: Float,
    color: Color
) {
    val darker = Color(
        red = (color.red * 0.72f).coerceIn(0f, 1f),
        green = (color.green * 0.72f).coerceIn(0f, 1f),
        blue = (color.blue * 0.76f).coerceIn(0f, 1f)
    )
    val headR = w * 0.205f
    when (style) {
        "waves" -> {
            drawOval(
                color = darker,
                topLeft = Offset(cx - headR * 1.25f, headCy - headR * 0.85f),
                size = Size(headR * 2.5f, headR * 2.45f)
            )
        }
        "bob" -> {
            drawRoundRect(
                color = darker,
                topLeft = Offset(cx - headR * 1.18f, headCy - headR * 0.75f),
                size = Size(headR * 2.36f, headR * 1.85f),
                cornerRadius = CornerRadius(headR * 0.65f)
            )
        }
        "twintails" -> {
            drawOval(
                color = darker,
                topLeft = Offset(cx - headR * 1.58f, headCy - headR * 0.2f),
                size = Size(headR * 0.72f, headR * 1.75f)
            )
            drawOval(
                color = darker,
                topLeft = Offset(cx + headR * 0.86f, headCy - headR * 0.2f),
                size = Size(headR * 0.72f, headR * 1.75f)
            )
        }
        "bun" -> {
            drawCircle(
                color = darker,
                radius = headR * 0.48f,
                center = Offset(cx, headCy - headR * 1.18f)
            )
        }
    }
}

private fun DrawScope.drawFrontHair(
    style: String,
    cx: Float,
    headCy: Float,
    headR: Float,
    color: Color
) {
    val highlight = Color(
        red = (color.red * 1.25f).coerceIn(0f, 1f),
        green = (color.green * 1.22f).coerceIn(0f, 1f),
        blue = (color.blue * 1.20f).coerceIn(0f, 1f)
    )
    val brush = Brush.verticalGradient(
        colors = listOf(highlight, color),
        startY = headCy - headR * 1.2f,
        endY = headCy + headR * 0.1f
    )
    when (style) {
        "spiky" -> {
            val path = Path().apply {
                moveTo(cx - headR * 1.05f, headCy - headR * 0.15f)
                lineTo(cx - headR * 0.92f, headCy - headR * 0.95f)
                lineTo(cx - headR * 0.48f, headCy - headR * 0.75f)
                lineTo(cx - headR * 0.18f, headCy - headR * 1.32f)
                lineTo(cx + headR * 0.18f, headCy - headR * 0.85f)
                lineTo(cx + headR * 0.56f, headCy - headR * 1.25f)
                lineTo(cx + headR * 0.92f, headCy - headR * 0.72f)
                lineTo(cx + headR * 1.06f, headCy - headR * 0.15f)
                quadraticTo(cx, headCy - headR * 0.62f, cx - headR * 1.05f, headCy - headR * 0.15f)
                close()
            }
            drawPath(path, brush = brush)
        }
        "fade" -> {
            drawArc(
                brush = brush,
                startAngle = 190f,
                sweepAngle = 160f,
                useCenter = true,
                topLeft = Offset(cx - headR * 1.0f, headCy - headR * 1.10f),
                size = Size(headR * 2.0f, headR * 1.35f)
            )
        }
        else -> {
            // Swept bangs
            val path = Path().apply {
                moveTo(cx - headR * 1.06f, headCy - headR * 0.05f)
                cubicTo(
                    cx - headR * 1.08f, headCy - headR * 1.28f,
                    cx + headR * 1.08f, headCy - headR * 1.28f,
                    cx + headR * 1.06f, headCy - headR * 0.05f
                )
                quadraticTo(cx + headR * 0.4f, headCy - headR * 0.52f, cx + headR * 0.05f, headCy - headR * 0.25f)
                quadraticTo(cx - headR * 0.45f, headCy - headR * 0.60f, cx - headR * 1.06f, headCy - headR * 0.05f)
                close()
            }
            drawPath(path, brush = brush)
        }
    }
}

private fun DrawScope.drawAccessory(
    accessoryId: String,
    cx: Float,
    headCy: Float,
    headR: Float,
    primary: Color,
    accent: Color
) {
    when (accessoryId) {
        "acc_beanie" -> {
            drawArc(
                color = primary,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - headR * 1.08f, headCy - headR * 1.38f),
                size = Size(headR * 2.16f, headR * 1.48f)
            )
            drawRoundRect(
                color = accent,
                topLeft = Offset(cx - headR * 1.1f, headCy - headR * 0.72f),
                size = Size(headR * 2.2f, headR * 0.26f),
                cornerRadius = CornerRadius(headR * 0.12f)
            )
        }
        "acc_shades" -> {
            drawRoundRect(
                color = primary,
                topLeft = Offset(cx - headR * 0.80f, headCy - headR * 0.14f),
                size = Size(headR * 0.68f, headR * 0.34f),
                cornerRadius = CornerRadius(headR * 0.12f)
            )
            drawRoundRect(
                color = primary,
                topLeft = Offset(cx + headR * 0.12f, headCy - headR * 0.14f),
                size = Size(headR * 0.68f, headR * 0.34f),
                cornerRadius = CornerRadius(headR * 0.12f)
            )
            drawRoundRect(
                color = accent,
                topLeft = Offset(cx - headR * 0.80f, headCy - headR * 0.14f),
                size = Size(headR * 0.68f, headR * 0.34f),
                cornerRadius = CornerRadius(headR * 0.12f),
                style = Stroke(width = headR * 0.06f)
            )
            drawRoundRect(
                color = accent,
                topLeft = Offset(cx + headR * 0.12f, headCy - headR * 0.14f),
                size = Size(headR * 0.68f, headR * 0.34f),
                cornerRadius = CornerRadius(headR * 0.12f),
                style = Stroke(width = headR * 0.06f)
            )
            drawLine(
                color = accent,
                start = Offset(cx - headR * 0.12f, headCy),
                end = Offset(cx + headR * 0.12f, headCy),
                strokeWidth = headR * 0.07f
            )
        }
        "acc_headphones" -> {
            drawArc(
                color = primary,
                startAngle = 185f,
                sweepAngle = 170f,
                useCenter = false,
                topLeft = Offset(cx - headR * 1.16f, headCy - headR * 1.18f),
                size = Size(headR * 2.32f, headR * 2.1f),
                style = Stroke(width = headR * 0.18f, cap = StrokeCap.Round)
            )
            for (side in listOf(-1f, 1f)) {
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(cx + side * headR * 1.06f - headR * 0.18f, headCy - headR * 0.25f),
                    size = Size(headR * 0.36f, headR * 0.62f),
                    cornerRadius = CornerRadius(headR * 0.14f)
                )
            }
        }
        "acc_catears" -> {
            for (side in listOf(-1f, 1f)) {
                val ear = Path().apply {
                    moveTo(cx + side * headR * 0.25f, headCy - headR * 0.85f)
                    lineTo(cx + side * headR * 0.68f, headCy - headR * 1.48f)
                    lineTo(cx + side * headR * 0.88f, headCy - headR * 0.72f)
                    close()
                }
                drawPath(ear, color = primary)
                val inner = Path().apply {
                    moveTo(cx + side * headR * 0.39f, headCy - headR * 0.88f)
                    lineTo(cx + side * headR * 0.65f, headCy - headR * 1.28f)
                    lineTo(cx + side * headR * 0.76f, headCy - headR * 0.80f)
                    close()
                }
                drawPath(inner, color = accent)
            }
        }
        "acc_crown" -> {
            val crown = Path().apply {
                moveTo(cx - headR * 0.62f, headCy - headR * 0.90f)
                lineTo(cx - headR * 0.72f, headCy - headR * 1.48f)
                lineTo(cx - headR * 0.26f, headCy - headR * 1.18f)
                lineTo(cx, headCy - headR * 1.62f)
                lineTo(cx + headR * 0.26f, headCy - headR * 1.18f)
                lineTo(cx + headR * 0.72f, headCy - headR * 1.48f)
                lineTo(cx + headR * 0.62f, headCy - headR * 0.90f)
                close()
            }
            drawPath(crown, color = primary)
            drawCircle(color = accent, radius = headR * 0.085f, center = Offset(cx, headCy - headR * 1.62f))
        }
    }
}

private fun DrawScope.drawFloatingHeart(x: Float, y: Float, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(x, y + r * 0.75f)
        cubicTo(x - r * 1.3f, y - r * 0.1f, x - r * 0.7f, y - r * 1.1f, x, y - r * 0.25f)
        cubicTo(x + r * 0.7f, y - r * 1.1f, x + r * 1.3f, y - r * 0.1f, x, y + r * 0.75f)
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawSparkle(x: Float, y: Float, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(x, y - r)
        quadraticTo(x + r * 0.18f, y - r * 0.18f, x + r, y)
        quadraticTo(x + r * 0.18f, y + r * 0.18f, x, y + r)
        quadraticTo(x - r * 0.18f, y + r * 0.18f, x - r, y)
        quadraticTo(x - r * 0.18f, y - r * 0.18f, x, y - r)
        close()
    }
    drawPath(path, color = color)
}
