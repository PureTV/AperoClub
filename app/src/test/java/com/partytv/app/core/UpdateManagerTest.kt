package com.partytv.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateManagerTest {

    @Test
    fun versionComparison_handlesPrefixesAndSemanticSegments() {
        assertTrue(UpdateReleaseParser.isRemoteVersionNewer("v0.1.1", "0.1.0"))
        assertTrue(UpdateReleaseParser.isRemoteVersionNewer("v0.2.0", "0.1.0"))
        assertTrue(UpdateReleaseParser.isRemoteVersionNewer("v1.0.0", "0.1.9"))
        assertFalse(UpdateReleaseParser.isRemoteVersionNewer("v0.1.0", "0.1.0"))
        assertFalse(UpdateReleaseParser.isRemoteVersionNewer("0.1", "0.1.0"))
        assertFalse(UpdateReleaseParser.isRemoteVersionNewer("v0.0.9", "0.1.0"))
        assertFalse(UpdateReleaseParser.isRemoteVersionNewer("", "0.1.0"))
    }

    @Test
    fun findLatestApkRelease_filtersDraftPrereleaseAndNonApkAssets() {
        val json = """
            [
              {
                "tag_name": "v2.5.0-beta",
                "name": "Beta Test",
                "body": "Should be skipped",
                "draft": false,
                "prerelease": true,
                "assets": [
                  { "name": "AperoClub.apk", "browser_download_url": "https://example.com/beta.apk", "size": 1000 }
                ]
              },
              {
                "tag_name": "v2.4.0",
                "name": "Draft Release",
                "body": "Draft should be skipped",
                "draft": true,
                "prerelease": false,
                "assets": [
                  { "name": "AperoClub.apk", "browser_download_url": "https://example.com/draft.apk", "size": 1000 }
                ]
              },
              {
                "tag_name": "v1.9.0",
                "name": "PC Only",
                "body": "No apk",
                "draft": false,
                "prerelease": false,
                "assets": [
                  { "name": "AperoClub.exe", "browser_download_url": "https://example.com/app.exe", "size": 2000 }
                ]
              },
              {
                "tag_name": "v2.0.1",
                "name": "Patch 2.0.1",
                "body": "Correctifs OTA",
                "draft": false,
                "prerelease": false,
                "assets": [
                  { "name": "notes.txt", "browser_download_url": "https://example.com/notes.txt", "size": 120 },
                  { "name": "AperoClub.apk", "browser_download_url": "https://example.com/v2.0.1/AperoClub.apk", "size": 52428800 }
                ]
              },
              {
                "tag_name": "v2.1.0",
                "name": "Version 2.1.0",
                "body": "Nouveau système de mise à jour",
                "draft": false,
                "prerelease": false,
                "assets": [
                  { "name": "other-debug.apk", "browser_download_url": "https://example.com/v2.1.0/other.apk", "size": 51000000 },
                  { "name": "AperoClub.apk", "browser_download_url": "https://example.com/v2.1.0/AperoClub.apk", "size": 53000000 }
                ]
              }
            ]
        """.trimIndent()

        val latest = UpdateReleaseParser.findLatestApkRelease(json)
        assertNotNull(latest)
        assertEquals("v2.1.0", latest!!.versionTag)
        assertEquals("Version 2.1.0", latest.releaseTitle)
        assertEquals("https://example.com/v2.1.0/AperoClub.apk", latest.apkDownloadUrl)
        assertEquals("AperoClub.apk", latest.apkFileName)
        assertEquals(53000000L, latest.apkSizeBytes)
    }

    @Test
    fun findLatestApkRelease_returnsNullOnEmptyOrInvalidJson() {
        assertNull(UpdateReleaseParser.findLatestApkRelease("[]"))
        assertNull(UpdateReleaseParser.findLatestApkRelease("not-json"))
    }
}
