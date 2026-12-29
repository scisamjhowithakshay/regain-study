package com.regainstudy.focus.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.regainstudy.focus.theme.LocalReGainPalette

enum class MascotMood {
    STUDYING,
    CHEERING,
    SHIELD_BLOCK,
    RESTING
}

/**
 * Animated Focus Companion mascot ("Lumi") inspired by Regain's Rega buddy.
 * Drawn natively on Canvas so it scales crisply at any size and adapts to all 6 themes.
 */
@Composable
fun FocusMascot(
    mood: MascotMood,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val palette = LocalReGainPalette.current
    val transition = rememberInfiniteTransition(label = "mascot_float")
    val bobOffset by transition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bob"
    )
    val auraAlpha by transition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.34f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h * 0.56f + bobOffset * (h / 100f)
        val radius = w * 0.31f

        val primaryColor = if (mood == MascotMood.SHIELD_BLOCK) palette.danger else palette.mascotBody
        val accentColor = palette.mascotAccent

        // Soft glowing aura behind mascot
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryColor.copy(alpha = auraAlpha), Color.Transparent),
                center = Offset(cx, cy),
                radius = radius * 1.65f
            ),
            radius = radius * 1.65f,
            center = Offset(cx, cy)
        )

        // Sprout stem & leaves on top of head
        val stemBase = Offset(cx, cy - radius * 0.92f)
        drawLine(
            color = primaryColor,
            start = stemBase,
            end = Offset(cx, stemBase.y - h * 0.12f),
            strokeWidth = w * 0.045f,
            cap = StrokeCap.Round
        )
        val leafPathLeft = Path().apply {
            moveTo(cx, stemBase.y - h * 0.08f)
            cubicTo(
                cx - w * 0.14f, stemBase.y - h * 0.18f,
                cx - w * 0.18f, stemBase.y - h * 0.04f,
                cx, stemBase.y - h * 0.04f
            )
            close()
        }
        val leafPathRight = Path().apply {
            moveTo(cx, stemBase.y - h * 0.11f)
            cubicTo(
                cx + w * 0.15f, stemBase.y - h * 0.21f,
                cx + w * 0.19f, stemBase.y - h * 0.06f,
                cx, stemBase.y - h * 0.06f
            )
            close()
        }
        drawPath(leafPathLeft, color = palette.secondary)
        drawPath(leafPathRight, color = accentColor)

        // Cute rounded body
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(primaryColor, primaryColor.copy(alpha = 0.82f))
            ),
            topLeft = Offset(cx - radius, cy - radius * 0.95f),
            size = Size(radius * 2f, radius * 1.9f),
            cornerRadius = CornerRadius(radius * 0.9f, radius * 0.9f)
        )

        // Cozy belly highlight
        drawRoundRect(
            color = Color.White.copy(alpha = 0.22f),
            topLeft = Offset(cx - radius * 0.62f, cy + radius * 0.08f),
            size = Size(radius * 1.24f, radius * 0.72f),
            cornerRadius = CornerRadius(radius * 0.55f, radius * 0.55f)
        )

        // Eyes
        val eyeY = cy - radius * 0.16f
        val eyeDx = radius * 0.36f
        val eyeRadius = w * 0.048f

        when (mood) {
            MascotMood.RESTING -> {
                // Happy closed sleeping arcs
                drawArc(
                    color = Color(0xFF0A1411),
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(cx - eyeDx - eyeRadius, eyeY - eyeRadius * 0.4f),
                    size = Size(eyeRadius * 2f, eyeRadius * 1.3f),
                    style = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color(0xFF0A1411),
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(cx + eyeDx - eyeRadius, eyeY - eyeRadius * 0.4f),
                    size = Size(eyeRadius * 2f, eyeRadius * 1.3f),
                    style = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
                )
            }

            MascotMood.SHIELD_BLOCK -> {
                // Focused determined brows + eyes
                drawCircle(Color(0xFF0A1411), radius = eyeRadius, center = Offset(cx - eyeDx, eyeY))
                drawCircle(Color(0xFF0A1411), radius = eyeRadius, center = Offset(cx + eyeDx, eyeY))
                drawLine(
                    color = Color(0xFF0A1411),
                    start = Offset(cx - eyeDx - eyeRadius * 1.2f, eyeY - eyeRadius * 1.6f),
                    end = Offset(cx - eyeDx + eyeRadius, eyeY - eyeRadius * 0.9f),
                    strokeWidth = w * 0.032f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFF0A1411),
                    start = Offset(cx + eyeDx + eyeRadius * 1.2f, eyeY - eyeRadius * 1.6f),
                    end = Offset(cx + eyeDx - eyeRadius, eyeY - eyeRadius * 0.9f),
                    strokeWidth = w * 0.032f,
                    cap = StrokeCap.Round
                )
            }

            else -> {
                drawCircle(Color(0xFF0A1411), radius = eyeRadius, center = Offset(cx - eyeDx, eyeY))
                drawCircle(Color(0xFF0A1411), radius = eyeRadius, center = Offset(cx + eyeDx, eyeY))
                // Eye sparkles
                drawCircle(Color.White, radius = eyeRadius * 0.36f, center = Offset(cx - eyeDx - eyeRadius * 0.25f, eyeY - eyeRadius * 0.25f))
                drawCircle(Color.White, radius = eyeRadius * 0.36f, center = Offset(cx + eyeDx - eyeRadius * 0.25f, eyeY - eyeRadius * 0.25f))

                // Study glasses when STUDYING
                if (mood == MascotMood.STUDYING) {
                    val glassR = eyeRadius * 2.0f
                    drawCircle(
                        color = Color(0xFF0A1411),
                        radius = glassR,
                        center = Offset(cx - eyeDx, eyeY),
                        style = Stroke(width = w * 0.024f)
                    )
                    drawCircle(
                        color = Color(0xFF0A1411),
                        radius = glassR,
                        center = Offset(cx + eyeDx, eyeY),
                        style = Stroke(width = w * 0.024f)
                    )
                    drawLine(
                        color = Color(0xFF0A1411),
                        start = Offset(cx - eyeDx + glassR, eyeY),
                        end = Offset(cx + eyeDx - glassR, eyeY),
                        strokeWidth = w * 0.024f
                    )
                }
            }
        }

        // Warm cheeks
        drawCircle(
            color = accentColor.copy(alpha = 0.55f),
            radius = w * 0.045f,
            center = Offset(cx - eyeDx * 1.45f, eyeY + w * 0.075f)
        )
        drawCircle(
            color = accentColor.copy(alpha = 0.55f),
            radius = w * 0.045f,
            center = Offset(cx + eyeDx * 1.45f, eyeY + w * 0.075f)
        )

        // Smile or determined mouth
        if (mood == MascotMood.SHIELD_BLOCK) {
            drawLine(
                color = Color(0xFF0A1411),
                start = Offset(cx - w * 0.045f, eyeY + w * 0.1f),
                end = Offset(cx + w * 0.045f, eyeY + w * 0.1f),
                strokeWidth = w * 0.028f,
                cap = StrokeCap.Round
            )
        } else {
            drawArc(
                color = Color(0xFF0A1411),
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.055f, eyeY + w * 0.04f),
                size = Size(w * 0.11f, w * 0.07f),
                style = Stroke(width = w * 0.028f, cap = StrokeCap.Round)
            )
        }

        // Optional mini shield badge when blocking
        if (mood == MascotMood.SHIELD_BLOCK) {
            val shieldCx = cx + radius * 0.78f
            val shieldCy = cy + radius * 0.45f
            val sr = w * 0.13f
            val shieldPath = Path().apply {
                moveTo(shieldCx, shieldCy - sr)
                lineTo(shieldCx + sr * 0.85f, shieldCy - sr * 0.55f)
                lineTo(shieldCx + sr * 0.85f, shieldCy + sr * 0.15f)
                cubicTo(
                    shieldCx + sr * 0.7f, shieldCy + sr * 0.7f,
                    shieldCx, shieldCy + sr,
                    shieldCx, shieldCy + sr
                )
                cubicTo(
                    shieldCx, shieldCy + sr,
                    shieldCx - sr * 0.7f, shieldCy + sr * 0.7f,
                    shieldCx - sr * 0.85f, shieldCy + sr * 0.15f
                )
                lineTo(shieldCx - sr * 0.85f, shieldCy - sr * 0.55f)
                close()
            }
            drawPath(shieldPath, color = accentColor)
        }
    }
}
