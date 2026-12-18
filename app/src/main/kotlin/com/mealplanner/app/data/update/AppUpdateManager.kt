package com.mealplanner.app.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.mealplanner.app.domain.model.AppReleaseInfo
import com.mealplanner.app.domain.model.AppReleaseParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class AppUpdateManager(
    private val latestReleaseUrl: String = GITHUB_LATEST_RELEASE_URL
) {

    suspend fun checkForUpdate(currentVersionName: String): AppReleaseInfo? =
        runCatching { checkForUpdateOrThrow(currentVersionName) }.getOrNull()

    suspend fun checkForUpdateOrThrow(currentVersionName: String): AppReleaseInfo? =
        withContext(Dispatchers.IO) {
            val connection = (URL(latestReleaseUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = UPDATE_CHECK_TIMEOUT_MS
                readTimeout = UPDATE_CHECK_TIMEOUT_MS
                setRequestProperty("Accept", GITHUB_ACCEPT_HEADER)
                setRequestProperty("User-Agent", GITHUB_USER_AGENT)
            }
            try {
                val responseCode = connection.responseCode
                if (responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext null
                }
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    throw IOException("Update-Prüfung fehlgeschlagen (HTTP $responseCode)")
                }

                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val releaseInfo = AppReleaseParser.fromGitHubReleaseJson(body)
                if (AppReleaseParser.isUpdateAvailable(releaseInfo, currentVersionName)) {
                    releaseInfo
                } else {
                    null
                }
            } finally {
                connection.disconnect()
            }
        }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Float?) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
        val targetFile = File(updatesDir, RELEASE_APK_NAME)
        val partFile = File(updatesDir, "$RELEASE_APK_NAME.part")
        partFile.delete()

        val connection = openConnectionFollowingRedirects(apkUrl)
        try {
            val responseCode = connection.responseCode
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Download fehlgeschlagen (HTTP $responseCode)")
            }

            val totalBytes = connection.contentLengthLong
            if (totalBytes <= 0L) {
                onProgress(null)
            } else {
                onProgress(0f)
            }

            var downloadedBytes = 0L
            var lastReportedPercent = -1

            connection.inputStream.use { input ->
                partFile.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read

                        if (totalBytes > 0L) {
                            val fraction = (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            val percent = (fraction * 100).toInt()
                            if (percent >= lastReportedPercent + 2 || percent == 100) {
                                lastReportedPercent = percent
                                onProgress(fraction)
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!partFile.renameTo(targetFile)) {
                throw IOException("APK konnte nicht im Cache gespeichert werden")
            }
            targetFile
        } catch (t: Throwable) {
            partFile.delete()
            throw t
        } finally {
            connection.disconnect()
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun launchInstaller(context: Context, apkFile: File): Boolean {
        if (!canRequestPackageInstalls(context)) return false
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }

    private fun openConnectionFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        var redirects = 0
        while (redirects < MAX_REDIRECTS) {
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = "GET"
            }
            val code = connection.responseCode
            if (code in setOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Ungültige Weiterleitung beim APK-Download")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
            } else {
                return connection
            }
        }
        throw IOException("Zu viele Weiterleitungen beim APK-Download")
    }

    companion object {
        const val GITHUB_LATEST_RELEASE_URL =
            "https://api.github.com/repos/Ewo3000/Meal-Planner/releases/latest"
        private const val UPDATE_CHECK_TIMEOUT_MS = 5_000
        private const val GITHUB_ACCEPT_HEADER = "application/vnd.github+json"
        private const val GITHUB_USER_AGENT = "MealPlanner-Android"
        const val UPDATES_DIR_NAME = "updates"
        const val RELEASE_APK_NAME = "release.apk"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val MAX_REDIRECTS = 5

        fun openUnknownSourcesSettingsIntent(context: Context): Intent =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } else {
                Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        fun cleanupOldUpdateFiles(context: Context) {
            runCatching {
                val updatesDir = File(context.cacheDir, UPDATES_DIR_NAME)
                if (!updatesDir.exists() || !updatesDir.isDirectory) return@runCatching
                updatesDir.listFiles()?.forEach { file ->
                    if (file.isFile && (file.name.endsWith(".apk") || file.name.endsWith(".part"))) {
                        file.delete()
                    }
                }
            }
        }
    }
}
