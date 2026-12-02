package com.mogada.pos.data.remote

import com.mogada.pos.domain.model.*
import java.math.BigDecimal
import org.json.JSONArray
import org.json.JSONObject

fun JSONObject.decimal(key: String) = BigDecimal(get(key).toString())

fun <T> JSONArray.mapItems(transform: (JSONObject) -> T): List<T> =
    (0 until length()).map { transform(getJSONObject(it)) }

fun JSONObject.operator() =
    Operator(
        getString("id"),
        getString("username"),
        getString("displayName"),
        getString("role"),
        optBoolean("passwordChangeRequired", false),
    )

fun JSONObject.product() =
    Product(
        getString("id"),
        getLong("version"),
        getString("sku"),
        getString("name"),
        getString("category"),
        getString("unit"),
        getJSONArray("barcodes").let { codes -> (0 until codes.length()).map(codes::getString) },
        decimal("sellingPrice"),
        decimal("quantity"),
        decimal("reorderLevel"),
    )

fun JSONObject.till() =
    Till(getString("id"), getString("register"), decimal("openingCash"), decimal("expectedCash"))

fun JSONObject.quote() = Quote(decimal("subtotal"), decimal("tax"), decimal("total"))

fun JSONObject.receipt() =
    Receipt(
        getString("id"),
        getString("reference"),
        getString("storeName"),
        getString("currency"),
        getString("cashier"),
        getString("createdAt"),
        decimal("total"),
        decimal("tax"),
        decimal("changeAmount"),
        getJSONArray("lines").mapItems {
            ReceiptLine(
                it.getString("name"),
                it.getString("sku"),
                it.decimal("quantity"),
                it.decimal("net"),
                it.decimal("tax"),
            )
        },
    )

fun List<CartLine>.jsonLines() =
    JSONArray().apply {
        for (line in this@jsonLines) put(
            JSONObject()
                .put("productId", line.product.id)
                .put("quantity", line.quantity)
                .put("discount", BigDecimal.ZERO)
        )
    }
