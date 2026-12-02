package com.mogada.pos.features.catalog

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.mogada.pos.domain.model.*
import com.mogada.pos.ui.PosState
import com.mogada.pos.ui.PosViewModel
import com.mogada.pos.ui.components.*

@Composable
fun CatalogScreen(state: PosState, model: PosViewModel, selling: Boolean) {
    val context = LocalContext.current
    val currency = checkNotNull(state.store).currency
    var selected by remember { mutableStateOf<Product?>(null) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeading(
                if (selling) "Point of sale" else "Inventory",
                if (selling) "Find an item. Build a basket. Keep the queue moving."
                else "Costed receiving and version-checked stock taking.",
            )
        }
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PosField(
                    "ID, barcode, SKU or name",
                    state.query,
                    { model.search(it) },
                    Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        GmsBarcodeScanning.getClient(context)
                            .startScan()
                            .addOnSuccessListener { barcode ->
                                barcode.rawValue?.let { model.search(it) }
                            }
                            .addOnFailureListener {
                                model.reportError(
                                    "Scanner unavailable: ${it.message}. Type a barcode or use a keyboard scanner."
                                )
                            }
                    }
                ) {
                    Icon(Icons.Default.QrCodeScanner, "Scan barcode")
                }
            }
        }
        if (state.catalogLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (state.products.isEmpty() && !state.catalogLoading)
            item {
                MessageCard(
                    "No products found. Create your catalog through the web inventory workspace."
                )
            }
        items(state.products, key = { it.id }) { product ->
            PosCard {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            product.category.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Text(product.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            product.sku,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    if (selling)
                        FilledTonalButton(
                            onClick = { model.add(product) },
                            enabled =
                                product.quantity.signum() > 0 &&
                                    state.pending == null &&
                                    !state.busy,
                        ) {
                            Text("Add")
                        }
                    else
                        OutlinedButton(
                            onClick = { selected = product },
                            enabled = state.pending == null && !state.busy,
                        ) {
                            Text("Manage")
                        }
                }
                ValueRow(
                    money(product.price, currency),
                    "${product.quantity.stripTrailingZeros().toPlainString()} ${product.unit}",
                )
                if (product.quantity <= product.reorder)
                    Text(
                        "Low stock - reorder recommended",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall,
                    )
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { model.search(state.query, state.page - 1) },
                    enabled = state.page > 0 && !state.catalogLoading,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Previous page")
                }
                Text(
                    "Page ${state.page + 1} of ${state.pages.coerceAtLeast(1)}",
                    style = MaterialTheme.typography.bodySmall,
                )
                IconButton(
                    onClick = { model.search(state.query, state.page + 1) },
                    enabled = state.page + 1 < state.pages && !state.catalogLoading,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, "Next page")
                }
            }
        }
    }
    selected?.let { product -> StockDialog(product, state, model) { selected = null } }
}

@Composable
private fun StockDialog(
    product: Product,
    state: PosState,
    model: PosViewModel,
    onDismiss: () -> Unit,
) {
    var receiving by remember { mutableStateOf(true) }
    var reference by remember { mutableStateOf("") }
    var units by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    val counted =
        units.toBigDecimalOrNull()?.takeIf {
            it.signum() >= 0 &&
                it <= java.math.BigDecimal("999999.999") &&
                it.stripTrailingZeros().scale() <= 3
        }
    val unitCost =
        cost.toBigDecimalOrNull()?.takeIf {
            it.signum() >= 0 &&
                it <= java.math.BigDecimal("999999999.999999") &&
                it.stripTrailingZeros().scale() <= 6
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(product.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row {
                    FilterChip(receiving, { receiving = true }, { Text("Receive") })
                    Spacer(Modifier.width(10.dp))
                    FilterChip(!receiving, { receiving = false }, { Text("Count") })
                }
                PosField("Unique reference", reference, { reference = it.take(80) })
                PosField(
                    if (receiving) "Quantity received" else "Physical quantity counted",
                    units,
                    { units = it },
                    numeric = true,
                )
                if (receiving)
                    PosField(
                        "Buying price per unit",
                        cost,
                        { cost = it },
                        numeric = true,
                        hint = "Buying cost, not selling price. Up to 6 decimals.",
                    )
                else PosField("Count reason", reason, { reason = it.take(500) })
                Text(
                    if (receiving) "For supplier orders and freight allocation, use web receiving."
                    else
                        "Captured against version ${product.version}. Approval is completed by a manager on the web.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (receiving)
                        model.receive(
                            product,
                            reference.trim(),
                            checkNotNull(quantity(units)),
                            checkNotNull(unitCost),
                        )
                    else
                        model.count(product, reference.trim(), checkNotNull(counted), reason.trim())
                    onDismiss()
                },
                enabled =
                    !state.busy &&
                        state.pending == null &&
                        reference.isNotBlank() &&
                        if (receiving) quantity(units) != null && unitCost != null
                        else counted != null && reason.isNotBlank(),
            ) {
                Text(if (receiving) "Receive stock" else "Capture count")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
