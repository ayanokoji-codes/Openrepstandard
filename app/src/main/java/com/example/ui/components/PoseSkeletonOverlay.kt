package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SkeletonFrame
import com.example.engine.PoseEngine
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber500
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.Rose400
import com.example.ui.theme.Slate400
import kotlin.math.roundToInt

@Composable
fun PoseSkeletonOverlay(
    skeleton: SkeletonFrame,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Subtle framing crosshair corners for athletic HUD feel
        val cornerLen = 28.dp.toPx()
        val inset = 16.dp.toPx()
        val cornerColor = when {
            !skeleton.isBodyVisible -> Rose400.copy(alpha = 0.55f)
            !skeleton.isFormGood -> Amber400.copy(alpha = 0.7f)
            else -> Emerald400.copy(alpha = 0.65f)
        }
        val cs = 2.dp.toPx()
        // Top-left
        drawLine(cornerColor, Offset(inset, inset), Offset(inset + cornerLen, inset), cs, StrokeCap.Round)
        drawLine(cornerColor, Offset(inset, inset), Offset(inset, inset + cornerLen), cs, StrokeCap.Round)
        // Top-right
        drawLine(cornerColor, Offset(w - inset, inset), Offset(w - inset - cornerLen, inset), cs, StrokeCap.Round)
        drawLine(cornerColor, Offset(w - inset, inset), Offset(w - inset, inset + cornerLen), cs, StrokeCap.Round)
        // Bottom-left
        drawLine(cornerColor, Offset(inset, h - inset), Offset(inset + cornerLen, h - inset), cs, StrokeCap.Round)
        drawLine(cornerColor, Offset(inset, h - inset), Offset(inset, h - inset - cornerLen), cs, StrokeCap.Round)
        // Bottom-right
        drawLine(cornerColor, Offset(w - inset, h - inset), Offset(w - inset - cornerLen, h - inset), cs, StrokeCap.Round)
        drawLine(cornerColor, Offset(w - inset, h - inset), Offset(w - inset, h - inset - cornerLen), cs, StrokeCap.Round)

        val map = skeleton.landmarks
        if (map.isEmpty()) return@Canvas

        val activeSet = skeleton.activeBones.toSet()
        val activeBoneColor = if (skeleton.isFormGood) Emerald400 else Amber400
        val subtleBoneColor = Slate400.copy(alpha = 0.42f)

        // Draw base skeleton
        for ((a, b) in PoseEngine.FULL_BODY_BONES) {
            val pa = map[a] ?: continue
            val pb = map[b] ?: continue
            val isActive = (a to b) in activeSet || (b to a) in activeSet
            if (!isActive) {
                drawLine(
                    color = subtleBoneColor,
                    start = Offset(pa.x * w, pa.y * h),
                    end = Offset(pb.x * w, pb.y * h),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Draw active biomechanical bones with glow halo
        for ((a, b) in skeleton.activeBones) {
            val pa = map[a] ?: continue
            val pb = map[b] ?: continue
            val start = Offset(pa.x * w, pa.y * h)
            val end = Offset(pb.x * w, pb.y * h)
            drawLine(
                color = activeBoneColor.copy(alpha = 0.25f),
                start = start,
                end = end,
                strokeWidth = 10.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = activeBoneColor,
                start = start,
                end = end,
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Draw joints
        for ((lm, pt) in map) {
            val center = Offset(pt.x * w, pt.y * h)
            val isPivot = lm == skeleton.pivotLandmark
            val outerR = if (isPivot) 11.dp.toPx() else 5.dp.toPx()
            val innerR = if (isPivot) 5.dp.toPx() else 2.8.dp.toPx()
            val dotColor = if (skeleton.isFormGood) Emerald500 else Amber500

            if (isPivot) {
                drawCircle(
                    color = dotColor.copy(alpha = 0.30f),
                    radius = outerR * 1.45f,
                    center = center
                )
                drawCircle(
                    color = dotColor,
                    radius = outerR,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            drawCircle(
                color = Color.White,
                radius = innerR,
                center = center
            )
        }

        // Draw live joint angle badge beside pivot landmark
        val pivotLm = skeleton.pivotLandmark
        val pivotPt = pivotLm?.let { map[it] }
        val angleDeg = skeleton.primaryAngleDeg
        if (pivotPt != null && angleDeg != null) {
            val labelText = "${angleDeg.roundToInt()}°"
            val measured = textMeasurer.measure(
                text = labelText,
                style = TextStyle(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = if (skeleton.isFormGood) Emerald400 else Amber400
                )
            )
            val padH = 8.dp.toPx()
            val padV = 4.dp.toPx()
            val boxW = measured.size.width + padH * 2
            val boxH = measured.size.height + padV * 2
            val desiredX = pivotPt.x * w + 16.dp.toPx()
            val desiredY = pivotPt.y * h - boxH / 2f
            val clampedX = desiredX.coerceIn(8.dp.toPx(), (w - boxW - 8.dp.toPx()).coerceAtLeast(8.dp.toPx()))
            val clampedY = desiredY.coerceIn(8.dp.toPx(), (h - boxH - 8.dp.toPx()).coerceAtLeast(8.dp.toPx()))

            drawRoundRect(
                color = Color(0xD9020617),
                topLeft = Offset(clampedX, clampedY),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )
            drawRoundRect(
                color = if (skeleton.isFormGood) Emerald400 else Amber400,
                topLeft = Offset(clampedX, clampedY),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                style = Stroke(width = 1.2.dp.toPx())
            )
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(clampedX + padH, clampedY + padV)
            )
        }
    }
}
