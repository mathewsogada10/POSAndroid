package com.mogada.pos.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mogada.pos.domain.model.TrendBucket
import com.mogada.pos.domain.model.money
import java.math.BigDecimal

@Composable
fun FinancialTrendChart(data: List<TrendBucket>, currency: String) {
    var expanded by remember { mutableStateOf(false) }
    val colors =
        listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.error,
        )
    val labels = listOf("Net sales", "Cost of goods sold", "Gross profit", "Net tax collected")
    val values = data.map { listOf(it.net, it.cost, it.profit, it.tax) }
    val minimum = (values.flatten() + BigDecimal.ZERO).min()
    val maximum = (values.flatten() + BigDecimal.ZERO).max()
    val span = (maximum - minimum).takeIf { it.signum() != 0 } ?: BigDecimal.ONE
    val grid = MaterialTheme.colorScheme.outlineVariant
    PosCard {
        Text("Financial trends", style = MaterialTheme.typography.titleLarge)
        Text(
            "Calendar weeks start Monday. Boundary periods contain only selected dates.",
            style = MaterialTheme.typography.bodySmall,
        )
        for (index in labels.indices) Text(
            labels[index],
            color = colors[index],
            style = MaterialTheme.typography.labelMedium,
        )
        Text(money(maximum, currency), style = MaterialTheme.typography.labelSmall)
        Canvas(
            Modifier.fillMaxWidth().height(200.dp).semantics {
                contentDescription =
                    "Financial trends in $currency. Range $minimum to $maximum. Expand trend data for all dates and amounts."
            }
        ) {
            fun x(index: Int) =
                if (data.size <= 1) size.width / 2
                else 4.dp.toPx() + index * (size.width - 8.dp.toPx()) / (data.size - 1)
            fun y(value: BigDecimal) =
                size.height -
                    4.dp.toPx() -
                    ((value - minimum).divide(span, java.math.MathContext.DECIMAL64).toFloat()) *
                        (size.height - 8.dp.toPx())
            for (step in 0..4) {
                val height = step * size.height / 4
                drawLine(grid, Offset(0f, height), Offset(size.width, height))
            }
            drawLine(
                grid,
                Offset(0f, y(BigDecimal.ZERO)),
                Offset(size.width, y(BigDecimal.ZERO)),
                strokeWidth = 2.dp.toPx(),
            )
            for (series in 0..3) {
                val dash =
                    if (series == 0) null
                    else
                        PathEffect.dashPathEffect(
                            floatArrayOf((series + 1) * 3.dp.toPx(), 3.dp.toPx())
                        )
                for (index in data.indices) {
                    val point = Offset(x(index), y(values[index][series]))
                    if (index > 0)
                        drawLine(
                            colors[series],
                            Offset(x(index - 1), y(values[index - 1][series])),
                            point,
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = dash,
                        )
                    drawCircle(colors[series], 3.dp.toPx(), point)
                }
            }
        }
        Text(money(minimum, currency), style = MaterialTheme.typography.labelSmall)
        if (data.isNotEmpty()) ValueRow(data.first().from, data.last().to)
        Text(
            "Sales exclude tax. Returns subtract original amounts on the return date; gross profit excludes operating expenses.",
            style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "Hide trend data" else "View trend data")
        }
        if (expanded)
            for (index in data.indices) {
                HorizontalDivider()
                Text(
                    "${data[index].from} - ${data[index].to}",
                    style = MaterialTheme.typography.labelLarge,
                )
                for (series in labels.indices) ValueRow(
                    labels[series],
                    money(values[index][series], currency),
                )
            }
    }
}
