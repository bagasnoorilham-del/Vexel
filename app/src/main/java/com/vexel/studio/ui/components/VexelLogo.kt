package com.vexel.studio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vexel.studio.ui.theme.VexelColors

@Composable
fun VexelLogo(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = VexelColors.ElevatedSurface,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.24f, w * 0.24f)
        )
        drawRoundRect(
            color = VexelColors.Border,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
            style = Stroke(width = w * 0.03f)
        )

        val outerV = Path().apply {
            moveTo(w * 0.25f, h * 0.28f)
            lineTo(w * 0.50f, h * 0.74f)
            lineTo(w * 0.75f, h * 0.28f)
        }
        drawPath(
            path = outerV,
            color = VexelColors.PrimaryText,
            style = Stroke(
                width = w * 0.09f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        val innerV = Path().apply {
            moveTo(w * 0.37f, h * 0.28f)
            lineTo(w * 0.50f, h * 0.52f)
            lineTo(w * 0.63f, h * 0.28f)
        }
        drawPath(
            path = innerV,
            color = VexelColors.SecondaryText,
            style = Stroke(
                width = w * 0.045f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
