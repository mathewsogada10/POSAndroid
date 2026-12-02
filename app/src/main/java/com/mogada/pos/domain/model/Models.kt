package com.mogada.pos.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency

data class Operator(
    val id: String,
    val username: String,
    val displayName: String,
    val role: String,
    val passwordChangeRequired: Boolean = false,
) {
    val canSell
        get() = !passwordChangeRequired && role in setOf("ADMIN", "MANAGER", "CASHIER")

    val canStock
        get() = !passwordChangeRequired && role in setOf("ADMIN", "MANAGER", "INVENTORY")

    val canReport
        get() = !passwordChangeRequired && role in setOf("ADMIN", "MANAGER", "AUDITOR")
}

data class Store(val name: String, val currency: String, val timeZone: String)

data class Product(
    val id: String,
    val version: Long,
    val sku: String,
    val name: String,
    val category: String,
    val unit: String,
    val barcodes: List<String>,
    val price: BigDecimal,
    val quantity: BigDecimal,
    val reorder: BigDecimal,
)

data class ProductPage(val items: List<Product>, val page: Int, val pages: Int, val total: Long)

data class Register(val id: String, val name: String)

data class Till(
    val id: String,
    val register: String,
    val openingCash: BigDecimal,
    val expectedCash: BigDecimal,
)

data class CartLine(val product: Product, val quantity: BigDecimal)

data class Quote(val subtotal: BigDecimal, val tax: BigDecimal, val total: BigDecimal)

data class ReceiptLine(
    val name: String,
    val sku: String,
    val quantity: BigDecimal,
    val net: BigDecimal,
    val tax: BigDecimal,
)

data class Receipt(
    val id: String,
    val reference: String,
    val store: String,
    val currency: String,
    val cashier: String,
    val date: String,
    val total: BigDecimal,
    val tax: BigDecimal,
    val change: BigDecimal,
    val lines: List<ReceiptLine>,
)

data class Profit(
    val productId: String,
    val name: String,
    val quantity: BigDecimal,
    val net: BigDecimal,
    val cost: BigDecimal,
    val profit: BigDecimal,
)

data class Summary(
    val net: BigDecimal,
    val tax: BigDecimal,
    val cost: BigDecimal,
    val profit: BigDecimal,
    val stockValue: BigDecimal,
    val losses: BigDecimal,
    val sales: Long,
    val products: List<Profit>,
    val trends: List<TrendBucket>,
)

data class TrendBucket(
    val from: String,
    val to: String,
    val net: BigDecimal,
    val cost: BigDecimal,
    val profit: BigDecimal,
    val tax: BigDecimal,
)

data class PendingCommand(
    val owner: String,
    val path: String,
    val body: String,
    val key: String,
    val kind: String,
)

fun money(value: BigDecimal, currency: String): String =
    NumberFormat.getCurrencyInstance()
        .apply {
            this.currency = Currency.getInstance(currency)
            minimumFractionDigits = 2
            maximumFractionDigits = 2
            roundingMode = RoundingMode.HALF_UP
        }
        .format(value)

fun quantity(value: String): BigDecimal? =
    value.toBigDecimalOrNull()?.takeIf {
        it > BigDecimal.ZERO &&
            it <= BigDecimal("999999.999") &&
            it.stripTrailingZeros().scale() <= 3
    }

fun amount(value: String, zeroAllowed: Boolean = false): BigDecimal? =
    value.toBigDecimalOrNull()?.takeIf {
        (it > BigDecimal.ZERO || zeroAllowed && it.signum() == 0) &&
            it <= BigDecimal("999999999.99") &&
            it.stripTrailingZeros().scale() <= 2
    }
