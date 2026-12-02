package com.mogada.pos.features.sales

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mogada.pos.domain.model.*
import com.mogada.pos.ui.PosState
import com.mogada.pos.ui.PosViewModel
import com.mogada.pos.ui.components.*

@Composable
fun ReceiptsScreen(state: PosState, model: PosViewModel) {
    LaunchedEffect(Unit) { model.loadSales() }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeading(
                "Recent receipts",
                "Latest 25 sales available to your role. Full history and returns are on the web.",
            )
        }
        item {
            OutlinedButton(onClick = model::loadSales, enabled = !state.busy) {
                Text("Refresh receipts")
            }
        }
        if (state.sales.isEmpty())
            item {
                MessageCard("No sales to show. Complete a checkout to create an immutable receipt.")
            }
        items(state.sales, key = { it.id }) { receipt ->
            PosCard {
                ValueRow(receipt.reference, money(receipt.total, receipt.currency), true)
                Text(
                    "${receipt.cashier} | ${receipt.date}",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(onClick = { model.showReceipt(receipt) }) { Text("View receipt") }
            }
        }
    }
}

@Composable
fun ReceiptDialog(receipt: Receipt, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(receipt.store)
                Text(receipt.reference, style = MaterialTheme.typography.bodySmall)
            }
        },
        text = {
            Column(
                Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "${receipt.cashier}\n${receipt.date}",
                    style = MaterialTheme.typography.bodySmall,
                )
                HorizontalDivider()
                for (line in receipt.lines) {
                    Text(line.name, style = MaterialTheme.typography.titleSmall)
                    ValueRow(
                        "${line.quantity.stripTrailingZeros().toPlainString()} x ${line.sku}",
                        money(line.net + line.tax, receipt.currency),
                    )
                }
                HorizontalDivider()
                ValueRow("Tax", money(receipt.tax, receipt.currency))
                ValueRow("Total", money(receipt.total, receipt.currency), true)
                ValueRow("Cash change", money(receipt.change, receipt.currency))
                Text("Thank you for shopping with us.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        dismissButton = {
            TextButton(
                onClick = {
                    val text = buildString {
                        appendLine(receipt.store)
                        appendLine(receipt.reference)
                        appendLine(receipt.date)
                        receipt.lines.forEach {
                            appendLine(
                                "${it.name} | ${it.quantity.toPlainString()} | ${money(it.net + it.tax, receipt.currency)}"
                            )
                        }
                        appendLine("Tax: ${money(receipt.tax, receipt.currency)}")
                        appendLine("Total: ${money(receipt.total, receipt.currency)}")
                        appendLine("Cash change: ${money(receipt.change, receipt.currency)}")
                    }
                    context.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, text),
                            "Share receipt",
                        )
                    )
                }
            ) {
                Text("Share")
            }
        },
    )
}
