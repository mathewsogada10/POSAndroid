package com.mogada.pos.core.network

import com.mogada.pos.BuildConfig
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class ApiException(val status: Int, val code: String, message: String) : IOException(message) {
    val uncertain
        get() = status == 0 || status >= 500
}

class PosApi {
    private val client =
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .callTimeout(35, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    var baseUrl: String = ""
        private set

    var token: String? = null

    fun configure(value: String) {
        val url = value.trim().trimEnd('/').toHttpUrl()
        require(
            url.username.isEmpty() &&
                url.password.isEmpty() &&
                url.encodedPath == "/" &&
                url.query == null &&
                url.fragment == null
        ) {
            "Use the server origin only, without credentials, path or query."
        }
        require(
            url.isHttps ||
                BuildConfig.DEBUG && url.host in setOf("10.0.2.2", "localhost", "127.0.0.1")
        ) {
            "Use HTTPS. Debug HTTP is allowed only for the emulator or local adb forwarding."
        }
        baseUrl = url.toString().trimEnd('/')
    }

    suspend fun request(path: String, body: JSONObject? = null, key: String? = null): JSONObject? =
        execute(path, body, key)?.let(::JSONObject)

    suspend fun list(path: String): JSONArray =
        JSONArray(checkNotNull(execute(path, null, null)) { "Missing server response." })

    private suspend fun execute(path: String, body: JSONObject?, key: String?): String? =
        withContext(Dispatchers.IO) {
            check(baseUrl.isNotEmpty()) { "Set the POS server address first." }
            val builder =
                Request.Builder()
                    .url(baseUrl + path)
                    .header("Accept", "application/json")
                    .header("X-POS-Client", "android")
            token?.let { builder.header("Authorization", "Bearer $it") }
            key?.let { builder.header("Idempotency-Key", it) }
            if (body != null)
                builder.post(
                    body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
                )
            try {
                client.newCall(builder.build()).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val error =
                            try {
                                JSONObject(text)
                            } catch (_: JSONException) {
                                null
                            }
                        throw ApiException(
                            response.code,
                            error?.optString("code").orEmpty(),
                            error?.optString("message")?.takeIf { it.isNotBlank() }
                                ?: "Server request failed (${response.code}). Check connectivity and retry.",
                        )
                    }
                    if (text.isBlank() || text == "null") null else text
                }
            } catch (error: ApiException) {
                throw error
            } catch (error: IOException) {
                throw ApiException(
                        0,
                        "NETWORK",
                        "Connection interrupted. Retry the pending request unchanged; do not collect payment again.",
                    )
                    .apply { initCause(error) }
            }
        }
}
