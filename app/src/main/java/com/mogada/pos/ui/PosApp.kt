package com.mogada.pos.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mogada.pos.R
import com.mogada.pos.features.auth.LoginScreen
import com.mogada.pos.features.auth.PasswordChangeScreen
import com.mogada.pos.features.catalog.CatalogScreen
import com.mogada.pos.features.checkout.CartScreen
import com.mogada.pos.features.reports.ReportsScreen
import com.mogada.pos.features.sales.ReceiptDialog
import com.mogada.pos.features.sales.ReceiptsScreen
import com.mogada.pos.features.settings.AppearanceDialog
import com.mogada.pos.features.till.TillScreen
import com.mogada.pos.ui.components.MessageCard

private data class Tab(val id: String, val label: String, val icon: ImageVector)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosApp(model: PosViewModel, darkTheme: Boolean, onThemeChange: (Boolean) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf("shop") }
    var appearanceOpen by rememberSaveable { mutableStateOf(false) }
    if (appearanceOpen) AppearanceDialog(darkTheme, onThemeChange) { appearanceOpen = false }
    val user = state.user
    if (state.starting) {
        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    if (user == null) {
        Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
            LoginScreen(state, model::login) { appearanceOpen = true }
        }
        return
    }
    if (user.passwordChangeRequired) {
        Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
            PasswordChangeScreen(state, model::changePassword, model::logout)
        }
        return
    }
    val tabs = buildList {
        if (user.canSell) {
            add(Tab("shop", "Shop", Icons.Default.Storefront))
            add(Tab("cart", "Basket ${state.cart.size}", Icons.Default.ShoppingBag))
        }
        if (user.canStock) add(Tab("stock", "Stock", Icons.Default.Inventory2))
        if (user.canSell) add(Tab("till", "Till", Icons.Default.AccountBalanceWallet))
        if (user.canReport) add(Tab("reports", "Reports", Icons.Default.BarChart))
        else if (user.canSell)
            add(Tab("receipts", "Receipts", Icons.AutoMirrored.Filled.ReceiptLong))
    }
    val tab = tabs.firstOrNull { it.id == selected }?.id ?: tabs.first().id
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            stringResource(R.string.app_name),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "${state.store?.name.orEmpty()} | ${user.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { appearanceOpen = true }) {
                        Icon(Icons.Default.Palette, "Appearance settings")
                    }
                    if (user.canReport && user.canSell)
                        IconButton(onClick = { selected = "receipts" }) {
                            Icon(Icons.AutoMirrored.Filled.ReceiptLong, "Recent receipts")
                        }
                    IconButton(onClick = model::logout, enabled = !state.busy) {
                        Icon(Icons.AutoMirrored.Filled.Logout, "Sign out")
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                for (item in tabs) NavigationBarItem(
                    selected = tab == item.id && selected != "receipts",
                    onClick = { selected = item.id },
                    icon = { Icon(item.icon, item.label) },
                    label = { Text(item.label) },
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.error?.let { message ->
                Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    MessageCard(message, true) {
                        TextButton(onClick = model::dismissError) { Text("Dismiss") }
                    }
                }
            }
            state.message?.let { message ->
                Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    MessageCard(message) {
                        TextButton(onClick = model::dismissError) { Text("Dismiss") }
                    }
                }
            }
            state.pending?.let {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    MessageCard(
                        if (state.canRecover)
                            "An operation is pending. Recover its original result before collecting payment or starting another operation."
                        else
                            "Another operator has an unresolved request. Ask that operator to sign in and recover it. Do not clear app data."
                    ) {
                        if (state.canRecover)
                            Button(onClick = model::retry, enabled = !state.busy) {
                                Text("Recover request")
                            }
                    }
                }
            }
            Box(Modifier.weight(1f)) {
                when {
                    selected == "receipts" && (user.canSell || user.canReport) ->
                        ReceiptsScreen(state, model)
                    tab == "shop" -> CatalogScreen(state, model, true)
                    tab == "cart" -> CartScreen(state, model)
                    tab == "stock" -> CatalogScreen(state, model, false)
                    tab == "till" -> TillScreen(state, model)
                    tab == "reports" -> ReportsScreen(state, model)
                }
            }
        }
    }
    state.receipt?.let { ReceiptDialog(it, model::hideReceipt) }
}
