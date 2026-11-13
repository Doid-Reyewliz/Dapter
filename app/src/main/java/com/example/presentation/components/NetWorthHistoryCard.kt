package com.example.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.analytics.NetWorthHistoryCalculator
import com.example.domain.model.Account
import com.example.domain.model.BalanceSnapshot
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.IncomeEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private enum class NetWorthRange(val label: String, val days: Int?) {
    D7("7D", 7),
    D30("30D", 30),
    D90("90D", 90),
    ALL("ALL", null)
}

@Composable
fun NetWorthHistoryCard(
    snapshots: List<BalanceSnapshot>,
    accounts: List<Account>,
    exchangeRates: Map<String, Double>,
    modifier: Modifier = Modifier
) {
    var selectedRange by remember { mutableStateOf(NetWorthRange.D30) }
    val tactile = rememberTactileFeedback()

    val series = remember(snapshots, accounts, selectedRange, exchangeRates) {
        NetWorthHistoryCalculator.computeSeries(
            snapshots = snapshots,
            accounts = accounts,
            rangeDays = selectedRange.days,
            exchangeRates = exchangeRates
        )
    }

    val isPositive = series.deltaAmount >= 0.0
    val accentColor = if (isPositive) IncomeEmerald else ExpenseRose
    val dateFormat = remember { SimpleDateFormat("dd MMM", Locale.getDefault()) }

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        cornerSize = 28.dp,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ShowChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "NET WORTH HISTORY",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    NetWorthRange.entries.forEach { range ->
                        val isSelected = range == selectedRange
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    tactile.onClick()
                                    selectedRange = range
                                }
                        ) {
                            Text(
                                text = range.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (series.points.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Нет снимков баланса. История появится после банковских уведомлений.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = formatKzt(series.latestBalance),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val accountCount = series.points.last().accountCount
                        Text(
                            text = "Счетов в расчёте: $accountCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accentColor.copy(alpha = 0.14f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = if (isPositive) {
                                    Icons.AutoMirrored.Filled.TrendingUp
                                } else {
                                    Icons.AutoMirrored.Filled.TrendingDown
                                },
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            val sign = if (series.deltaAmount >= 0) "+" else "-"
                            val pctStr = String.format(Locale.US, "%.1f", abs(series.deltaPercent))
                            Text(
                                text = "$sign${formatKzt(abs(series.deltaAmount))} ($sign$pctStr%)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accentColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                val lineColor = accentColor
                val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                val pts = series.points

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .drawWithCache {
                            val w = size.width
                            val h = size.height
                            val padTop = 10.dp.toPx()
                            val padBottom = 10.dp.toPx()
                            val chartH = (h - padTop - padBottom).coerceAtLeast(1f)
                            val gridStrokePx = 1.dp.toPx()
                            val lineStroke = Stroke(
                                width = 2.8.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                            val singleStrokeWidth = 2.5.dp.toPx()
                            val dotRadius = 4.5.dp.toPx()
                            val singleDotRadius = 5.dp.toPx()

                            val minVal = pts.minOf { it.totalBalance }
                            val maxVal = pts.maxOf { it.totalBalance }
                            val valueRange = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0

                            fun yFor(value: Double): Float {
                                return if (maxVal == minVal) {
                                    padTop + chartH / 2f
                                } else {
                                    val norm = ((value - minVal) / valueRange).toFloat()
                                    padTop + chartH * (1f - norm)
                                }
                            }

                            val minTs = pts.first().timestamp
                            val maxTs = pts.last().timestamp
                            val tsRange = (maxTs - minTs).takeIf { it > 0L }

                            val offsets = if (pts.size > 1) {
                                pts.mapIndexed { idx, pt ->
                                    val x = if (tsRange == null) {
                                        w * (idx.toFloat() / (pts.size - 1).coerceAtLeast(1))
                                    } else {
                                        w * ((pt.timestamp - minTs).toFloat() / tsRange.toFloat())
                                    }
                                    Offset(x, yFor(pt.totalBalance))
                                }
                            } else {
                                emptyList()
                            }

                            val linePath = Path().apply {
                                if (offsets.isNotEmpty()) {
                                    moveTo(offsets.first().x, offsets.first().y)
                                    for (i in 1 until offsets.size) {
                                        lineTo(offsets[i].x, offsets[i].y)
                                    }
                                }
                            }

                            val areaPath = Path().apply {
                                if (offsets.isNotEmpty()) {
                                    addPath(linePath)
                                    lineTo(offsets.last().x, h)
                                    lineTo(offsets.first().x, h)
                                    close()
                                }
                            }

                            val areaBrush = Brush.verticalGradient(
                                colors = listOf(
                                    lineColor.copy(alpha = 0.28f),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = h
                            )

                            val singleCy = if (pts.size == 1) yFor(pts.first().totalBalance) else 0f

                            onDrawBehind {
                                for (i in 0..2) {
                                    val gy = padTop + chartH * (i / 2f)
                                    drawLine(
                                        color = gridColor,
                                        start = Offset(0f, gy),
                                        end = Offset(w, gy),
                                        strokeWidth = gridStrokePx
                                    )
                                }

                                if (pts.size == 1) {
                                    drawLine(
                                        color = lineColor.copy(alpha = 0.5f),
                                        start = Offset(0f, singleCy),
                                        end = Offset(w, singleCy),
                                        strokeWidth = singleStrokeWidth,
                                        cap = StrokeCap.Round
                                    )
                                    drawCircle(
                                        color = lineColor,
                                        radius = singleDotRadius,
                                        center = Offset(w / 2f, singleCy)
                                    )
                                } else if (offsets.isNotEmpty()) {
                                    drawPath(path = areaPath, brush = areaBrush)
                                    drawPath(path = linePath, color = lineColor, style = lineStroke)
                                    drawCircle(
                                        color = lineColor,
                                        radius = dotRadius,
                                        center = offsets.last()
                                    )
                                }
                            }
                        }
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = dateFormat.format(Date(series.points.first().timestamp)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = dateFormat.format(Date(series.points.last().timestamp)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
