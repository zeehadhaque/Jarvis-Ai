package com.jarvis.assistant.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.jarvis.assistant.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class UpdateUiState(
    val isChecking: Boolean = false,
    val isUpdateAvailable: Boolean = false,
    val latestReleaseTitle: String = "",
    val downloadUrl: String = "",
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val statusMessage: String = ""
)

class AppUpdateManager(context: Context) {
    private val appContext = context.applicationContext
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    suspend fun checkForUpdates(silent: Boolean = true) = withContext(Dispatchers.IO) {
        if (_state.value.isChecking || _state.value.isDownloading) return@withContext

        _state.update {
            it.copy(
                isChecking = true,
                statusMessage = if (silent) it.statusMessage else "নতুন আপডেট খোঁজা হচ্ছে..."
            )
        }

        try {
            val request = Request.Builder()
                .url("https://api.github.com/repos/zeehadhaque/Jarvis-Ai/releases/tags/v0.1.0-debug")
                .header("Accept", "application/vnd.github+json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    _state.update {
                        it.copy(
                            isChecking = false,
                            statusMessage = if (silent) "" else "আপডেট সার্ভার পাওয়া যায়নি (${response.code})"
                        )
                    }
                    return@withContext
                }

                val json = JSONObject(response.body?.string().orEmpty())
                val title = json.optString("name").ifBlank { "Jarvis Latest Update" }
                val assets = json.optJSONArray("assets")

                var apkUrl = ""
                var updatedAtStr = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        val name = asset.optString("name")
                        if (name.endsWith(".apk")) {
                            apkUrl = asset.optString("browser_download_url")
                            updatedAtStr = asset.optString("updated_at")
                            break
                        }
                    }
                }

                val remoteUpdatedMillis = try {
                    if (updatedAtStr.isNotBlank()) Instant.parse(updatedAtStr).toEpochMilli() else 0L
                } catch (_: Exception) {
                    0L
                }

                // 90 seconds buffer so the newly published build does not flag itself
                val hasNewerBuild = apkUrl.isNotBlank() &&
                    remoteUpdatedMillis > (BuildConfig.BUILD_TIMESTAMP + 90_000L)

                _state.update {
                    it.copy(
                        isChecking = false,
                        isUpdateAvailable = hasNewerBuild,
                        latestReleaseTitle = title,
                        downloadUrl = apkUrl,
                        statusMessage = when {
                            hasNewerBuild -> "নতুন আপডেট পাওয়া গেছে! ট্যাপ করে অটো-আপডেট করুন"
                            silent -> ""
                            else -> "আপনার অ্যাপটি সর্বশেষ ভার্সনে (v${BuildConfig.VERSION_NAME}) আপডেট আছে"
                        }
                    )
                }
            }
        } catch (_: Exception) {
            _state.update {
                it.copy(
                    isChecking = false,
                    statusMessage = if (silent) "" else "ইন্টারনেট সংযোগ ব্যর্থ হয়েছে"
                )
            }
        }
    }

    suspend fun downloadAndInstallUpdate() = withContext(Dispatchers.IO) {
        val url = _state.value.downloadUrl
        if (url.isBlank()) {
            checkForUpdates(silent = false)
            return@withContext
        }
        if (_state.value.isDownloading) return@withContext

        _state.update {
            it.copy(
                isDownloading = true,
                downloadProgress = 0f,
                statusMessage = "আপডেট APK ডাউনলোড হচ্ছে..."
            )
        }

        try {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    _state.update {
                        it.copy(
                            isDownloading = false,
                            statusMessage = "ডাউনলোড ব্যর্থ হয়েছে (${response.code})"
                        )
                    }
                    return@withContext
                }

                val body = response.body ?: return@withContext
                val totalBytes = body.contentLength()
                val dir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: appContext.cacheDir
                val outFile = File(dir, "jarvis-auto-update.apk")
                if (outFile.exists()) outFile.delete()

                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(8192)
                        var downloaded = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0) {
                                val progress = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                val pct = (progress * 100).toInt()
                                _state.update {
                                    it.copy(
                                        downloadProgress = progress,
                                        statusMessage = "ডাউনলোড হচ্ছে... $pct%"
                                    )
                                }
                            }
                        }
                        output.flush()
                    }
                }

                _state.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = 1f,
                        statusMessage = "ডাউনলোড সম্পন্ন! ইনস্টলার চালু হচ্ছে..."
                    )
                }

                triggerApkInstall(outFile)
            }
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isDownloading = false,
                    statusMessage = "আপডেট ত্রুটি: ${e.localizedMessage ?: "ব্যর্থ"}"
                )
            }
        }
    }

    private fun triggerApkInstall(apkFile: File) {
        if (!appContext.packageManager.canRequestPackageInstalls()) {
            _state.update {
                it.copy(
                    statusMessage = "Install Unknown Apps অনুমতি দিন, তারপর আবার Update চাপুন"
                )
            }
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(permIntent)
            return
        }

        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        appContext.startActivity(installIntent)
    }
}
