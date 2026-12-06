package com.spendmate.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spendmate.app.domain.BudgetStatus
import com.spendmate.app.ui.theme.statusColor

/**
 * Circular daily-budget progress ring. Colour follows the status thresholds:
 * green <70%, orange 70–90%, red >90%, dark red when exceeded.
 */
@Composable
fun BudgetRing(
    usedPercent: Int,
    status: BudgetStatus,
    centerText: String,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp
) {
    val color = statusColor(status)
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = Stroke(width = 26f, cap = StrokeCap.Round)
            drawArc(
                color = Color.LightGray,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = (usedPercent.coerceIn(0, 100) / 100f) * 360f,
                useCenter = false,
                style = stroke
            )
        }
        Text(
            text = centerText,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
