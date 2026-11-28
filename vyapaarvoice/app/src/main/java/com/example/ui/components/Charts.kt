package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyChartPoint
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.NavyCardBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SalesTrendChartCard(
    points: List<DailyChartPoint>,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = BorderStroke(1.dp, NavyCardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "7-Day Sales Trend",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Calculated from saved transactions",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                val totalWeekSales = points.sumOf { it.sales }
                Text(
                    text = formatInr(totalWeekSales),
                    style = MaterialTheme.typography.titleMedium,
                    color = CyanGlow
                )
            }

            if (points.isEmpty() || points.all { it.sales == 0.0 }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No sales recorded in the past 7 days yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            } else {
                val maxVal = (points.maxOfOrNull { it.sales } ?: 1.0).coerceAtLeast(1.0)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val padH = 14.dp.toPx()
                    val padV = 12.dp.toPx()
                    val usableW = (w - padH * 2).coerceAtLeast(1f)
                    val usableH = (h - padV * 2).coerceAtLeast(1f)

                    // Subtle horizontal grid lines
                    for (i in 0..3) {
                        val y = padV + usableH * (i / 3f)
                        drawLine(
                            color = NavyCardBorder.copy(alpha = 0.5f),
                            start = Offset(padH, y),
                            end = Offset(w - padH, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val coords = points.mapIndexed { index, p ->
                        val x = if (points.size == 1) padH + usableW / 2f
                        else padH + (index.toFloat() / (points.size - 1)) * usableW
                        val ratio = (p.sales / maxVal).toFloat().coerceIn(0f, 1f)
                        val y = padV + usableH * (1f - ratio)
                        Offset(x, y)
                    }

                    val linePath = Path().apply {
                        coords.forEachIndexed { idx, pt ->
                            if (idx == 0) moveTo(pt.x, pt.y) else {
                                val prev = coords[idx - 1]
                                val cx = (prev.x + pt.x) / 2f
                                cubicTo(cx, prev.y, cx, pt.y, pt.x, pt.y)
                            }
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, padV + usableH)
                        lineTo(coords.first().x, padV + usableH)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                CyanGlow.copy(alpha = 0.35f),
                                DeepViolet.copy(alpha = 0.04f)
                            )
                        )
                    )

                    drawPath(
                        path = linePath,
                        brush = Brush.horizontalGradient(listOf(TealAccent, CyanGlow)),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    coords.forEach { pt ->
                        drawCircle(color = CyanGlow, radius = 4.5.dp.toPx(), center = pt)
                        drawCircle(color = NavySurface, radius = 2.dp.toPx(), center = pt)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    points.forEach { p ->
                        Text(
                            text = p.dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SalesVsExpensesChartCard(
    points: List<DailyChartPoint>,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = BorderStroke(1.dp, NavyCardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sales vs Expenses",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LegendDot(color = TealAccent, label = "Sales")
                    LegendDot(color = ExpenseCoral, label = "Expenses")
                }
            }

            if (points.isEmpty() || points.all { it.sales == 0.0 && it.expenses == 0.0 }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Add sales or expenses to compare daily cash flow.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            } else {
                val maxVal = points.maxOf { maxOf(it.sales, it.expenses) }.coerceAtLeast(1.0)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val padV = 10.dp.toPx()
                    val usableH = (h - padV * 2).coerceAtLeast(1f)
                    val groupWidth = w / points.size.coerceAtLeast(1)
                    val barWidth = (groupWidth * 0.28f).coerceIn(6.dp.toPx(), 18.dp.toPx())
                    val gap = 4.dp.toPx()

                    for (i in 0..3) {
                        val y = padV + usableH * (i / 3f)
                        drawLine(
                            color = NavyCardBorder.copy(alpha = 0.5f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    points.forEachIndexed { idx, p ->
                        val centerX = groupWidth * idx + groupWidth / 2f
                        val salesH = ((p.sales / maxVal).toFloat() * usableH).coerceAtLeast(if (p.sales > 0) 4.dp.toPx() else 0f)
                        val expH = ((p.expenses / maxVal).toFloat() * usableH).coerceAtLeast(if (p.expenses > 0) 4.dp.toPx() else 0f)

                        if (salesH > 0f) {
                            drawRoundRect(
                                color = TealAccent,
                                topLeft = Offset(centerX - barWidth - gap / 2f, padV + usableH - salesH),
                                size = Size(barWidth, salesH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }
                        if (expH > 0f) {
                            drawRoundRect(
                                color = ExpenseCoral,
                                topLeft = Offset(centerX + gap / 2f, padV + usableH - expH),
                                size = Size(barWidth, expH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    points.forEach { p ->
                        Text(
                            text = p.dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}
