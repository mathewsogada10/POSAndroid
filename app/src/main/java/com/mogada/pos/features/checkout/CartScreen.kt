package com.mogada.pos.features.checkout

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mogada.pos.domain.model.*
import com.mogada.pos.ui.PosState
import com.mogada.pos.ui.PosViewModel
import com.mogada.pos.ui.components.*
import java.math.BigDecimal
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun CartScreen(state: PosState, model: PosViewModel) {
    val currency = checkNotNull(state.store).currency
    val locked = state.busy || state.pending != null
    var payment by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CartLine?>(null) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenHeading("Your basket", "Prices and tax are calculated by your store server.") }
        if (state.till == null)
            item { MessageCard("Open your till before collecting payment. Go to Cash & tills.") }
        if (state.cart.isEmpty())
            item {
                PosCard {
                    Text("Your basket is empty.")
                    Text(
                        "Find items in the Shop tab and tap Add.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        items(state.cart, key = { it.product.id }) { line ->
            PosCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(line.product.name, style = MaterialTheme.typography.titleMedium)
                        Text(line.product.sku, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(
                        onClick = { model.editQuantity(line.product.id, BigDecimal.ZERO) },
                        enabled = !locked,
                    ) {
                        Icon(Icons.Default.DeleteOutline, "Remove ${line.product.name}")
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    OutlinedButton(onClick = { editing = line }, enabled = !locked) {
                        Text("Qty ${line.quantity.stripTrailingZeros().toPlainString()}")
                    }
                    Text(
                        money(line.product.price, currency) + " / " + line.product.unit,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        if (state.cart.isNotEmpty())
            item {
                PosCard {
                    if (state.quote == null) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text("Waiting for a server quote...")
                    }
                    state.quote?.let { quote ->
                        ValueRow("Subtotal", money(quote.subtotal, currency))
                        ValueRow("Tax", money(quote.tax, currency))
                        HorizontalDivider()
                        ValueRow("Total due", money(quote.total, currency), true)
                    }
                    Button(
                        onClick = { payment = true },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        enabled = !locked && state.till != null && state.quote != null,
                    ) {
                        Text("Collect payment")
                    }
                    TextButton(onClick = model::clearCart, enabled = !locked) {
                        Text("Clear basket")
                    }
                    Text(
                        "Checkout is online-only. Never collect an electronic payment twice after a connection loss.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
    }
    editing?.let { line ->
        var units by remember(line.product.id) { mutableStateOf(line.quantity.toPlainString()) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Quantity") },
            text = {
                PosField(
                    "${line.product.name} (${line.product.unit})",
                    units,
                    { units = it },
                    numeric = true,
                    hint = "Up to three decimal places. Stock is checked at checkout.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        model.editQuantity(line.product.id, checkNotNull(quantity(units)))
                        editing = null
                    },
                    enabled = quantity(units) != null,
                ) {
                    Text("Update")
                }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } },
        )
    }
    if (payment && state.quote != null)
        PaymentDialog(state.quote, currency, { payment = false }) { tenders ->
            payment = false
            model.checkout(tenders)
        }
}

@Composable
private fun PaymentDialog(
    quote: Quote,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (JSONArray) -> Unit,
) {
    var cash by remember { mutableStateOf(quote.total.toPlainString()) }
    var card by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var cardReference by remember { mutableStateOf("") }
    var mobileReference by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf(false) }
    val cashAmount = if (cash.isBlank()) BigDecimal.ZERO else amount(cash, true)
    val cardAmount = if (card.isBlank()) BigDecimal.ZERO else amount(card, true)
    val mobileAmount = if (mobile.isBlank()) BigDecimal.ZERO else amount(mobile, true)
    val electronic = (cardAmount ?: BigDecimal.ZERO) + (mobileAmount ?: BigDecimal.ZERO)
    val total = (cashAmount ?: BigDecimal.ZERO) + electronic
    val change = total - quote.total
    val electronicValid =
        (cardAmount?.signum() != 1 || cardReference.isNotBlank()) &&
            (mobileAmount?.signum() != 1 || mobileReference.isNotBlank()) &&
            (electronic.signum() == 0 || confirmed)
    val valid =
        cashAmount != null &&
            cardAmount != null &&
            mobileAmount != null &&
            change.signum() >= 0 &&
            electronic <= quote.total &&
            electronicValid
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Collect ${money(quote.total, currency)}") },
        text = {
            androidx.compose.foundation.rememberScrollState().let { scroll ->
                Column(
                    Modifier.heightIn(max = 480.dp).verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "Split tender is supported. Enter only the amounts collected.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    PosField("Cash received", cash, { cash = it }, numeric = true)
                    PosField("Card amount", card, { card = it }, numeric = true)
                    if ((cardAmount ?: BigDecimal.ZERO).signum() > 0)
                        PosField(
                            "Card terminal reference",
                            cardReference,
                            { cardReference = it.take(100) },
                        )
                    PosField("Mobile money amount", mobile, { mobile = it }, numeric = true)
                    if ((mobileAmount ?: BigDecimal.ZERO).signum() > 0)
                        PosField(
                            "Mobile payment reference",
                            mobileReference,
                            { mobileReference = it.take(100) },
                        )
                    if (electronic.signum() > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(confirmed, { confirmed = it })
                            Text(
                                "I verified successful payment on the external provider or terminal.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Text(
                            "This records an external payment; it does not charge a card or mobile account.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    ValueRow("Cash change", money(change.max(BigDecimal.ZERO), currency))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val payments = JSONArray()
                    fun add(method: String, value: BigDecimal, reference: String?) {
                        if (value.signum() > 0)
                            payments.put(
                                JSONObject()
                                    .put("method", method)
                                    .put("amount", value)
                                    .put("externalReference", reference ?: JSONObject.NULL)
                                    .put("confirmed", true)
                            )
                    }
                    add("CASH", checkNotNull(cashAmount), null)
                    add("CARD", checkNotNull(cardAmount), cardReference.trim())
                    add("MOBILE_MONEY", checkNotNull(mobileAmount), mobileReference.trim())
                    onConfirm(payments)
                },
                enabled = valid,
            ) {
                Text("Confirm payment")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Back") } },
    )
}
