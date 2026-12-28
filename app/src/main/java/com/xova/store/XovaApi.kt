package com.xova.store

import android.content.Context
import android.net.Uri
import java.util.UUID
import android.os.Handler
import android.os.Looper
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

data class XovaAppSettings(val logoUrl: String?, val bannerImageUrl: String?, val bannerImageUrls: List<String>, val bannerTitle: String, val bannerSubtitle: String, val bannerBadge: String, val categories: List<String> = listOf("Necklace", "Bracelet", "Earrings", "Ring"), val categoryImages: Map<String, String> = emptyMap())

data class XovaRemoteProduct(
    val id: String,
    val name: String,
    val category: String,
    val price: Int,
    val stock: Int,
    val imageUrl: String?,
    val description: String = "",
    val discountPercent: Int = 0,
    val collectionTags: List<String> = emptyList(),
    val imageUrls: List<String> = emptyList()
)


data class XovaAdminOrderItem(val name: String, val unitPrice: Int, val quantity: Int, val lineTotal: Int)

data class XovaAdminOrder(
    val id: String,
    val customerName: String,
    val phone: String,
    val address: String,
    val total: Int,
    val status: String,
    val deliveryCharge: Int = 0,
    val createdAt: String = "",
    val items: List<XovaAdminOrderItem> = emptyList()
)
data class XovaAdminCustomer(val id: String, val name: String, val phone: String)

object XovaApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val main = Handler(Looper.getMainLooper())
    private const val BASE = "https://lgncfjgqvztwzuytwsic.supabase.co"

    private fun request(context: Context, path: String): Request.Builder {
        val token = context.getSharedPreferences("xova_session", Context.MODE_PRIVATE)
            .getString("access_token", null)
        return Request.Builder().url("$BASE/$path")
            .addHeader("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            .addHeader("Authorization", "Bearer ${token ?: BuildConfig.SUPABASE_PUBLISHABLE_KEY}")
    }


    fun loadAppSettings(context: Context, callback: (XovaAppSettings) -> Unit) {
        val req = request(context, "rest/v1/app_settings?select=key,value").get().build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { main.post { callback(XovaAppSettings(null, null, emptyList(), "Elegance in Every Detail.", "Discover your signature style with our premium collection.", "UP TO 50% OFF")) } }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val values = mutableMapOf<String, String>()
                    val responseBody = it.body?.string().orEmpty()
                    if (it.isSuccessful) runCatching {
                        val arr = JSONArray(responseBody)
                        for (i in 0 until arr.length()) { val row = arr.getJSONObject(i); values[row.optString("key")] = row.optString("value") }
                    }
                    val settings = XovaAppSettings(
                        values["app_logo_url"], values["home_banner_image_url"],
                        listOf("home_banner_image_1_url", "home_banner_image_2_url", "home_banner_image_3_url").mapNotNull { key -> values[key]?.takeIf { value -> value.isNotBlank() } }.ifEmpty { listOfNotNull(values["home_banner_image_url"]?.takeIf { value -> value.isNotBlank() }) },
                        values["home_banner_title"]?.takeIf { v -> v.isNotBlank() } ?: "Elegance in Every Detail.",
                        values["home_banner_subtitle"]?.takeIf { v -> v.isNotBlank() } ?: "Discover your signature style with our premium collection.",
                        values["home_banner_badge"]?.takeIf { v -> v.isNotBlank() } ?: "UP TO 50% OFF",
                        runCatching { JSONArray(values["product_categories"] ?: "[]").let { arr -> (0 until arr.length()).map { i -> arr.optString(i).trim() }.filter { it.isNotBlank() }.distinct() } }.getOrDefault(emptyList()).ifEmpty { listOf("Necklace", "Bracelet", "Earrings", "Ring") },
                        runCatching { JSONObject(values["category_images"] ?: "{}").let { obj -> obj.keys().asSequence().mapNotNull { key -> obj.optString(key).takeIf { it.isNotBlank() }?.let { key to it } }.toMap() } }.getOrDefault(emptyMap())
                    )
                    main.post { callback(settings) }
                }
            }
        })
    }

    fun loadProducts(context: Context, callback: (List<XovaRemoteProduct>?, String?) -> Unit) {
        val req = Request.Builder().url("$BASE/rest/v1/products?select=id,name,category,price,stock,image_url,product_images,description,discount_percent,collection_tags&is_active=eq.true&order=created_at.desc&limit=100")
            .addHeader("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            .addHeader("Authorization", "Bearer " + (context.getSharedPreferences("xova_session", Context.MODE_PRIVATE).getString("access_token", BuildConfig.SUPABASE_PUBLISHABLE_KEY) ?: BuildConfig.SUPABASE_PUBLISHABLE_KEY))
            .get().build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                main.post { callback(null, "Could not load products. Check your internet connection.") }
            }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val body = it.body?.string().orEmpty()
                    if (!it.isSuccessful) {
                        main.post { callback(null, "Product loading failed (HTTP ${it.code}).") }
                        return
                    }
                    try {
                        val arr = JSONArray(body)
                        val products = (0 until arr.length()).map { i ->
                            val p = arr.getJSONObject(i)
                            XovaRemoteProduct(
                                id = p.getString("id"),
                                name = p.optString("name"),
                                category = p.optString("category", "Jewellery"),
                                price = p.optDouble("price", 0.0).toInt(),
                                stock = p.optInt("stock", 0),
                                imageUrl = p.optString("image_url").takeIf { url -> url.isNotBlank() && url != "null" },
                                imageUrls = p.optJSONArray("product_images")?.let { images -> (0 until images.length()).map { images.optString(it) }.filter { it.isNotBlank() } } ?: emptyList(),
                                description = p.optString("description"),
                                discountPercent = p.optInt("discount_percent", 0).coerceIn(0, 50),
                                collectionTags = p.optJSONArray("collection_tags")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } } ?: emptyList()
                            )
                        }
                        main.post { callback(products, null) }
                    } catch (_: Exception) {
                        main.post { callback(null, "Could not read product data from Supabase.") }
                    }
                }
            }
        })
    }

    fun loadAdminProducts(context: Context, callback: (List<XovaRemoteProduct>?, String?) -> Unit) {
        val req = request(context, "rest/v1/products?select=id,name,category,price,stock,image_url,product_images,description,discount_percent,collection_tags&order=created_at.desc").get().build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { main.post { callback(null, "Admin products could not be loaded.") } }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val body = it.body?.string().orEmpty()
                    if (!it.isSuccessful) { main.post { callback(null, "Admin product loading failed (HTTP ${it.code}).") }; return }
                    val rows = runCatching {
                        val arr = JSONArray(body)
                        (0 until arr.length()).map { i -> arr.getJSONObject(i).let { p ->
                            XovaRemoteProduct(
                                id = p.getString("id"), name = p.optString("name"),
                                category = p.optString("category", "Jewellery"),
                                price = p.optDouble("price", 0.0).toInt(), stock = p.optInt("stock", 0),
                                imageUrl = p.optString("image_url").takeIf { url -> url.isNotBlank() && url != "null" },
                                imageUrls = p.optJSONArray("product_images")?.let { images -> (0 until images.length()).map { images.optString(it) }.filter { it.isNotBlank() } } ?: emptyList(),
                                description = p.optString("description"),
                                discountPercent = p.optInt("discount_percent", 0).coerceIn(0, 50),
                                collectionTags = p.optJSONArray("collection_tags")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } } ?: emptyList()
                            )
                        } }
                    }.getOrNull()
                    main.post { callback(rows, if (rows == null) "Admin product data could not be read." else null) }
                }
            }
        })
    }

    fun isAdmin(context: Context, callback: (Boolean, String?) -> Unit) {
        val userId = context.getSharedPreferences("xova_session", Context.MODE_PRIVATE).getString("user_id", null)
        if (userId.isNullOrBlank()) {
            callback(false, "Please login first.")
            return
        }
        val req = request(context, "rest/v1/profiles?id=eq.$userId&select=role").get().build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                main.post { callback(false, "Could not verify admin access.") }
            }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val body = it.body?.string().orEmpty()
                    if (!it.isSuccessful) {
                        val detail = runCatching {
                            val json = JSONObject(body)
                            json.optString("message").ifBlank { json.optString("details") }
                        }.getOrDefault("")
                        val message = "Admin verification failed (HTTP ${it.code}). " +
                            detail.takeIf { value -> value.isNotBlank() } .orEmpty()
                        main.post { callback(false, message) }
                        return
                    }
                    val role = runCatching {
                        JSONArray(body).optJSONObject(0)?.optString("role")?.trim()?.lowercase()
                    }.getOrNull()
                    val admin = role == "admin"
                    val message = if (admin) null else
                        "এই অ্যাকাউন্টের Admin role পাওয়া যায়নি (role: ${role ?: "not found"}). Supabase profiles-এ এই login account-এর user ID-এর role admin করতে হবে।"
                    main.post { callback(admin, message) }
                }
            }
        })
    }

    fun placeCodOrder(
        context: Context,
        customerName: String,
        phone: String,
        address: String,
        quantities: Map<String, Int>,
        deliveryCharge: Int,
        callback: (Boolean, String) -> Unit
    ) {
        val items = JSONArray()
        quantities.forEach { (id, quantity) ->
            items.put(JSONObject().put("product_id", id).put("quantity", quantity))
        }
        val payload = JSONObject()
            .put("p_customer_name", customerName)
            .put("p_phone", phone)
            .put("p_address", address)
            .put("p_items", items)
            .put("p_delivery_charge", deliveryCharge)
        val req = request(context, "rest/v1/rpc/place_xova_order")
            .post(payload.toString().toRequestBody(jsonType)).build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                main.post { callback(false, "Order could not be sent. Check your internet connection.") }
            }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val body = it.body?.string().orEmpty()
                    val success = it.isSuccessful
                    val message = if (success) {
                        val orderId = runCatching { body.trim().removeSurrounding("\\\"") }.getOrDefault(body)
                        "Your COD order has been placed successfully. Order ID: $orderId"
                    } else {
                        val detail = runCatching {
                            val error = JSONObject(body)
                            listOf("message", "details", "hint", "code")
                                .map { key -> error.optString(key).takeIf { value -> value.isNotBlank() && value != "null" } }
                                .filterNotNull().joinToString(" — ")
                        }.getOrDefault("")
                        "Order failed (HTTP ${it.code}). " +
                            detail.ifBlank { body.take(300).ifBlank { "Please try again." } }
                    }
                    main.post { callback(success, message) }
                }
            }
        })
    }

    fun updateMyProfile(context: Context, fullName: String, callback: (Boolean, String) -> Unit) {
        val userId = context.getSharedPreferences("xova_session", Context.MODE_PRIVATE)
            .getString("user_id", null)
        if (userId.isNullOrBlank()) {
            callback(false, "Please login again.")
            return
        }
        val payload = JSONObject().put("full_name", fullName.trim())
        val req = request(context, "rest/v1/profiles?id=eq.$userId")
            .patch(payload.toString().toRequestBody(jsonType))
            .addHeader("Prefer", "return=minimal")
            .build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                main.post { callback(false, "Profile could not be updated. Check your internet connection.") }
            }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val ok = it.isSuccessful
                    main.post {
                        callback(ok, if (ok) "Profile updated successfully." else "Profile update failed (HTTP ${it.code}).")
                    }
                }
            }
        })
    }


    fun loadAdminOrders(context: Context, callback: (List<XovaAdminOrder>?, String?) -> Unit) {
        val req = request(context, "rest/v1/orders?select=id,customer_name,phone,address,total,status,delivery_charge,created_at,order_items(product_name,unit_price,quantity,line_total)&order=created_at.desc&limit=1000").get().build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { main.post { callback(null, "Orders could not be loaded.") } }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val body = it.body?.string().orEmpty()
                    if (!it.isSuccessful) { main.post { callback(null, "Order loading failed (HTTP ${it.code}).") }; return }
                    val rows = runCatching {
                        val arr = JSONArray(body)
                        (0 until arr.length()).map { i -> arr.getJSONObject(i).let { o ->
                            XovaAdminOrder(
                                id = o.optString("id"),
                                customerName = o.optString("customer_name"),
                                phone = o.optString("phone"),
                                address = o.optString("address"),
                                total = o.optDouble("total").toInt(),
                                status = o.optString("status", "Pending"),
                                deliveryCharge = o.optInt("delivery_charge", 0),
                                createdAt = o.optString("created_at"),
                                items = o.optJSONArray("order_items")?.let { itemArray ->
                                    (0 until itemArray.length()).map { index ->
                                        itemArray.getJSONObject(index).let { item ->
                                            XovaAdminOrderItem(
                                                name = item.optString("product_name"),
                                                unitPrice = item.optDouble("unit_price").toInt(),
                                                quantity = item.optInt("quantity"),
                                                lineTotal = item.optDouble("line_total").toInt()
                                            )
                                        }
                                    }
                                }.orEmpty()
                            )
                        } }
                    }.getOrNull()
                    main.post { callback(rows, if (rows == null) "Order data could not be read." else null) }
                }
            }
        })
    }

    fun loadAdminCustomers(context: Context, callback: (List<XovaAdminCustomer>?, String?) -> Unit) {
        val req = request(context, "rest/v1/profiles?select=id,full_name,phone&role=eq.customer&order=created_at.desc&limit=1000").get().build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { main.post { callback(null, "Customers could not be loaded.") } }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val body = it.body?.string().orEmpty()
                    if (!it.isSuccessful) { main.post { callback(null, "Customer loading failed (HTTP ${it.code}).") }; return }
                    val rows = runCatching {
                        val arr = JSONArray(body)
                        (0 until arr.length()).map { i -> arr.getJSONObject(i).let { o -> XovaAdminCustomer(o.optString("id"), o.optString("full_name"), o.optString("phone")) } }
                    }.getOrNull()
                    main.post { callback(rows, if (rows == null) "Customer data could not be read." else null) }
                }
            }
        })
    }

    fun uploadAdminImage(context: Context, uri: Uri, folder: String, callback: (Boolean, String) -> Unit) {
        try {
            val mime = context.contentResolver.getType(uri)?.lowercase()?.takeIf { it in setOf("image/jpeg", "image/png", "image/webp", "image/gif") } ?: throw IOException("শুধু JPG, PNG, WEBP বা GIF ছবি আপলোড করা যাবে।")
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IOException("Image file could not be opened")
            if (bytes.isEmpty() || bytes.size > 8 * 1024 * 1024) { callback(false, "ছবির সাইজ ৮ MB-এর মধ্যে হতে হবে।"); return }
            val extension = when (mime.lowercase()) { "image/png" -> "png"; "image/webp" -> "webp"; "image/gif" -> "gif"; else -> "jpg" }
            val safeFolder = folder.lowercase().filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            if (safeFolder.isBlank()) throw IOException("Invalid image folder")
            val path = "$safeFolder/${UUID.randomUUID()}.$extension"
            val req = request(context, "storage/v1/object/xova-product-images/$path")
                .addHeader("Content-Type", mime).put(bytes.toRequestBody(mime.toMediaType())).build()
            client.newCall(req).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) { main.post { callback(false, "ছবি upload হয়নি: ${e.message ?: "Internet connection problem"}") } }
                override fun onResponse(call: Call, response: Response) { response.use {
                    val body = it.body?.string().orEmpty()
                    val detail = runCatching { JSONObject(body).let { j -> listOf("message","error","statusCode").map { k -> j.optString(k) }.firstOrNull { v -> v.isNotBlank() && v != "null" }.orEmpty() } }.getOrDefault(body.take(240))
                    val ok = it.isSuccessful
                    val url = "$BASE/storage/v1/object/public/xova-product-images/$path"
                    main.post { callback(ok, if (ok) url else "ছবি upload ব্যর্থ (HTTP ${it.code}): ${detail.ifBlank { "Storage permission বা login session পরীক্ষা করতে হবে" }}") }
                } }
            })
        } catch (e: Exception) { callback(false, "ছবি পড়া যায়নি: ${e.message ?: "Unknown error"}") }
    }

    fun saveAdminProduct(context: Context, id: String?, name: String, category: String, price: Int, stock: Int, imageUrl: String, description: String, discountPercent: Int = 0, collectionTags: List<String> = emptyList(), imageUrls: List<String> = emptyList(), callback: (Boolean, String) -> Unit) {
        val tagArray = JSONArray()
        collectionTags.distinct().filter { it in listOf("Flash Sale", "Premium Collection", "Hot Sale", "New Arrivals", "Best Sellers", "Exclusive Combo") }.forEach { tagArray.put(it) }
        val payload = JSONObject().put("name", name.trim()).put("category", category.trim()).put("price", price).put("stock", stock).put("description", description.trim()).put("discount_percent", discountPercent.coerceIn(0, 50)).put("collection_tags", tagArray).put("is_active", true)
        if (imageUrl.isNotBlank()) payload.put("image_url", imageUrl.trim())
        val images = (imageUrls.ifEmpty { listOfNotNull(imageUrl.takeIf { it.isNotBlank() }) }).distinct().take(3)
        payload.put("product_images", JSONArray(images))
        val builder = if (id.isNullOrBlank()) request(context, "rest/v1/products").post(payload.toString().toRequestBody(jsonType))
            else request(context, "rest/v1/products?id=eq.$id").patch(payload.toString().toRequestBody(jsonType))
        val req = builder.addHeader("Prefer", "return=minimal").build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { main.post { callback(false, "Product save failed: ${e.message ?: "Internet connection problem"}") } }
            override fun onResponse(call: Call, response: Response) { response.use {
                val body = it.body?.string().orEmpty()
                val detail = runCatching { JSONObject(body).let { j -> j.optString("message").ifBlank { j.optString("details") }.ifBlank { j.optString("hint") } } }.getOrDefault(body.take(220))
                val ok = it.isSuccessful
                main.post { callback(ok, if (ok) "Product saved successfully." else "Product save failed (HTTP ${it.code}): ${detail.ifBlank { "Admin permission/RLS পরীক্ষা করতে হবে" }}") }
            } }
        })
    }

    fun saveAdminCategory(context: Context, category: String, callback: (Boolean, String) -> Unit) {
        val clean = category.trim().take(40)
        if (clean.isBlank()) { callback(false, "Category name লিখুন।"); return }
        loadAppSettings(context) { settings ->
            val merged = (settings.categories + clean).distinctBy { it.lowercase() }
            val payload = JSONArray().put(JSONObject().put("key", "product_categories").put("value", JSONArray(merged).toString()).put("updated_at", java.time.Instant.now().toString()))
            val req = request(context, "rest/v1/app_settings?on_conflict=key").post(payload.toString().toRequestBody(jsonType))
                .addHeader("Prefer", "resolution=merge-duplicates,return=minimal").build()
            client.newCall(req).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) { main.post { callback(false, "Category save failed: ${e.message ?: "Internet error"}") } }
                override fun onResponse(call: Call, response: Response) { response.use {
                    val body = it.body?.string().orEmpty()
                    val ok = it.isSuccessful
                    main.post { callback(ok, if (ok) "New category saved." else "Category save failed (HTTP ${it.code}): ${body.take(180)}") }
                } }
            })
        }
    }

    fun deleteAdminProduct(context: Context, id: String, callback: (Boolean, String) -> Unit) {
        val req = request(context, "rest/v1/products?id=eq.$id").delete().addHeader("Prefer", "return=minimal").build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { main.post { callback(false, "Product delete failed.") } }
            override fun onResponse(call: Call, response: Response) { response.use { val ok = it.isSuccessful; main.post { callback(ok, if (ok) "Product deleted." else "Delete failed (HTTP ${it.code}).") } } }
        })
    }

    fun updateAdminOrderStatus(context: Context, id: String, status: String, callback: (Boolean, String) -> Unit) {
        val payload = JSONObject().put("status", status)
        val req = request(context, "rest/v1/orders?id=eq.$id").patch(payload.toString().toRequestBody(jsonType))
            .addHeader("Prefer", "return=minimal").build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { main.post { callback(false, "Order update failed.") } }
            override fun onResponse(call: Call, response: Response) { response.use { val ok = it.isSuccessful; main.post { callback(ok, if (ok) "Order status updated." else "Order update failed (HTTP ${it.code}).") } } }
        })
    }

    fun saveAdminDiscount(context: Context, productId: String, discountPercent: Int, callback: (Boolean, String) -> Unit) {
        val payload = JSONObject().put("discount_percent", discountPercent.coerceIn(0, 50))
        val req = request(context, "rest/v1/products?id=eq.$productId").patch(payload.toString().toRequestBody(jsonType))
            .addHeader("Prefer", "return=minimal").build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { main.post { callback(false, "Offer update failed.") } }
            override fun onResponse(call: Call, response: Response) { response.use {
                val body = it.body?.string().orEmpty()
                val ok = it.isSuccessful
                main.post { callback(ok, if (ok) "Offer discount saved." else "Offer update failed (HTTP ${it.code}): ${body.take(180)}") }
            } }
        })
    }

    fun saveBranding(context: Context, logo: String, title: String, subtitle: String, badge: String, banners: List<String>, callback: (Boolean, String) -> Unit) {
        val rows = JSONArray()
        fun add(key: String, value: String) { rows.put(JSONObject().put("key", key).put("value", value).put("updated_at", java.time.Instant.now().toString())) }
        add("app_logo_url", logo); add("home_banner_title", title); add("home_banner_subtitle", subtitle); add("home_banner_badge", badge)
        for (index in 0 until 3) add("home_banner_image_${index + 1}_url", banners.getOrNull(index).orEmpty())
        add("home_banner_image_url", banners.firstOrNull().orEmpty())
        val req = request(context, "rest/v1/app_settings?on_conflict=key").post(rows.toString().toRequestBody(jsonType))
            .addHeader("Prefer", "resolution=merge-duplicates,return=minimal").build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { main.post { callback(false, "Branding could not be saved: ${e.message ?: "Internet connection problem"}") } }
            override fun onResponse(call: Call, response: Response) { response.use {
                val body = it.body?.string().orEmpty()
                val detail = runCatching { JSONObject(body).let { j -> j.optString("message").ifBlank { j.optString("details") }.ifBlank { j.optString("hint") } } }.getOrDefault(body.take(220))
                val ok = it.isSuccessful
                main.post { callback(ok, if (ok) "Logo ও ৩টি Banner setting সংরক্ষণ হয়েছে।" else "Branding save failed (HTTP ${it.code}): ${detail.ifBlank { "Admin permission/RLS পরীক্ষা করতে হবে" }}") }
            } }
        })
    }

    fun loadMyOrders(context: Context, callback: (List<String>?, String?) -> Unit) {
        val userId = context.getSharedPreferences("xova_session", Context.MODE_PRIVATE).getString("user_id", null)
        if (userId.isNullOrBlank()) {
            callback(null, "Please login to view your order history.")
            return
        }
        val req = request(context, "rest/v1/orders?select=id,total,status,created_at,delivery_charge,order_items(product_name,quantity,line_total)&user_id=eq.$userId&order=created_at.desc")
            .get().build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                main.post { callback(null, "Could not load your orders. Check your internet connection.") }
            }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val body = it.body?.string().orEmpty()
                    if (!it.isSuccessful) {
                        main.post { callback(null, "Order history could not be loaded (HTTP ${it.code}).") }
                        return
                    }
                    val rows = runCatching {
                        val arr = JSONArray(body)
                        (0 until arr.length()).map { i ->
                            val o = arr.getJSONObject(i)
                            val id = o.optString("id")
                            val shortId = id.take(8).uppercase()
                            val total = o.optDouble("total", 0.0).toInt()
                            val status = o.optString("status", "Pending")
                            val delivery = o.optInt("delivery_charge", 0)
                            val itemSummary = o.optJSONArray("order_items")?.let { itemArray ->
                                (0 until itemArray.length()).map { index ->
                                    itemArray.getJSONObject(index).let { item ->
                                        "${item.optString("product_name")} × ${item.optInt("quantity")}"
                                    }
                                }.joinToString(", ")
                            }.orEmpty()
                            "Order #$shortId • ৳$total (Delivery ৳$delivery) • $status" +
                                if (itemSummary.isNotBlank()) "\n$itemSummary" else ""
                        }
                    }.getOrElse {
                        main.post { callback(null, "Order history data could not be read.") }
                        return
                    }
                    main.post { callback(rows, null) }
                }
            }
        })
    }
}
