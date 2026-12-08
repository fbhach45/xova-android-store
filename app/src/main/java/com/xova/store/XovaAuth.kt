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
        val body = JSONObject()
            .put("phone", phone)
            .put("password", password)
            .put("data", JSONObject().put("full_name", fullName))
        sendAuthRequest(context, "signup", body, callback)
    }

    fun signIn(
        context: Context,
        phoneInput: String,
        password: String,
        callback: (Boolean, String) -> Unit
    ) {
        val phone = normalizePhone(phoneInput)
        val body = JSONObject()
            .put("phone", phone)
            .put("password", password)
        sendAuthRequest(context, "token?grant_type=password", body, callback)
    }

    private fun sendAuthRequest(
        context: Context,
        endpoint: String,
        payload: JSONObject,
        callback: (Boolean, String) -> Unit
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
                                .putString("customer_phone", user?.optString("phone").orEmpty())
                                .apply()
                        }
                        val message = if (accessToken.isBlank() && endpoint == "signup") {
                            "Registration submitted. If phone verification is enabled, verify the SMS code before login."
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
