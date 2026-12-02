package com.mogada.pos.features.till

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mogada.pos.domain.model.*
import com.mogada.pos.ui.PosState
import com.mogada.pos.ui.PosViewModel
import com.mogada.pos.ui.components.*

@Composable
fun TillScreen(state: PosState, model: PosViewModel) {
    var register by
        remember(state.registers) { mutableStateOf(state.registers.firstOrNull()?.id.orEmpty()) }
    var cash by remember(state.till?.id) { mutableStateOf("") }
    var reason by remember(state.till?.id) { mutableStateOf("") }
    val locked = state.busy || state.pending != null
    val currency = checkNotNull(state.store).currency
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ScreenHeading("Cash & tills", "Start with a float. Finish with an accountable count.")
        val till = state.till
        if (till == null)
            PosCard {
                Text("Open your till", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Choose a register. Each register and operator can have only one open till.",
                    style = MaterialTheme.typography.bodySmall,
                )
                for (counter in state.registers) FilterChip(
                    register == counter.id,
                    { register = counter.id },
                    { Text(counter.name) },
                    enabled = !locked,
                )
                PosField(
                    "Opening cash float",
                    cash,
                    { cash = it },
                    numeric = true,
                    enabled = !locked,
                )
                Button(
                    onClick = { model.openTill(register, checkNotNull(amount(cash, true))) },
                    enabled = !locked && register.isNotBlank() && amount(cash, true) != null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Open till")
                }
            }
        else {
            PosCard {
                Text(till.register, style = MaterialTheme.typography.titleLarge)
                ValueRow("Opening cash", money(till.openingCash, currency))
                ValueRow("Expected cash", money(till.expectedCash, currency), true)
                Text(
                    "Includes applied cash sales, refunds and manager cash movements. Cash change is excluded.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            PosCard {
                Text("Count & close", style = MaterialTheme.typography.titleLarge)
                PosField(
                    "Cash physically counted",
                    cash,
                    { cash = it },
                    numeric = true,
                    enabled = !locked,
                )
                PosField(
                    "Variance explanation",
                    reason,
                    { reason = it.take(500) },
                    enabled = !locked,
                    hint = "Required if the count differs from expected cash.",
                )
                amount(cash, true)?.let {
                    ValueRow("Variance", money(it - till.expectedCash, currency))
                }
                Button(
                    onClick = { model.closeTill(checkNotNull(amount(cash, true)), reason.trim()) },
                    enabled =
                        !locked &&
                            amount(cash, true) != null &&
                            (amount(cash, true)?.compareTo(till.expectedCash) == 0 ||
                                reason.isNotBlank()),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Close & lock till")
                }
                Text(
                    "Closed tills cannot accept new sales. Paid-in, paid-out and safe drops are managed on the web.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
