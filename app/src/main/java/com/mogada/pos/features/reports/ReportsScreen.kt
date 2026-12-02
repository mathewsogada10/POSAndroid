package com.mogada.pos.features.reports

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mogada.pos.domain.model.money
import com.mogada.pos.ui.PosState
import com.mogada.pos.ui.PosViewModel
import com.mogada.pos.ui.components.*
import java.time.*

@Composable
fun ReportsScreen(state: PosState, model: PosViewModel) {
    val today = LocalDate.now(ZoneId.of(checkNotNull(state.store).timeZone))
    var from by remember { mutableStateOf(today) }
    var to by remember { mutableStateOf(today) }
    var interval by remember { mutableStateOf("WEEK") }
    val valid = !to.isBefore(from) && java.time.temporal.ChronoUnit.DAYS.between(from, to) <= 365
    LaunchedEffect(from, to, interval) { if (valid) model.loadReport(from, to, interval) }
    val currency = checkNotNull(state.store).currency
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            ScreenHeading(
                "Store performance",
                "Inclusive dates in ${state.store.timeZone}. Maximum 366 days.",
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (p in listOf("Today", "Week", "Month")) FilterChip(
                    to == today &&
                        from ==
                            when (p) {
                                "Week" -> today.with(DayOfWeek.MONDAY)
                                "Month" -> today.withDayOfMonth(1)
                                else -> today
                            },
                    {
                        to = today
                        from =
                            when (p) {
                                "Week" -> today.with(DayOfWeek.MONDAY)
                                "Month" -> today.withDayOfMonth(1)
                                else -> today
                            }
                    },
                    { Text(p) },
                    enabled = !state.busy,
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DateInput("From", from, !state.busy) { from = it }
                DateInput("To", to, !state.busy) { to = it }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((key, label) in
                        listOf("WEEK" to "Weekly", "MONTH" to "Monthly")) FilterChip(
                        interval == key,
                        { interval = key },
                        { Text(label) },
                        enabled = !state.busy,
                    )
                }
                if (!valid) MessageCard("Choose a start/end range of at most 366 days.", true)
                TextButton(
                    onClick = { model.loadReport(from, to, interval) },
                    enabled = valid && !state.busy,
                ) {
                    Text("Refresh report")
                }
            }
        }
        state.summary
            ?.takeIf { valid }
            ?.let { summary ->
                item { FinancialTrendChart(summary.trends, currency) }
                item {
                    PosCard {
                        ValueRow("Net sales", money(summary.net, currency), true)
                        ValueRow("Cost of goods sold", money(summary.cost, currency))
                        ValueRow("Gross profit", money(summary.profit, currency), true)
                        ValueRow("Tax", money(summary.tax, currency))
                        ValueRow("Sales completed", summary.sales.toString())
                    }
                }
                item {
                    PosCard {
                        ValueRow("Inventory valuation", money(summary.stockValue, currency))
                        ValueRow("Stock losses", money(summary.losses, currency))
                    }
                }
                item { Text("Profit by product", style = MaterialTheme.typography.titleLarge) }
                items(summary.products, key = { it.productId }) { product ->
                    PosCard {
                        Text(product.name, style = MaterialTheme.typography.titleMedium)
                        ValueRow("Net sales", money(product.net, currency))
                        ValueRow("Historical cost", money(product.cost, currency))
                        ValueRow("Gross profit", money(product.profit, currency), true)
                    }
                }
                item {
                    Text(
                        "Gross profit is not net business profit: rent, wages and operating expenses are not deducted. Historical sale costs are preserved when stock is restocked. Full-range reports and CSV exports are available on the web.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
    }
}
