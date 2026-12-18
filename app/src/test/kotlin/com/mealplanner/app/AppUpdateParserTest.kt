package com.mealplanner.app

import com.mealplanner.app.domain.model.AppReleaseInfo
import com.mealplanner.app.domain.model.AppReleaseParser
import com.mealplanner.app.domain.model.SemanticVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateParserTest {

    @Test
    fun `semver comparison handles numeric segments and leading v`() {
        assertTrue(AppReleaseParser.compareVersions("1.13.0", "1.9.0")!! > 0)
        assertTrue(AppReleaseParser.compareVersions("v1.13.0", "1.9.0")!! > 0)
        assertEquals(0, AppReleaseParser.compareVersions("1.13.0", "1.13.0"))
        assertEquals(0, AppReleaseParser.compareVersions("v1.13.0", "V1.13.0"))
        assertTrue(AppReleaseParser.compareVersions("1.12.9", "1.13.0")!! < 0)
        assertTrue(AppReleaseParser.compareVersions("2.0.0", "1.99.99")!! > 0)
        assertEquals(SemanticVersion(1, 13, 0), AppReleaseParser.parseSemVer(" v1.13.0 "))
    }

    @Test
    fun `semver parser rejects malformed version strings`() {
        val invalidVersions = listOf(
            null,
            "",
            "   ",
            "abc",
            "1.2",
            "1.2.3.4",
            "1.2.x",
            "vv1.2.3",
            "1.-1.0"
        )
        invalidVersions.forEach { raw ->
            assertNull("Expected null for '$raw'", AppReleaseParser.parseSemVer(raw))
        }
        assertNull(AppReleaseParser.compareVersions("1.13", "1.9.0"))
        assertNull(AppReleaseParser.compareVersions("1.13.0", "invalid"))
    }

    @Test
    fun `parses valid github release json and selects first apk asset`() {
        val json = """
            {
              "tag_name": "v1.14.0",
              "draft": false,
              "prerelease": false,
              "body": "  In-App-Updater nutzt jetzt GitHub Releases  ",
              "assets": [
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://github.com/Ewo3000/Meal-Planner/releases/download/v1.14.0/checksums.txt"
                },
                {
                  "name": "app-release.apk",
                  "browser_download_url": "https://github.com/Ewo3000/Meal-Planner/releases/download/v1.14.0/app-release.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = AppReleaseParser.fromGitHubReleaseJson(json)

        assertEquals(
            AppReleaseInfo(
                versionName = "1.14.0",
                apkUrl = "https://github.com/Ewo3000/Meal-Planner/releases/download/v1.14.0/app-release.apk",
                releaseNotes = "In-App-Updater nutzt jetzt GitHub Releases"
            ),
            parsed
        )
        assertTrue(AppReleaseParser.isUpdateAvailable(parsed, currentVersionName = "1.9.0"))
        assertTrue(AppReleaseParser.isUpdateAvailable(parsed, currentVersionName = "1.13.0"))
        assertFalse(AppReleaseParser.isUpdateAvailable(parsed, currentVersionName = "1.14.0"))
        assertFalse(AppReleaseParser.isUpdateAvailable(parsed, currentVersionName = "1.15.0"))
    }

    @Test
    fun `ignores draft and prerelease github releases`() {
        val draftJson = """
            {
              "tag_name": "v1.14.0",
              "draft": true,
              "prerelease": false,
              "body": "Draft",
              "assets": [
                {"name": "app-release.apk", "browser_download_url": "https://example.com/app.apk"}
              ]
            }
        """.trimIndent()
        val prereleaseJson = """
            {
              "tag_name": "v1.14.0",
              "draft": false,
              "prerelease": true,
              "body": "Beta",
              "assets": [
                {"name": "app-release.apk", "browser_download_url": "https://example.com/app.apk"}
              ]
            }
        """.trimIndent()

        assertNull(AppReleaseParser.fromGitHubReleaseJson(draftJson))
        assertNull(AppReleaseParser.fromGitHubReleaseJson(prereleaseJson))
    }

    @Test
    fun `handles missing apk asset null body and invalid json`() {
        val noApkJson = """
            {
              "tag_name": "v1.14.0",
              "draft": false,
              "prerelease": false,
              "body": null,
              "assets": [
                {"name": "notes.txt", "browser_download_url": "https://example.com/notes.txt"}
              ]
            }
        """.trimIndent()
        val nullBodyWithApk = """
            {
              "tag_name": "1.14.0",
              "draft": false,
              "prerelease": false,
              "body": null,
              "assets": [
                {"name": "app-release.apk", "browser_download_url": "https://example.com/app.apk"}
              ]
            }
        """.trimIndent()

        assertNull(AppReleaseParser.fromGitHubReleaseJson(noApkJson))
        assertNull(AppReleaseParser.fromGitHubReleaseJson("{invalid"))
        assertNull(AppReleaseParser.fromGitHubReleaseJson(""))
        assertEquals(
            AppReleaseInfo(
                versionName = "1.14.0",
                apkUrl = "https://example.com/app.apk",
                releaseNotes = ""
            ),
            AppReleaseParser.fromGitHubReleaseJson(nullBodyWithApk)
        )
        assertFalse(AppReleaseParser.isUpdateAvailable(null, currentVersionName = "1.13.0"))
    }
}
