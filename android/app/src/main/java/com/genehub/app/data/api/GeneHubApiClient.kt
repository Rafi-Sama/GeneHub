package com.genehub.app.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.ConnectionPool
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException

class GeneHubApiClient(
    private val tokenProvider: () -> String?
) {
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    // Dedicated client sharing the pool for endpoints that may trigger Render free-tier cold starts.
    private val longReadClient: OkHttpClient = httpClient.newBuilder()
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    // Fast client for non-blocking live service health pings.
    private val pingClient: OkHttpClient = httpClient.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun Request.Builder.withSession(): Request.Builder {
        val token = tokenProvider()
        if (!token.isNullOrBlank()) {
            header("Cookie", "${ApiConfig.SESSION_COOKIE_NAME}=$token")
        }
        return this
    }

    suspend fun login(email: String, password: String, remember: Boolean = true): AuthOutcome =
        withContext(Dispatchers.IO) {
            val body = FormBody.Builder()
                .add("email", email.trim())
                .add("password", password)
                .add("remember", remember.toString())
                .build()

            val request = Request.Builder()
                .url("${ApiConfig.webBaseUrl}/api/auth/login")
                .post(body)
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    val token = AuthRedirectParser.extractSessionToken(response.headers("Set-Cookie"))
                    val location = response.header("Location")
                    val params = AuthRedirectParser.parseRedirectQuery(location)
                    val path = location?.substringAfter(ApiConfig.webBaseUrl, location)?.substringBefore('?')

                    when {
                        token != null -> AuthOutcome(success = true, sessionToken = token, portalPath = path)
                        params["status"] == "2fa_required" -> AuthOutcome(
                            success = false,
                            message = "Two-factor authentication is enabled on this account. Sign in on the web portal."
                        )
                        params["error"] == "UNKNOWN_ERROR" -> AuthOutcome(
                            success = false,
                            message = "Invalid email or password. Please check your credentials and try again."
                        )
                        else -> AuthOutcome(
                            success = false,
                            message = AuthRedirectParser.friendlyAuthError(params)
                                ?: "Invalid email or password (HTTP ${response.code})."
                        )
                    }
                }
            } catch (e: IOException) {
                AuthOutcome(success = false, message = formatNetworkError(e))
            }
        }

    suspend fun register(
        fullName: String,
        email: String,
        password: String,
        accountCategory: String
    ): AuthOutcome = withContext(Dispatchers.IO) {
        val body = FormBody.Builder()
            .add("fullName", fullName.trim())
            .add("email", email.trim())
            .add("accountCategory", accountCategory)
            .add("password", password)
            .add("confirmPassword", password)
            .add("termsAccepted", "true")
            .add("medicalAcknowledged", "true")
            .build()

        val request = Request.Builder()
            .url("${ApiConfig.webBaseUrl}/api/auth/register")
            .post(body)
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val token = AuthRedirectParser.extractSessionToken(response.headers("Set-Cookie"))
                val location = response.header("Location")
                val params = AuthRedirectParser.parseRedirectQuery(location)
                val path = location?.substringAfter(ApiConfig.webBaseUrl, location)?.substringBefore('?')

                if (token != null) {
                    AuthOutcome(success = true, sessionToken = token, portalPath = path)
                } else {
                    AuthOutcome(
                        success = false,
                        message = if (params["error"] == "UNKNOWN_ERROR") {
                            "Could not create account. Verify your name, email, and password (12+ chars with upper, lower, and number)."
                        } else {
                            AuthRedirectParser.friendlyAuthError(params)
                                ?: "Could not create account (HTTP ${response.code})."
                        }
                    )
                }
            }
        } catch (e: IOException) {
            AuthOutcome(success = false, message = formatNetworkError(e))
        }
    }

    suspend fun loginWithFirebaseToken(idToken: String, remember: Boolean = true): AuthOutcome =
        withContext(Dispatchers.IO) {
            val payload = buildJsonObject {
                put("idToken", idToken)
                put("remember", remember)
            }.toString()

            val request = Request.Builder()
                .url("${ApiConfig.webBaseUrl}/api/auth/firebase/session")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    val bodyString = response.body?.string().orEmpty()
                    val token = AuthRedirectParser.extractSessionToken(response.headers("Set-Cookie"))
                    val parsedBody = runCatching {
                        json.parseToJsonElement(bodyString) as? JsonObject
                    }.getOrNull()
                    val redirectPath = (parsedBody?.get("redirectTo") as? JsonPrimitive)?.content

                    if (response.isSuccessful && token != null) {
                        AuthOutcome(success = true, sessionToken = token, portalPath = redirectPath)
                    } else {
                        val serverMessage = (parsedBody?.get("message") as? JsonPrimitive)?.content
                        val serverError = (parsedBody?.get("error") as? JsonPrimitive)?.content
                        AuthOutcome(
                            success = false,
                            message = serverMessage
                                ?: AuthRedirectParser.friendlyAuthError(
                                    if (serverError != null) mapOf("error" to serverError) else emptyMap()
                                )
                                ?: "Google sign-in failed (HTTP ${response.code})."
                        )
                    }
                }
            } catch (e: IOException) {
                AuthOutcome(success = false, message = formatNetworkError(e))
            }
        }

    suspend fun logout() = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${ApiConfig.webBaseUrl}/api/auth/logout")
            .post("".toRequestBody(null))
            .withSession()
            .build()
        runCatching { pingClient.newCall(request).execute().close() }
    }

    suspend fun <T> getJson(
        path: String,
        queryParams: Map<String, String> = emptyMap(),
        deserializer: DeserializationStrategy<T>,
        allowSlowColdStart: Boolean = false
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        val urlBuilder = "${ApiConfig.webBaseUrl}$path".toHttpUrl().newBuilder()
        queryParams.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .get()
            .withSession()
            .build()

        executeJson(request, deserializer, if (allowSlowColdStart) longReadClient else httpClient)
    }

    suspend fun <T> postJson(
        path: String,
        jsonBody: String = "{}",
        deserializer: DeserializationStrategy<T>
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${ApiConfig.webBaseUrl}$path")
            .post(jsonBody.toRequestBody(jsonMediaType))
            .withSession()
            .build()

        executeJson(request, deserializer, httpClient)
    }

    suspend fun <T> patchJson(
        path: String,
        jsonBody: String,
        deserializer: DeserializationStrategy<T>
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${ApiConfig.webBaseUrl}$path")
            .patch(jsonBody.toRequestBody(jsonMediaType))
            .withSession()
            .build()

        executeJson(request, deserializer, httpClient)
    }

    suspend fun <T> uploadMultipart(
        path: String,
        fileName: String,
        bytes: ByteArray,
        mimeType: String,
        extraFields: Map<String, String> = emptyMap(),
        deserializer: DeserializationStrategy<T>
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                name = "file",
                filename = fileName,
                body = bytes.toRequestBody(mimeType.toMediaType())
            )
            .apply {
                extraFields.forEach { (k, v) ->
                    if (v.isNotBlank()) addFormDataPart(k, v)
                }
            }
            .build()

        val request = Request.Builder()
            .url("${ApiConfig.webBaseUrl}$path")
            .post(multipart)
            .withSession()
            .build()

        executeJson(request, deserializer, longReadClient)
    }

    suspend fun pingService(name: String, url: String): ServiceHealth = withContext(Dispatchers.IO) {
        val start = System.nanoTime()
        val request = Request.Builder().url(url).get().build()
        try {
            pingClient.newCall(request).execute().use { response ->
                val elapsed = (System.nanoTime() - start) / 1_000_000L
                val healthy = response.isSuccessful
                ServiceHealth(
                    name = name,
                    url = url,
                    isHealthy = healthy,
                    latencyMs = elapsed,
                    detail = if (healthy) "Operational · ${elapsed} ms" else "HTTP ${response.code}"
                )
            }
        } catch (e: IOException) {
            val elapsed = (System.nanoTime() - start) / 1_000_000L
            ServiceHealth(
                name = name,
                url = url,
                isHealthy = false,
                latencyMs = elapsed,
                detail = if (e is SocketTimeoutException) "Waking up..." else "Unreachable"
            )
        }
    }

    private fun <T> executeJson(
        request: Request,
        deserializer: DeserializationStrategy<T>,
        client: OkHttpClient
    ): ApiResult<T> {
        return try {
            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                when (response.code) {
                    401 -> ApiResult.Unauthorized
                    in 200..299 -> {
                        val parsed = json.decodeFromString(deserializer, bodyString)
                        ApiResult.Success(parsed)
                    }
                    else -> {
                        val errMsg = runCatching {
                            json.parseToJsonElement(bodyString)
                                .let { el -> (el as? JsonObject)?.get("error") }
                                ?.let { (it as? JsonPrimitive)?.content }
                        }.getOrNull()
                        ApiResult.Error(errMsg ?: "Request failed (HTTP ${response.code})", response.code)
                    }
                }
            }
        } catch (e: IOException) {
            ApiResult.Error(formatNetworkError(e))
        } catch (e: Exception) {
            ApiResult.Error("Unexpected response format.")
        }
    }

    private fun formatNetworkError(e: IOException): String {
        val reason = e.message?.takeIf { it.isNotBlank() }?.take(120)
        return when (e) {
            is UnknownHostException -> "Cannot resolve GeneHub server. Check DNS or internet connection."
            is SSLHandshakeException, is SSLException ->
                "Secure connection to GeneHub failed${if (reason != null) " ($reason)" else "."}"
            is SocketTimeoutException -> "Connection to GeneHub timed out. Please try again."
            is ConnectException -> "Could not connect to GeneHub${if (reason != null) " ($reason)" else "."}"
            else -> "Network error (${e.javaClass.simpleName})${if (reason != null) ": $reason" else "."}"
        }
    }
}
