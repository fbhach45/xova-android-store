package com.xova.store

import android.content.Context
import android.os.Handler
import android.os.Looper
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException

object XovaAuth {
    private val client = OkHttpClient()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val mainHandler = Handler(Looper.getMainLooper())

    // Internally map the mobile number to a deterministic email for Supabase
    // Email/Password auth. Customers still enter only their phone and password.
    private fun loginEmail(normalizedPhone: String): String {
        val digits = normalizedPhone.filter { it.isDigit() }
        return "p$digits@customers.xova.app"
    }

    fun normalizePhone(input: String): String {
        val digits = input.filter { it.isDigit() }
        return when {
            digits.startsWith("01") && digits.length == 11 -> "+88$digits"
            digits.startsWith("8801") && digits.length == 13 -> "+$digits"
            input.trim().startsWith("+") -> "+$digits"
            else -> input.trim()
        }
    }

    fun signUp(
        context: Context,
        fullName: String,
        phoneInput: String,
        password: String,
        callback: (Boolean, String) -> Unit
    ) {
        val phone = normalizePhone(phoneInput)
        // Remove only any previous authentication tokens before a new registration.
        // Keep local wishlist and other customer preferences intact.
        context.getSharedPreferences("xova_session", Context.MODE_PRIVATE).edit()
            .remove("access_token")
            .remove("refresh_token")
            .remove("user_id")
            .remove("customer_name")
            .remove("customer_phone")
            .apply()
        val body = JSONObject()
            .put("email", loginEmail(phone))
            .put("password", password)
            .put("data", JSONObject().put("full_name", fullName).put("phone", phone))
        sendAuthRequest(context, "signup", body, callback, phone)
    }

    fun signIn(
        context: Context,
        phoneInput: String,
        password: String,
        callback: (Boolean, String) -> Unit
    ) {
        val phone = normalizePhone(phoneInput)
        val body = JSONObject()
            .put("email", loginEmail(phone))
            .put("password", password)
        sendAuthRequest(context, "token?grant_type=password", body, callback, phone)
    }

    // Restore the persisted Supabase session when the app is opened again.
    // Refreshing rotates the refresh token and prevents repeated manual login.
    fun restoreSession(context: Context, callback: (Boolean) -> Unit) {
        val prefs = context.getSharedPreferences("xova_session", Context.MODE_PRIVATE)
        val refreshToken = prefs.getString("refresh_token", null)
        if (refreshToken.isNullOrBlank()) {
            mainHandler.post { callback(false) }
            return
        }
        val payload = JSONObject().put("refresh_token", refreshToken)
        val request = Request.Builder()
            .url("${BuildConfig.SUPABASE_URL}/auth/v1/token?grant_type=refresh_token")
            .addHeader("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonType))
            .build()
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                mainHandler.post { callback(false) }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val result = runCatching { JSONObject(it.body?.string().orEmpty()) }.getOrNull()
                    val accessToken = result?.optString("access_token").orEmpty()
                    val nextRefreshToken = result?.optString("refresh_token").orEmpty()
                    if (it.isSuccessful && accessToken.isNotBlank() && nextRefreshToken.isNotBlank()) {
                        val user = result?.optJSONObject("user")
                        val metadata = user?.optJSONObject("user_metadata")
                        val editor = prefs.edit()
                            .putString("access_token", accessToken)
                            .putString("refresh_token", nextRefreshToken)
                        user?.optString("id")?.takeIf { id -> id.isNotBlank() && id != "null" }?.let { id -> editor.putString("user_id", id) }
                        metadata?.optString("full_name")?.takeIf { name -> name.isNotBlank() && name != "null" }?.let { name -> editor.putString("customer_name", name) }
                        metadata?.optString("phone")?.takeIf { phone -> phone.isNotBlank() && phone != "null" }?.let { phone -> editor.putString("customer_phone", phone) }
                        editor.apply()
                        mainHandler.post { callback(true) }
                    } else {
                        // An expired/revoked refresh token must not leave a broken login state.
                        prefs.edit().clear().apply()
                        mainHandler.post { callback(false) }
                    }
                }
            }
        })
    }

    private fun sendAuthRequest(
        context: Context,
        endpoint: String,
        payload: JSONObject,
        callback: (Boolean, String) -> Unit,
        customerPhone: String
    ) {
        val request = Request.Builder()
            .url("${BuildConfig.SUPABASE_URL}/auth/v1/$endpoint")
            .addHeader("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonType))
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                mainHandler.post {
                    callback(false, "Internet connection problem. Please try again.")
                }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val responseText = it.body?.string().orEmpty()
                    val result = runCatching { JSONObject(responseText) }.getOrNull()
                    if (it.isSuccessful) {
                        val accessToken = result?.optString("access_token").orEmpty()
                        if (accessToken.isNotBlank()) {
                            val user = result?.optJSONObject("user")
                            val metadata = user?.optJSONObject("user_metadata")
                            context.getSharedPreferences("xova_session", Context.MODE_PRIVATE)
                                .edit()
                                .putString("access_token", accessToken)
                                .putString("refresh_token", result?.optString("refresh_token"))
                                .putString("user_id", user?.optString("id"))
                                .putString("customer_name", metadata?.optString("full_name").orEmpty())
                                .putString("customer_phone", metadata?.optString("phone").orEmpty().ifBlank { customerPhone })
                                .apply()
                        }
                        val message = if (endpoint == "signup") {
                            if (accessToken.isBlank()) "Account created. Please login with your mobile number and password."
                            else "XOVA account created successfully."
                        } else {
                            "Welcome to XOVA! Login successful."
                        }
                        mainHandler.post { callback(true, message) }
                    } else {
                        val error = result?.optString("msg")
                            ?.takeIf { message -> message.isNotBlank() }
                            ?: result?.optString("message")?.takeIf { message -> message.isNotBlank() }
                            ?: "Request failed. Please check your phone number and password."
                        mainHandler.post { callback(false, error) }
                    }
                }
            }
        })
    }
}
