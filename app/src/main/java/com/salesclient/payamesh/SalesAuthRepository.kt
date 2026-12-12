package com.salesclient.payamesh

import android.content.Context
import java.io.File
import java.io.InterruptedIOException
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.json.JSONArray
import org.json.JSONTokener

data class SalesUser(
    val id: Int,
    val username: String,
    val displayName: String,
    val branchId: Int?,
)

data class OrdersPageResult(val orders: List<JSONObject>, val nextBeforeId: Int?)
data class ReorderResult(val added: Int, val skipped: Int)

class SalesSessionExpiredException : Exception("نشست شما در سرور منقضی شده است. لطفاً دوباره وارد شوید؛ سبد خرید حفظ شده است.")

class SalesSessionCookieJar(context: Context) : CookieJar {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.firstOrNull { it.name == SESSION_COOKIE }?.let { cookie ->
            preferences.edit().putString(COOKIE_VALUE, cookie.value).apply()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val value = preferences.getString(COOKIE_VALUE, null)?.takeIf { it.isNotBlank() }
            ?: return emptyList()
        return listOf(
            Cookie.Builder()
                .name(SESSION_COOKIE)
                .value(value)
                .hostOnlyDomain(url.host)
                .path("/")
                .build(),
        )
    }

    fun clear() {
        preferences.edit().remove(COOKIE_VALUE).apply()
    }

    companion object {
        private const val PREFERENCES = "sales_session"
        private const val COOKIE_VALUE = "cookie_value"
        private const val SESSION_COOKIE = "STARTECHSALESSESSID"
    }
}

class SalesAuthRepository(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = context.applicationContext.getSharedPreferences("sales_session", Context.MODE_PRIVATE)
    private val cookieJar = SalesSessionCookieJar(appContext)
    private val deviceTokenStore = SalesDeviceTokenStore(appContext)
    private val client = OkHttpClient.Builder().cookieJar(cookieJar).build()
    private val orderClient = client.newBuilder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val baseUrl = BuildConfig.CMS_BASE_URL.trimEnd('/')
    private val cacheDirectory = File(appContext.filesDir, "sales_cache")
    private val imageDirectory = File(cacheDirectory, "images")
    private val database = SalesLocalDatabase(appContext)

    private val initialDataEndpoints = linkedMapOf(
        "categories" to "/api/categories.php",
        "factories" to "/api/factories.php",
        "car_models" to "/api/car-models.php?all=1",
        "products" to "/api/products.php?catalog=1",
        "product_series" to "/api/product-series-catalog.php",
        "orders" to "/api/sales-orders.php",
        "cheques" to "/api/sales-cheques.php",
        "festivals" to "/api/sales-festival.php",
        "flash_deals" to "/api/sales-flash-deals.php",
        "messages" to "/api/sales-direct-messages.php?timeline=1",
    )

    fun cachedUser(): SalesUser? {
        if (preferences.getString("cookie_value", null).isNullOrBlank() && deviceTokenStore.read() == null) return null
        val saved = preferences.getString("cached_user", null) ?: return null
        return runCatching { parseUser(JSONObject(saved)) }.getOrNull()
    }

    fun hasInitialDataCache(): Boolean = cachedUser()?.let {
        database.isComplete(it.id) && database.response("product_series") != null
    } ?: false

    fun cachedRecords(collection: String): List<JSONObject> = database.records(collection)

    fun cachedResponse(collection: String): JSONObject? = database.response(collection)

    suspend fun refreshCheques(): Result<List<JSONObject>> = request<JSONObject>(
        "GET",
        "/api/sales-cheques.php",
    ).map { response ->
        val cheques = response.optJSONArray("cheques")
            ?: throw Exception("اطلاعات چک‌ها از سرور دریافت نشد")
        database.saveCollection("cheques", response, "cheques")
        (0 until cheques.length()).mapNotNull { cheques.optJSONObject(it) }
    }

    suspend fun loadOrdersPage(beforeId: Int? = null, search: String = ""): Result<OrdersPageResult> = request<JSONObject>(
        "GET", "/api/sales-orders.php?limit=30"
            + (beforeId?.let { "&before_id=$it" } ?: "")
            + (search.trim().takeIf { it.isNotEmpty() }?.let { "&q=${URLEncoder.encode(it, "UTF-8")}" } ?: ""),
        forOrder = true,
    ).map { response ->
        database.mergeCollection("orders", response, "orders")
        val array = response.optJSONArray("orders") ?: JSONArray()
        OrdersPageResult(
            orders = (0 until array.length()).mapNotNull { array.optJSONObject(it) },
            nextBeforeId = if (response.optBoolean("has_more")) response.optInt("next_before_id", 0).takeIf { it > 0 } else null,
        )
    }

    suspend fun orderDetails(orderId: Int): Result<JSONObject> = request<JSONObject>(
        "GET", "/api/sales-orders.php?id=$orderId", forOrder = true,
    ).map { it.getJSONObject("order") }

    suspend fun orderMessages(orderId: Int): Result<List<JSONObject>> = request<JSONObject>(
        "GET", "/api/sales-order-messages.php?order_id=$orderId", forOrder = true,
    ).map { response ->
        val messages = response.optJSONArray("messages") ?: JSONArray()
        (0 until messages.length()).mapNotNull { messages.optJSONObject(it) }
    }

    suspend fun sendOrderMessage(orderId: Int, message: String): Result<JSONObject> = request<JSONObject>(
        "POST", "/api/sales-order-messages.php",
        JSONObject().put("order_id", orderId).put("body", message).toString().toRequestBody(jsonMediaType),
        forOrder = true,
    ).map { it.getJSONObject("message") }

    fun addOrderItemsToCart(order: JSONObject): ReorderResult {
        val available = database.records("products").associateBy { it.optInt("id") }
        val items = order.optJSONArray("items") ?: return ReorderResult(0, 0)
        var added = 0
        var skipped = 0
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val productId = item.optInt("product_id", 0)
            if (productId <= 0 || available[productId]?.optBoolean("orderable", true) != true) {
                skipped++
                continue
            }
            val current = database.cartQuantity(productId.toString())
            val requested = item.optInt("quantity", 0).coerceAtLeast(0)
            val next = (current + requested).coerceAtMost(99)
            if (next > current) {
                database.setCartQuantity(productId.toString(), next)
                added += next - current
            }
            if (next - current < requested) skipped++
        }
        return ReorderResult(added, skipped)
    }

    fun cachedImage(url: String): File? {
        val origin = baseUrl.substringBefore("/test2", baseUrl)
        val candidates = listOf(
            url,
            if (url.startsWith("/test2/")) "$origin$url" else "$baseUrl$url",
            if (url.startsWith("/")) "$baseUrl$url" else "$baseUrl/$url",
        ).distinct()
        return candidates.asSequence().mapNotNull { database.imageFileName(it)?.let { name -> File(imageDirectory, name) } }
            .firstOrNull { it.isFile }
    }

    fun cartCount(): Int = database.cartTotalQuantity()

    fun cartItems(): List<Pair<JSONObject?, Int>> = database.cartItems()

    fun clearCart() {
        database.clearCart()
        preferences.edit().remove("pending_order_items").remove("pending_order_uuid").apply()
    }

    fun cartQuantity(productId: String): Int = database.cartQuantity(productId)

    fun setCartQuantity(productId: String, quantity: Int) = database.setCartQuantity(productId, quantity)

    fun addToCart(productId: String) = database.addToCart(productId)

    fun invalidateSession() {
        cookieJar.clear()
        deviceTokenStore.clear()
        preferences.edit().remove("cached_user").apply()
    }

    suspend fun submitCartOrder(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val expectedUserId = cachedUser()?.id ?: throw SalesSessionExpiredException()
            val liveUser = restoreSession(forOrder = true).getOrThrow() ?: throw SalesSessionExpiredException()
            if (liveUser.id != expectedUserId) throw SalesSessionExpiredException()
            val items = database.cartItems()
            if (items.isEmpty()) throw Exception("سبد خرید خالی است")
            val cachedProducts = database.records("products").associateBy { it.optInt("id") }
            val cachedSeries = database.records("product_series").associateBy { it.optInt("id") }
            val payloadItems = JSONArray()
            items.sortedBy { it.first?.optString("id") }.forEach { (product, quantity) ->
                val id = product?.optInt("id", 0) ?: 0
                val name = product?.optString("name").orEmpty()
                val catalogItem = when {
                    id > 0 -> cachedProducts[id]
                    id < 0 -> cachedSeries[-id]
                    else -> null
                }
                if (catalogItem == null || name.isBlank() || name == "محصول موجود نیست") {
                    throw Exception("یکی از محصولات سبد خرید دیگر در فهرست موجود نیست")
                }
                if (!catalogItem.optBoolean("orderable", false)) {
                    throw Exception("یکی از محصولات سبد خرید در حال حاضر قابل سفارش نیست")
                }
                payloadItems.put(JSONObject().put("id", id).put("name", name).put("quantity", quantity))
            }
            val snapshot = payloadItems.toString()
            val pendingSnapshot = preferences.getString("pending_order_items", null)
            val uuid = if (snapshot == pendingSnapshot) {
                preferences.getString("pending_order_uuid", null) ?: UUID.randomUUID().toString()
            } else UUID.randomUUID().toString()
            preferences.edit().putString("pending_order_items", snapshot).putString("pending_order_uuid", uuid).commit()

            val body = JSONObject().put("items", payloadItems).put("client_order_uuid", uuid)
                .toString().toRequestBody(jsonMediaType)
            val response = request<JSONObject>("POST", "/api/sales-orders.php", body, forOrder = true).getOrThrow()
            if (!response.optBoolean("ok")) throw Exception(response.optString("error").ifBlank { "ثبت سفارش ناموفق بود" })
            val order = response.optJSONObject("order") ?: throw Exception("اطلاعات سفارش از سرور دریافت نشد")
            val publicCode = order.optString("public_code").takeIf { it.startsWith("ST-") }
                ?: throw Exception("شناسه سفارش از سرور دریافت نشد")
            clearCart()
            request<JSONObject>("GET", "/api/sales-orders.php").getOrNull()?.let {
                database.mergeCollection("orders", it, "orders")
            }
            publicCode
        }
    }

    suspend fun restoreSession(forOrder: Boolean = false): Result<SalesUser?> {
        val result = request<JSONObject>("GET", "/api/sales-auth-me.php", forOrder = forOrder)
        if (result.isFailure) return Result.failure(result.exceptionOrNull()!!)
        val json = result.getOrThrow()
        if (!json.optBoolean("authenticated")) return refreshDeviceSession()
        val user = runCatching { parseUser(json).also { cacheUser(json) } }
            .getOrElse { return Result.failure(it) }
        if (deviceTokenStore.read() == null) issueDeviceToken()
        return Result.success(user)
    }

    private suspend fun issueDeviceToken(force: Boolean = false) {
        val previous = deviceTokenStore.read()
        if (!force && previous != null) return
        val body = JSONObject().put("action", "issue")
            .put("replace_token", previous ?: "").toString().toRequestBody(jsonMediaType)
        val issued = request<JSONObject>("POST", "/api/sales-auth-device.php", body).getOrNull()
            ?.optString("device_token").orEmpty()
        if (!deviceTokenStore.save(issued) && force) deviceTokenStore.clear()
    }

    private suspend fun refreshDeviceSession(): Result<SalesUser?> {
        val token = deviceTokenStore.read() ?: return Result.success(null)
        val expectedUserId = cachedUser()?.id
        val body = JSONObject().put("action", "refresh")
            .put("device_token", token).toString().toRequestBody(jsonMediaType)
        return request<JSONObject>("POST", "/api/sales-auth-device.php", body).mapCatching { json ->
            if (!json.optBoolean("authenticated")) {
                deviceTokenStore.clear()
                null
            } else parseUser(json).also { user ->
                if (expectedUserId != null && user.id != expectedUserId) {
                    invalidateSession()
                    throw SalesSessionExpiredException()
                }
                cacheUser(json)
            }
        }
    }

    suspend fun login(username: String, password: String): Result<SalesUser> = withContext(Dispatchers.IO) {
        if (username.trim().isEmpty() || password.isEmpty()) {
            return@withContext Result.failure(Exception("نام کاربری و رمز عبور الزامی است"))
        }
        val body = JSONObject()
            .put("username", username.trim())
            .put("password", password)
            .toString()
            .toRequestBody(jsonMediaType)
        val result = request<JSONObject>("POST", "/api/sales-auth-login.php", body).map { json ->
            parseUser(json).also { cacheUser(json) }
        }
        if (result.isSuccess) issueDeviceToken(force = true)
        result
    }

    suspend fun logout() {
        try {
            deviceTokenStore.read()?.let { token ->
                val body = JSONObject().put("action", "revoke").put("device_token", token)
                    .toString().toRequestBody(jsonMediaType)
                request<JSONObject>("POST", "/api/sales-auth-device.php", body)
            }
            request<JSONObject>("POST", "/api/sales-auth-logout.php")
        } finally {
            cookieJar.clear()
            deviceTokenStore.clear()
            preferences.edit().remove("cached_user").remove("pending_order_items").remove("pending_order_uuid").apply()
            database.clearAll()
            cacheDirectory.deleteRecursively()
        }
    }

    /** Downloads the first-login catalog and the authenticated sales data into private app storage. */
    suspend fun syncInitialData(
        onProgress: suspend (completed: Int, total: Int, message: String) -> Unit = { _, _, _ -> },
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val userId = cachedUser()?.id ?: throw Exception("کاربر وارد حساب نشده است")
            if (database.isComplete(userId) && database.response("product_series") != null) {
                return@runCatching 0
            }

            cacheDirectory.mkdirs()
            imageDirectory.mkdirs()

            val imageUrls = linkedSetOf<String>()
            var downloadedPayloads = 0
            val arrayKeys = mapOf(
                "categories" to "items", "factories" to "items", "car_models" to "items",
                "products" to "items", "product_series" to "items",
                "orders" to "orders", "cheques" to "cheques",
                "festivals" to "festivals", "flash_deals" to "offers", "messages" to "messages",
            )
            initialDataEndpoints.forEach { (name, path) ->
                val json = fetchJson(path)
                database.saveCollection(name, json, arrayKeys.getValue(name))
                collectImageUrls(json, imageUrls)
                downloadedPayloads++
                onProgress(downloadedPayloads, initialDataEndpoints.size * 2, "دریافت $name")
            }

            var downloadedImages = 0
            imageUrls.forEachIndexed { index, imageUrl ->
                downloadImage(imageUrl)?.let { localName ->
                    database.saveImage(imageUrl, localName)
                    downloadedImages++
                }
                onProgress(
                    initialDataEndpoints.size + if (imageUrls.isEmpty()) initialDataEndpoints.size
                        else (index + 1) * initialDataEndpoints.size / imageUrls.size,
                    initialDataEndpoints.size * 2,
                    "دریافت تصاویر",
                )
            }
            database.markComplete(userId)
            onProgress(1, 1, "بارگذاری کامل شد")
            downloadedPayloads + downloadedImages
        }
    }

    private fun cacheUser(json: JSONObject) {
        preferences.edit().putString("cached_user", json.toString()).apply()
    }

    private fun fetchJson(path: String): JSONObject {
        val request = Request.Builder()
            .url("$baseUrl$path")
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty().removePrefix("\uFEFF")
            val contentType = response.header("Content-Type")?.substringBefore(';') ?: "unknown"
            val json = try {
                parseJsonObject(body, "پاسخ سرور")
            } catch (_: Exception) {
                throw Exception("پاسخ سرور JSON نیست (HTTP ${response.code}, $contentType)")
            }
            if (!response.isSuccessful) {
                throw Exception(json.optString("error").ifBlank { "دریافت اطلاعات با خطا مواجه شد (HTTP ${response.code})" })
            }
            return json
        }
    }

    private fun collectImageUrls(value: Any?, output: MutableSet<String>, key: String = "") {
        when (value) {
            is JSONObject -> {
                val keys = value.keys()
                while (keys.hasNext()) {
                    val childKey = keys.next()
                    collectImageUrls(value.opt(childKey), output, childKey)
                }
            }
            is JSONArray -> {
                for (index in 0 until value.length()) collectImageUrls(value.opt(index), output, key)
            }
            is String -> {
                val text = value.trim()
                if (text.isNotBlank() && looksLikeImage(key, text)) resolveImageUrl(text)?.let(output::add)
            }
        }
    }

    private fun looksLikeImage(key: String, value: String): Boolean {
        val lowerKey = key.lowercase()
        val lowerValue = value.lowercase().substringBefore('?')
        return lowerKey.contains("image") || lowerKey.contains("thumbnail") ||
            lowerKey.contains("logo") || lowerKey.contains("cover") || lowerKey.contains("banner") ||
            lowerKey.contains("photo") || lowerKey.contains("avatar") ||
            lowerValue.endsWith(".jpg") || lowerValue.endsWith(".jpeg") ||
            lowerValue.endsWith(".png") || lowerValue.endsWith(".webp") || lowerValue.endsWith(".gif")
    }

    private fun resolveImageUrl(raw: String): String? {
        if (raw.startsWith("data:") || raw.startsWith("#")) return null
        if (raw.startsWith("http://") || raw.startsWith("https://")) return raw
        val origin = baseUrl.substringBefore("/test2", baseUrl)
        return if (raw.startsWith("/test2/")) "$origin$raw"
        else if (raw.startsWith("/")) "$baseUrl$raw"
        else "$baseUrl/$raw"
    }

    private fun downloadImage(url: String): String? {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val extension = url.substringBefore('?').substringAfterLast('.', "bin")
            .lowercase().takeIf { it.matches(Regex("[a-z0-9]{1,5}")) } ?: "bin"
        val fileName = "$digest.$extension"
        val destination = File(imageDirectory, fileName)
        if (destination.exists() && destination.length() > 0) return fileName

        val request = Request.Builder().url(url).header("Accept", "image/*").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val bytes = response.body?.bytes() ?: return null
            if (bytes.isEmpty()) return null
            destination.writeBytes(bytes)
        }
        return fileName
    }

    private suspend fun <T> request(
        method: String,
        path: String,
        body: okhttp3.RequestBody? = null,
        forOrder: Boolean = false,
        retryAfterRefresh: Boolean = true,
    ): Result<T> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("$baseUrl$path")
                .method(method, body)
                .header("Accept", "application/json")
                .build()
            (if (forOrder) orderClient else client).newCall(request).execute().use { response ->
                if (response.code == 401 && path != "/api/sales-auth-login.php"
                    && path != "/api/sales-auth-device.php") {
                    if (!retryAfterRefresh) throw SalesSessionExpiredException()
                    val restored = refreshDeviceSession()
                    if (restored.isFailure) throw restored.exceptionOrNull()!!
                    if (restored.getOrNull() == null) throw SalesSessionExpiredException()
                    return@runCatching request<T>(method, path, body, forOrder, retryAfterRefresh = false).getOrThrow()
                }
                val responseBody = response.body?.string().orEmpty()
                val responseType = response.header("Content-Type")?.substringBefore(';') ?: "unknown"
                val json = try {
                    parseJsonObject(responseBody.removePrefix("\uFEFF"), "پاسخ سرور")
                } catch (_: Exception) {
                    throw Exception("پاسخ سرور JSON نیست (HTTP ${response.code}, $responseType)")
                }
                if (!response.isSuccessful) {
                    throw Exception(json.optString("error").ifBlank { "ارتباط با سرور برقرار نشد" })
                }
                @Suppress("UNCHECKED_CAST")
                json as T
            }
        }.recoverCatching { error ->
            if (error is SalesSessionExpiredException) throw error
            if (forOrder && error is InterruptedIOException) {
                throw Exception("زمان پاسخ سرور به پایان رسید. اتصال اینترنت را بررسی کنید و دوباره ارسال سفارش را بزنید؛ اگر سفارش ثبت شده باشد، ارسال دوباره سفارش تکراری ایجاد نمی‌کند.")
            }
            throw Exception(error.message ?: "ارتباط با سرور برقرار نشد")
        }
    }

    private fun parseUser(json: JSONObject): SalesUser {
        val user = parseJsonObject(json.opt("user"), "اطلاعات کاربر")
        return SalesUser(
            id = user.optInt("id"),
            username = user.optString("username"),
            displayName = user.optString("display_name"),
            branchId = if (user.has("branch_id") && !user.isNull("branch_id")) user.optInt("branch_id") else null,
        )
    }

    private fun parseJsonObject(value: Any?, label: String): JSONObject {
        var current = value
        repeat(3) {
            when (current) {
                is JSONObject -> return current as JSONObject
                is String -> {
                    val text = (current as String).trim()
                    if (!text.startsWith("{") && !text.startsWith("\"")) {
                        throw Exception("$label به صورت JSON معتبر دریافت نشد")
                    }
                    current = try {
                        JSONTokener(text).nextValue()
                    } catch (_: Exception) {
                        throw Exception("$label به صورت JSON معتبر دریافت نشد")
                    }
                }
                else -> throw Exception("$label در پاسخ سرور موجود نیست")
            }
        }
        throw Exception("$label به صورت شیء JSON دریافت نشد")
    }
}
