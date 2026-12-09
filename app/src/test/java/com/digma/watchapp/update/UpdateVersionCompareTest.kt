package com.digma.watchapp.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
