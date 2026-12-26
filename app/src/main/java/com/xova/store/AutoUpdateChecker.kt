package com.xova.store

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

private const val XOVA_UPDATE_MANIFEST =
    "https://raw.githubusercontent.com/fbhach45/xova-android-store/main/app-update.json"

private data class XovaRemoteUpdate(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String
)

@Composable
fun AutoUpdateChecker() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<XovaRemoteUpdate?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var readyApk by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            val latest = withContext(Dispatchers.IO) { fetchXovaUpdate() }
            if (latest != null && latest.versionCode > BuildConfig.VERSION_CODE) {
                update = latest
            }
            delay(TimeUnit.HOURS.toMillis(6))
        }
    }

    fun openInstaller(apk: File) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(settingsIntent)
                status = "XOVA-এর জন্য Allow from this source চালু করে ফিরে এসে Install চাপুন।"
                return
            }
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apk
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            status = "Android-এর Install screen খুলেছে। Update সম্পন্ন করতে Install চাপুন।"
        } catch (error: Exception) {
            status = "ইনস্টল চালু করা যায়নি: ${error.localizedMessage ?: "আবার চেষ্টা করুন"}"
        }
    }

    val latest = update
    if (latest != null) {
        AlertDialog(
            onDismissRequest = { if (!downloading) { update = null; status = ""; readyApk = null } },
            title = { Text("XOVA-এর নতুন আপডেট") },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text("নতুন ভার্সন ${latest.versionName} পাওয়া গেছে।")
                    if (latest.releaseNotes.isNotBlank()) Text(latest.releaseNotes)
                    if (status.isNotBlank()) Text(status)
                }
            },
            confirmButton = {
                Button(
                    enabled = !downloading,
                    onClick = {
                        val existingApk = readyApk
                        if (existingApk != null && existingApk.exists()) {
                            openInstaller(existingApk)
                        } else {
                            downloading = true
                            status = "নতুন APK ডাউনলোড হচ্ছে..."
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    downloadAndValidateXovaApk(context, latest)
                                }
                                downloading = false
                                if (result.isSuccess) {
                                    readyApk = result.getOrNull()
                                    status = "ডাউনলোড সম্পন্ন। এখন Install চাপুন।"
                                } else {
                                    status = result.exceptionOrNull()?.message ?: "ডাউনলোড ব্যর্থ হয়েছে। আবার চেষ্টা করুন।"
                                }
                            }
                        }
                    }
                ) {
                    Text(when {
                        downloading -> "ডাউনলোড হচ্ছে..."
                        readyApk != null -> "Install করুন"
                        else -> "এখন Update করুন"
                    })
                }
            },
            dismissButton = {
                OutlinedButton(
                    enabled = !downloading,
                    onClick = { update = null; status = ""; readyApk = null }
                ) { Text("পরে") }
            }
        )
    }
}

private fun fetchXovaUpdate(): XovaRemoteUpdate? {
    return try {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder()
            .url(XOVA_UPDATE_MANIFEST)
            .header("Cache-Control", "no-cache")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val json = JSONObject(response.body?.string().orEmpty())
            XovaRemoteUpdate(
                versionCode = json.optInt("versionCode", 0),
                versionName = json.optString("versionName"),
                apkUrl = json.optString("apkUrl"),
                releaseNotes = json.optString("releaseNotes")
            ).takeIf { it.versionCode > 0 && it.apkUrl.startsWith("https://") }
        }
    } catch (_: Exception) {
        null
    }
}

@Suppress("DEPRECATION")
private fun downloadAndValidateXovaApk(context: Context, update: XovaRemoteUpdate): Result<File> {
    return runCatching {
        val client = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder().url(update.apkUrl).build()
        val apkFile = File(context.cacheDir, "xova-update-${update.versionCode}.apk")
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "APK ডাউনলোড করা যায়নি (HTTP ${response.code})।" }
            val body = response.body ?: error("APK ফাইল খালি পাওয়া গেছে।")
            body.byteStream().use { input ->
                apkFile.outputStream().use { output -> input.copyTo(output) }
            }
        }
        check(apkFile.length() > 1_000_000L) { "ডাউনলোড করা APK অসম্পূর্ণ। আবার চেষ্টা করুন।" }
        val packageInfo = context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            ?: error("ডাউনলোড করা APK যাচাই করা যায়নি।")
        check(packageInfo.packageName == context.packageName) { "এই APK XOVA অ্যাপের নয়।" }
        check(packageInfo.versionCode == update.versionCode) { "APK ভার্সন ম্যানিফেস্টের সঙ্গে মিলছে না।" }
        check(packageInfo.versionCode > BuildConfig.VERSION_CODE) { "এই আপডেটটি বর্তমান ভার্সনের চেয়ে নতুন নয়।" }
        apkFile
    }
}
