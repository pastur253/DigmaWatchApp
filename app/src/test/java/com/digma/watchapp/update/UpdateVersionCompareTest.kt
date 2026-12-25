package com.digma.watchapp.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionCompareTest {

    @Test
    fun testVersionComparison() {
        val vCurrent = UpdateChecker.cleanVersion("v0.0.1")
        val vNew = UpdateChecker.cleanVersion("v0.0.2")

        assertTrue(UpdateChecker.compareVersions(vNew, vCurrent) > 0)
        assertFalse(UpdateChecker.compareVersions(vCurrent, vNew) > 0)
        assertEquals(0, UpdateChecker.compareVersions(vCurrent, vCurrent))
    }

    @Test
    fun testMajorMinorPatchComparison() {
        assertTrue(UpdateChecker.compareVersions("1.0.0", "0.9.9") > 0)
        assertTrue(UpdateChecker.compareVersions("0.1.0", "0.0.9") > 0)
        assertTrue(UpdateChecker.compareVersions("0.0.10", "0.0.9") > 0)
    }

    @Test
    fun testVersionCleaning() {
        assertEquals("0.0.2", UpdateChecker.cleanVersion("v0.0.2"))
        assertEquals("1.2.3", UpdateChecker.cleanVersion("V1.2.3-beta1"))
        assertEquals("2.0.0", UpdateChecker.cleanVersion("2.0.0+build123"))
    }

    @Test
    fun testSanitizeApkFileName() {
        assertEquals(
            "DigmaWatchApp-release.apk",
            UpdateDownloader.sanitizeApkFileName("DigmaWatchApp-release.apk", "0.1.4")
        )
        assertEquals(
            "evil.apk",
            UpdateDownloader.sanitizeApkFileName("../../evil.apk", "0.1.4")
        )
        assertEquals(
            "DigmaWatchApp-0.1.4.apk",
            UpdateDownloader.sanitizeApkFileName("   ", "0.1.4")
        )
        assertEquals(
            "app_name_1.apk",
            UpdateDownloader.sanitizeApkFileName("app name:1", "0.1.4")
        )
    }

    @Test
    fun testBuildVersionedApkFileName() {
        assertEquals(
            "DigmaWatchApp-release-0.1.4.apk",
            UpdateDownloader.buildVersionedApkFileName("DigmaWatchApp-release.apk", "0.1.4")
        )
        assertEquals(
            "DigmaWatchApp-0.1.4.apk",
            UpdateDownloader.buildVersionedApkFileName("DigmaWatchApp-0.1.4.apk", "0.1.4")
        )
        assertEquals(
            "evil-0.2.0.apk",
            UpdateDownloader.buildVersionedApkFileName("../../evil.apk", "0.2.0")
        )
    }

    @Test
    fun testIsTrustedDownloadHost() {
        assertTrue(UpdateDownloader.isTrustedDownloadHost("github.com"))
        assertTrue(UpdateDownloader.isTrustedDownloadHost("api.github.com"))
        assertTrue(UpdateDownloader.isTrustedDownloadHost("objects.githubusercontent.com"))
        assertTrue(UpdateDownloader.isTrustedDownloadHost("release-assets.githubusercontent.com"))
        assertTrue(UpdateDownloader.isTrustedDownloadHost("GITHUB.COM"))

        assertFalse(UpdateDownloader.isTrustedDownloadHost("evil.com"))
        assertFalse(UpdateDownloader.isTrustedDownloadHost("github.com.evil.com"))
        assertFalse(UpdateDownloader.isTrustedDownloadHost("fakegithubusercontent.com"))
        assertFalse(UpdateDownloader.isTrustedDownloadHost(""))
        assertFalse(UpdateDownloader.isTrustedDownloadHost(null))
    }

    @Test
    fun testSelectBestApkAsset() {
        val debugApk = UpdateChecker.ApkAssetCandidate(
            name = "DigmaWatchApp-debug.apk",
            downloadUrl = "https://github.com/example/debug.apk",
            size = 100L
        )
        val releaseApk = UpdateChecker.ApkAssetCandidate(
            name = "DigmaWatchApp-release.apk",
            downloadUrl = "https://github.com/example/release.apk",
            size = 200L
        )
        val shaFile = UpdateChecker.ApkAssetCandidate(
            name = "DigmaWatchApp-release.apk.sha256",
            downloadUrl = "https://github.com/example/release.sha256",
            size = 64L
        )
        val genericApk = UpdateChecker.ApkAssetCandidate(
            name = "DigmaWatchApp-0.1.4.apk",
            downloadUrl = "https://github.com/example/generic.apk",
            size = 150L
        )

        assertEquals(
            releaseApk,
            UpdateChecker.selectBestApkAsset(listOf(debugApk, shaFile, genericApk, releaseApk))
        )
        assertEquals(
            genericApk,
            UpdateChecker.selectBestApkAsset(listOf(debugApk, shaFile, genericApk))
        )
        assertEquals(
            debugApk,
            UpdateChecker.selectBestApkAsset(listOf(shaFile, debugApk))
        )
        assertNull(UpdateChecker.selectBestApkAsset(listOf(shaFile)))
        assertNull(UpdateChecker.selectBestApkAsset(emptyList()))
    }
}
