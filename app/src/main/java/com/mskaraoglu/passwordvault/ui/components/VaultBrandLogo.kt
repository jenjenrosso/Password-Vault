package com.mskaraoglu.passwordvault.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * "Zaman Kalkanı (Chronos Vault)" marka logosu.
 * Kalkan (güvenlik) + dairesel geçmiş yayı (şifre geçmişi) + anahtar deliği (kasa).
 * Adaptive Launcher Icon ile birebir aynı görsel dilde çizilir.
 */
@Composable
fun VaultBrandLogo(
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    primaryColor: Color = Color(0xFF0EA5A4),
    secondaryColor: Color = Color(0xFF2563EB),
    accentColor: Color = Color(0xFFF59E0B),
    showBackground: Boolean = true
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f

        // 1. Koyu lacivert squircle zemin
        if (showBackground) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF132238), Color(0xFF0B1220)),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                ),
                cornerRadius = CornerRadius(w * 0.28f, h * 0.28f),
                size = Size(w, h)
            )
            // İnce parlak kenar çizgisi
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.5f),
                        secondaryColor.copy(alpha = 0.25f)
                    )
                ),
                cornerRadius = CornerRadius(w * 0.28f, h * 0.28f),
                size = Size(w, h),
                style = Stroke(width = w * 0.022f)
            )
        }

        // 2. Geometrik kalkan dış hat
        val shieldPath = Path().apply {
            moveTo(cx, h * 0.16f)
            lineTo(w * 0.78f, h * 0.26f)
            lineTo(w * 0.78f, h * 0.52f)
            cubicTo(
                w * 0.78f, h * 0.69f,
                w * 0.64f, h * 0.79f,
                cx, h * 0.85f
            )
            cubicTo(
                w * 0.36f, h * 0.79f,
                w * 0.22f, h * 0.69f,
                w * 0.22f, h * 0.52f
            )
            lineTo(w * 0.22f, h * 0.26f)
            close()
        }

        drawPath(
            path = shieldPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.22f),
                    secondaryColor.copy(alpha = 0.14f)
                ),
                start = Offset(w * 0.2f, h * 0.15f),
                end = Offset(w * 0.8f, h * 0.85f)
            )
        )
        drawPath(
            path = shieldPath,
            brush = Brush.linearGradient(
                colors = listOf(primaryColor, secondaryColor),
                start = Offset(w * 0.2f, h * 0.15f),
                end = Offset(w * 0.8f, h * 0.85f)
            ),
            style = Stroke(
                width = w * 0.048f,
                join = StrokeJoin.Round,
                cap = StrokeCap.Round
            )
        )

        // 3. Zaman / Şifre Geçmişi yayı (counter-clockwise arc)
        val arcRadius = w * 0.18f
        val arcCenterY = h * 0.50f
        drawArc(
            color = accentColor,
            startAngle = -60f,
            sweepAngle = 250f,
            useCenter = false,
            topLeft = Offset(cx - arcRadius, arcCenterY - arcRadius),
            size = Size(arcRadius * 2f, arcRadius * 2f),
            style = Stroke(width = w * 0.036f, cap = StrokeCap.Round)
        )

        // Geçmiş yayı ok ucu (saat yönünün tersi - geçmişi simgeler)
        val arrowTip = Offset(cx + arcRadius * 0.48f, arcCenterY - arcRadius * 0.88f)
        val arrowPath = Path().apply {
            moveTo(arrowTip.x - w * 0.055f, arrowTip.y - h * 0.015f)
            lineTo(arrowTip.x, arrowTip.y)
            lineTo(arrowTip.x - w * 0.01f, arrowTip.y + h * 0.058f)
        }
        drawPath(
            path = arrowPath,
            color = accentColor,
            style = Stroke(
                width = w * 0.032f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        // 4. Merkez anahtar deliği (kasa kilidi)
        drawCircle(
            color = Color.White,
            radius = w * 0.052f,
            center = Offset(cx, arcCenterY - h * 0.015f)
        )
        val keyholeStem = Path().apply {
            moveTo(cx - w * 0.025f, arcCenterY + h * 0.02f)
            lineTo(cx + w * 0.025f, arcCenterY + h * 0.02f)
            lineTo(cx + w * 0.038f, arcCenterY + h * 0.105f)
            lineTo(cx - w * 0.038f, arcCenterY + h * 0.105f)
            close()
        }
        drawPath(path = keyholeStem, color = Color.White)
    }
}
