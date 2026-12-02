package com.mogada.pos.data.repository

import com.mogada.pos.core.network.ApiException
import com.mogada.pos.core.network.PosApi
import com.mogada.pos.core.security.SecureStore
import com.mogada.pos.data.remote.*
import com.mogada.pos.domain.model.*
import java.net.URLEncoder
import java.time.LocalDate
import java.util.UUID
import org.json.JSONObject

class PosRepository(private val api: PosApi, private val vault: SecureStore) {
    var operator: Operator? = null
        private set

    val server
        get() = api.baseUrl

    private val owner
        get() = "$server|${checkNotNull(operator).id}"

    suspend fun restore(): Operator? {
        val saved = vault.read("session")?.let(::JSONObject) ?: return null
        api.configure(saved.getString("server"))
        api.token = saved.getString("token")
        return checkNotNull(api.request("/api/auth/me")).operator().also { operator = it }
    }

    suspend fun login(server: String, username: String, password: String): Operator {
        api.configure(server)
        val pending = pending()
        require(pending == null || pending.owner.startsWith("${api.baseUrl}|")) {
            "A request is pending on another server. Sign in there to recover it first."
        }
        api.token = null
        val result =
            checkNotNull(
                api.request(
                    "/api/auth/login",
                    JSONObject()
                        .put("username", username)
                        .put("password", password)
                        .put("android", true),
                )
            )
        val user = result.getJSONObject("user").operator()
        api.token = result.getString("token")
        operator = user
        vault.write(
            "session",
            JSONObject().put("server", api.baseUrl).put("token", api.token).toString(),
        )
        return user
    }

    suspend fun logout() {
        api.request("/api/auth/logout", JSONObject())
        forgetSession()
    }

    fun forgetSession() {
        vault.write("session", null)
        api.token = null
        operator = null
    }

    suspend fun changePassword(currentPassword: String, newPassword: String) {
        api.request(
            "/api/auth/password",
            JSONObject().put("currentPassword", currentPassword).put("newPassword", newPassword),
        )
        forgetSession()
    }

    suspend fun store(): Store =
        checkNotNull(api.request("/api/settings")).let {
            Store(it.getString("storeName"), it.getString("currency"), it.getString("timeZone"))
        }

    suspend fun products(query: String, page: Int = 0): ProductPage {
        val value =
            checkNotNull(
                api.request(
                    "/api/products?q=${URLEncoder.encode(query, "UTF-8")}&page=$page&size=30"
                )
            )
        return ProductPage(
            value.getJSONArray("items").mapItems { it.product() },
            value.getInt("page"),
            value.getInt("pages"),
            value.getLong("total"),
        )
    }

    suspend fun registers(): List<Register> =
        api.list("/api/tills/registers").mapItems {
            Register(it.getString("id"), it.getString("name"))
        }

    suspend fun till(): Till? = api.request("/api/tills/current")?.till()

    suspend fun quote(cart: List<CartLine>): Quote =
        checkNotNull(api.request("/api/sales/quote", JSONObject().put("lines", cart.jsonLines())))
            .quote()

    suspend fun sales(): List<Receipt> =
        checkNotNull(api.request("/api/sales")).getJSONArray("items").mapItems { it.receipt() }

    suspend fun report(from: LocalDate, to: LocalDate, interval: String): Summary {
        val range = "from=$from&to=$to"
        val result = checkNotNull(api.request("/api/reports/summary?$range"))
        val products =
            api.list("/api/reports/products?$range").mapItems {
                Profit(
                    it.getString("productId"),
                    it.getString("name"),
                    it.decimal("quantity"),
                    it.decimal("netSales"),
                    it.decimal("cogs"),
                    it.decimal("grossProfit"),
                )
            }
        return Summary(
            result.decimal("netSales"),
            result.decimal("tax"),
            result.decimal("cogs"),
            result.decimal("grossProfit"),
            result.decimal("inventoryValue"),
            result.decimal("stockLosses"),
            result.getLong("salesCount"),
            products,
            api.list("/api/reports/trends?$range&interval=$interval").mapItems {
                TrendBucket(
                    it.getString("from"),
                    it.getString("to"),
                    it.decimal("netSales"),
                    it.decimal("cogs"),
                    it.decimal("grossProfit"),
                    it.decimal("tax"),
                )
            },
        )
    }

    fun pending(): PendingCommand? =
        vault.read("pending")?.let(::JSONObject)?.let {
            PendingCommand(
                it.getString("owner"),
                it.getString("path"),
                it.getString("body"),
                it.getString("key"),
                it.getString("kind"),
            )
        }

    fun canRecover(command: PendingCommand): Boolean =
        operator?.passwordChangeRequired == false && command.owner == owner

    fun lastReceipt(): Receipt? = vault.read("receipt:$owner")?.let(::JSONObject)?.receipt()

    suspend fun command(path: String, body: JSONObject, kind: String): JSONObject {
        check(pending() == null) {
            "Recover the pending request before starting another operation."
        }
        val pending =
            PendingCommand(owner, path, body.toString(), UUID.randomUUID().toString(), kind)
        vault.write(
            "pending",
            JSONObject()
                .put("owner", pending.owner)
                .put("path", path)
                .put("body", pending.body)
                .put("key", pending.key)
                .put("kind", kind)
                .toString(),
        )
        return retry()
    }

    suspend fun retry(): JSONObject {
        val pending = checkNotNull(pending()) { "No request is pending." }
        check(canRecover(pending)) {
            "A different operator has a pending request. Ask that operator to sign in and recover it."
        }
        try {
            val result =
                checkNotNull(api.request(pending.path, JSONObject(pending.body), pending.key))
            if (pending.kind == "sale") vault.write("receipt:$owner", result.toString())
            vault.write("pending", null)
            return result
        } catch (error: ApiException) {
            if (!error.uncertain && error.status != 401) vault.write("pending", null)
            throw error
        }
    }
}
