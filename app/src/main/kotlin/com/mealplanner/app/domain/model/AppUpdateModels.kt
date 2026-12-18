package com.mealplanner.app.domain.model

import androidx.annotation.Keep
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Keep
data class AppReleaseInfo(
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String = ""
)

data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int
) : Comparable<SemanticVersion> {
    override fun compareTo(other: SemanticVersion): Int =
        compareValuesBy(this, other, SemanticVersion::major, SemanticVersion::minor, SemanticVersion::patch)
}

object AppReleaseParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseSemVer(raw: String?): SemanticVersion? {
        val normalized = raw?.trim().orEmpty()
            .let { if (it.startsWith("v", ignoreCase = true)) it.substring(1) else it }
        if (normalized.isEmpty()) return null

        val parts = normalized.split('.')
        if (parts.size != 3) return null

        val major = parts[0].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val minor = parts[1].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val patch = parts[2].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        return SemanticVersion(major = major, minor = minor, patch = patch)
    }

    fun compareVersions(remoteVersion: String?, localVersion: String?): Int? {
        val remote = parseSemVer(remoteVersion) ?: return null
        val local = parseSemVer(localVersion) ?: return null
        return remote.compareTo(local)
    }

    fun fromGitHubReleaseJson(jsonBody: String?): AppReleaseInfo? {
        if (jsonBody.isNullOrBlank()) return null
        val root = runCatching { json.parseToJsonElement(jsonBody) }.getOrNull() as? JsonObject ?: return null

        val isDraft = root["draft"]?.jsonPrimitive?.booleanOrNull == true
        val isPrerelease = root["prerelease"]?.jsonPrimitive?.booleanOrNull == true
        if (isDraft || isPrerelease) return null

        val rawTag = root["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val parsedVersion = parseSemVer(rawTag) ?: return null
        val versionName = "${parsedVersion.major}.${parsedVersion.minor}.${parsedVersion.patch}"

        val bodyElement = root["body"]
        val releaseNotes = if (bodyElement == null || bodyElement is JsonNull) {
            ""
        } else {
            bodyElement.jsonPrimitive.contentOrNull?.trim().orEmpty()
        }

        val assets = runCatching { root["assets"]?.jsonArray }.getOrNull() ?: return null
        val apkUrl = assets.firstNotNullOfOrNull { element ->
            val asset = element as? JsonObject ?: return@firstNotNullOfOrNull null
            val downloadUrl = asset["browser_download_url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val name = asset["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val isApk = downloadUrl.endsWith(".apk", ignoreCase = true) || name.endsWith(".apk", ignoreCase = true)
            downloadUrl.takeIf { it.isNotEmpty() && isApk }
        } ?: return null

        return AppReleaseInfo(
            versionName = versionName,
            apkUrl = apkUrl,
            releaseNotes = releaseNotes
        )
    }

    fun isUpdateAvailable(release: AppReleaseInfo?, currentVersionName: String): Boolean =
        release != null &&
            release.apkUrl.isNotBlank() &&
            (compareVersions(release.versionName, currentVersionName) ?: 0) > 0
}

sealed interface AppUpdateUiState {
    data object None : AppUpdateUiState
    data object Checking : AppUpdateUiState
    data object UpToDate : AppUpdateUiState
    data class Available(val info: AppReleaseInfo) : AppUpdateUiState
    data class Downloading(val info: AppReleaseInfo, val progress: Float?) : AppUpdateUiState
    data class ReadyToInstall(
        val info: AppReleaseInfo,
        val apkFilePath: String,
        val needsInstallPermission: Boolean = false
    ) : AppUpdateUiState
    data class Error(val info: AppReleaseInfo? = null, val message: String) : AppUpdateUiState
}
