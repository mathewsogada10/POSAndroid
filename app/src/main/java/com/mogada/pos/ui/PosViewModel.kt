package com.mogada.pos.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mogada.pos.core.network.ApiException
import com.mogada.pos.data.remote.*
import com.mogada.pos.data.repository.PosRepository
import com.mogada.pos.domain.model.*
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class PosState(
    val starting: Boolean = true,
    val busy: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val server: String = "",
    val user: Operator? = null,
    val store: Store? = null,
    val products: List<Product> = emptyList(),
    val page: Int = 0,
    val pages: Int = 0,
    val query: String = "",
    val catalogLoading: Boolean = false,
    val cart: List<CartLine> = emptyList(),
    val quote: Quote? = null,
    val till: Till? = null,
    val registers: List<Register> = emptyList(),
    val pending: PendingCommand? = null,
    val canRecover: Boolean = false,
    val receipt: Receipt? = null,
    val sales: List<Receipt> = emptyList(),
    val summary: Summary? = null,
)

class PosViewModel(private val repository: PosRepository) : ViewModel() {
    private val mutable = MutableStateFlow(PosState())
    val state = mutable.asStateFlow()
    private var searchJob: Job? = null
    private var quoteJob: Job? = null
    private var cartRevision = 0

    init {
        perform {
            repository.restore()?.let { connected(it) }
            mutable.update { it.copy(starting = false, server = repository.server) }
        }
    }

    private fun perform(action: suspend () -> Unit) {
        if (mutable.value.busy) return
        mutable.update { it.copy(busy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (error is ApiException && error.status == 401) {
                    repository.forgetSession()
                    mutable.update { PosState(starting = false, server = repository.server) }
                }
                mutable.update {
                    it.copy(
                        starting = false,
                        error =
                            error.message
                                ?: "The operation failed. Review server state before retrying.",
                    )
                }
            } finally {
                try {
                    val pending = repository.pending()
                    mutable.update {
                        it.copy(
                            busy = false,
                            pending = pending,
                            canRecover =
                                pending != null &&
                                    repository.operator != null &&
                                    repository.canRecover(pending),
                        )
                    }
                } catch (error: Exception) {
                    mutable.update {
                        it.copy(
                            busy = false,
                            error =
                                "Secure recovery storage could not be read: ${error.message}. Contact support; do not clear application data.",
                        )
                    }
                }
            }
        }
    }

    private suspend fun connected(user: Operator) {
        if (user.passwordChangeRequired) {
            searchJob?.cancel()
            quoteJob?.cancel()
            mutable.value =
                PosState(
                    starting = false,
                    busy = mutable.value.busy,
                    user = user,
                    server = repository.server,
                )
            return
        }
        val store = repository.store()
        val till = if (user.canSell) repository.till() else null
        val registers = if (user.canSell) repository.registers() else emptyList()
        val receipt = repository.lastReceipt()
        mutable.update {
            it.copy(
                starting = false,
                user = user,
                store = store,
                till = till,
                registers = registers,
                server = repository.server,
                receipt = receipt,
            )
        }
        search("")
    }

    fun login(server: String, username: String, password: String) = perform {
        connected(repository.login(server, username.trim(), password))
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmation: String) =
        perform {
            require(newPassword == confirmation) { "The new passwords do not match." }
            require(
                newPassword.length in 12..72 && newPassword.toByteArray(Charsets.UTF_8).size <= 72
            ) {
                "Use 12-72 characters and at most 72 UTF-8 bytes."
            }
            require(newPassword != currentPassword) {
                "Choose a password different from your temporary password."
            }
            repository.changePassword(currentPassword, newPassword)
            mutable.value =
                PosState(
                    starting = false,
                    busy = true,
                    server = repository.server,
                    message = "Password updated. Sign in with your new password.",
                )
        }

    fun logout() = perform {
        searchJob?.cancel()
        quoteJob?.cancel()
        repository.logout()
        mutable.value = PosState(starting = false, busy = true, server = repository.server)
    }

    fun dismissError() {
        mutable.update { it.copy(error = null, message = null) }
    }

    fun reportError(message: String) {
        mutable.update { it.copy(error = message) }
    }

    fun search(query: String, page: Int = 0) {
        searchJob?.cancel()
        mutable.update { it.copy(query = query, catalogLoading = true) }
        searchJob =
            viewModelScope.launch {
                try {
                    delay(250)
                    val result = repository.products(query, page)
                    mutable.update {
                        it.copy(
                            products = result.items,
                            page = result.page,
                            pages = result.pages,
                            catalogLoading = false,
                        )
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    mutable.update {
                        it.copy(
                            catalogLoading = false,
                            error = error.message ?: "Product search failed.",
                        )
                    }
                }
            }
    }

    fun add(product: Product) {
        if (mutable.value.pending != null || mutable.value.busy) return
        val cart = mutable.value.cart.toMutableList()
        val index = cart.indexOfFirst { it.product.id == product.id }
        val updated =
            if (index >= 0) cart[index].quantity + BigDecimal.ONE
            else BigDecimal.ONE.min(product.quantity)
        if (updated > product.quantity || updated <= BigDecimal.ZERO) {
            reportError("There is not enough stock available.")
            return
        }
        if (index >= 0) cart[index] = CartLine(product, updated)
        else cart.add(CartLine(product, updated))
        updateCart(cart)
    }

    fun editQuantity(id: String, value: BigDecimal) {
        if (mutable.value.pending != null || mutable.value.busy) return
        val cart =
            mutable.value.cart.mapNotNull {
                if (it.product.id == id)
                    if (value > BigDecimal.ZERO) it.copy(quantity = value) else null
                else it
            }
        updateCart(cart)
    }

    fun clearCart() {
        if (mutable.value.pending == null && !mutable.value.busy) updateCart(emptyList())
    }

    private fun updateCart(cart: List<CartLine>) {
        quoteJob?.cancel()
        val revision = ++cartRevision
        mutable.update { it.copy(cart = cart, quote = null) }
        if (cart.isEmpty()) return
        quoteJob =
            viewModelScope.launch {
                try {
                    delay(250)
                    val quote = repository.quote(cart)
                    if (revision == cartRevision) mutable.update { it.copy(quote = quote) }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    mutable.update {
                        it.copy(
                            error =
                                error.message ?: "Could not calculate totals. Checkout is disabled."
                        )
                    }
                }
            }
    }

    fun checkout(payments: JSONArray) = perform {
        val current = mutable.value
        val body =
            JSONObject()
                .put("tillId", checkNotNull(current.till).id)
                .put("lines", current.cart.jsonLines())
                .put("payments", payments)
                .put("expectedTotal", checkNotNull(current.quote).total)
                .put("discountReason", "")
        val receipt = repository.command("/api/sales", body, "sale").receipt()
        saleCompleted(receipt)
    }

    private suspend fun saleCompleted(receipt: Receipt) {
        quoteJob?.cancel()
        cartRevision++
        mutable.update {
            it.copy(
                cart = emptyList(),
                quote = null,
                receipt = receipt,
                message = "Payment recorded. Do not collect it again.",
            )
        }
        val till = repository.till()
        mutable.update { it.copy(till = till) }
        search(mutable.value.query, mutable.value.page)
    }

    fun hideReceipt() {
        mutable.update { it.copy(receipt = null) }
    }

    fun showReceipt(receipt: Receipt) {
        mutable.update { it.copy(receipt = receipt) }
    }

    fun retry() = perform {
        val kind = checkNotNull(repository.pending()).kind
        val result = repository.retry()
        if (kind == "sale") saleCompleted(result.receipt())
        else {
            val till = if (mutable.value.user?.canSell == true) repository.till() else null
            mutable.update { it.copy(till = till, message = "Pending request confirmed.") }
            search(mutable.value.query)
        }
    }

    fun openTill(registerId: String, cash: BigDecimal) = perform {
        val result =
            repository.command(
                "/api/tills",
                JSONObject().put("registerId", registerId).put("openingCash", cash),
                "till-open",
            )
        mutable.update { it.copy(till = result.till(), message = "Till opened.") }
    }

    fun closeTill(cash: BigDecimal, reason: String) = perform {
        repository.command(
            "/api/tills/${checkNotNull(mutable.value.till).id}/close",
            JSONObject().put("countedCash", cash).put("reason", reason),
            "till-close",
        )
        mutable.update { it.copy(till = null, message = "Till closed and counted cash recorded.") }
    }

    fun receive(product: Product, reference: String, quantity: BigDecimal, cost: BigDecimal) =
        perform {
            val line =
                JSONObject()
                    .put("productId", product.id)
                    .put("quantity", quantity)
                    .put("unitCost", cost)
            repository.command(
                "/api/inventory/receipts",
                JSONObject()
                    .put("reference", reference)
                    .put("landedCost", BigDecimal.ZERO)
                    .put("notes", "Android stock receiving")
                    .put("lines", JSONArray().put(line)),
                "receive",
            )
            mutable.update { it.copy(message = "Costed stock received.") }
            search(mutable.value.query)
        }

    fun count(product: Product, reference: String, quantity: BigDecimal, reason: String) = perform {
        val line =
            JSONObject()
                .put("productId", product.id)
                .put("counted", quantity)
                .put("version", product.version)
        repository.command(
            "/api/inventory/counts",
            JSONObject()
                .put("reference", reference)
                .put("reason", reason)
                .put("lines", JSONArray().put(line)),
            "count",
        )
        mutable.update {
            it.copy(
                message = "Stock count captured. A manager must review and approve it on the web."
            )
        }
    }

    fun loadSales() = perform {
        val sales = repository.sales()
        mutable.update { it.copy(sales = sales) }
    }

    fun loadReport(from: LocalDate, to: LocalDate, interval: String) = perform {
        require(!to.isBefore(from) && java.time.temporal.ChronoUnit.DAYS.between(from, to) <= 365) {
            "Choose an inclusive date range of at most 366 days."
        }
        require(interval in setOf("WEEK", "MONTH")) { "Choose weekly or monthly grouping." }
        mutable.update { it.copy(summary = null) }
        val result = repository.report(from, to, interval)
        mutable.update { it.copy(summary = result) }
    }
}
