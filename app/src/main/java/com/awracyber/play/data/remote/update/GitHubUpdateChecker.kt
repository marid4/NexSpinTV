package com.awracyber.play.data.remote.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.awracyber.play.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class GitHubReleaseDto(
    val tag_name: String = "",
    val name: String = "",
    val body: String = "",
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    val browser_download_url: String = ""
)

data class AppUpdateInfo(
    val latestVersion: String,
    val releaseNotes: String,
    val apkDownloadUrl: String
)

@Singleton
class GitHubUpdateChecker @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    suspend fun checkForUpdate(repoSlug: String = BuildConfig.GITHUB_REPO): Result<AppUpdateInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanRepo = repoSlug.trim().removePrefix("https://github.com/").trim('/')
                val url = "https://api.github.com/repos/$cleanRepo/releases/latest"
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "AwraCyberPlay/${BuildConfig.VERSION_NAME}")
                    .build()

                okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use null
                    val release = json.decodeFromString<GitHubReleaseDto>(body)
                    val remoteVer = release.tag_name.removePrefix("v").trim()
                    val currentVer = BuildConfig.VERSION_NAME.substringBefore("-").trim()
                    if (!isNewerVersion(remoteVer, currentVer)) return@use null

                    val apkAsset = release.assets.firstOrNull {
                        it.name.endsWith(".apk", ignoreCase = true)
                    } ?: return@use null

                    AppUpdateInfo(
                        latestVersion = remoteVer,
                        releaseNotes = release.body.ifBlank { "Pembaruan tersedia dari GitHub Releases." },
                        apkDownloadUrl = apkAsset.browser_download_url
                    )
                }
            }
        }

    suspend fun downloadAndInstallApk(
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                withContext(Dispatchers.Main) {
                    val permIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(permIntent)
                }
                error("Izinkan 'Install aplikasi tidak dikenal' terlebih dahulu, lalu tekan Update lagi.")
            }

            val outDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
            if (!outDir.exists()) outDir.mkdirs()
            val apkFile = File(outDir, "AwraCyberPlay-update.apk")
            if (apkFile.exists()) apkFile.delete()

            val req = Request.Builder().url(downloadUrl).build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body ?: error("Empty APK body")
                val total = body.contentLength().coerceAtLeast(1L)
                body.byteStream().use { input ->
                    apkFile.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var copied = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            copied += read
                            onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }

            if (!apkFile.exists() || apkFile.length() < 100_000L) {
                error("File APK unduhan tidak valid atau terpotong.")
            }

            withContext(Dispatchers.Main) {
                val apkUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apkFile
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(installIntent)
            }
        }
    }

    private fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val cParts = current.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }
}
