package com.partytv.app.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.partytv.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

enum class UpdateStatus {
    IDLE,
    CHECKING,
    AVAILABLE,
    UP_TO_DATE,
    DOWNLOADING,
    READY_TO_INSTALL,
    PERMISSION_REQUIRED,
    ERROR
}

@Serializable
data class GitHubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url")
    val browserDownloadUrl: String = "",
    val size: Long = 0L
)

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name")
    val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList()
)

data class ResolvedRelease(
    val versionTag: String,
    val releaseTitle: String,
    val changelog: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long
)

data class UpdateUiState(
    val status: UpdateStatus = UpdateStatus.IDLE,
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val remoteVersion: String? = null,
    val releaseTitle: String? = null,
    val changelog: String? = null,
    val apkDownloadUrl: String? = null,
    val apkFileName: String? = null,
    val apkSizeBytes: Long = 0L,
    val downloadProgress: Int = 0,
    val message: String? = null,
    val modalVisible: Boolean = false
)

/**
 * Pure helper utilities for comparing semantic versions and selecting the Android APK
 * release from GitHub Releases JSON payloads.
 */
object UpdateReleaseParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun normalizeVersion(version: String): List<Int> {
        val cleaned = version.trim().removePrefix("v").removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split(".").map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    fun isRemoteVersionNewer(remoteTag: String, localVersion: String): Boolean {
        val remoteParts = normalizeVersion(remoteTag)
        val localParts = normalizeVersion(localVersion)
        if (remoteParts.isEmpty() || localParts.isEmpty()) return false
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }

    /**
     * Selects the newest stable release containing an `.apk` asset (preferring `AperoClub.apk`).
     */
    fun findLatestApkRelease(releasesJson: String): ResolvedRelease? {
        val releases = runCatching {
            json.decodeFromString<List<GitHubReleaseDto>>(releasesJson)
        }.getOrNull() ?: return null

        val candidates = releases
            .asSequence()
            .filter { !it.draft && !it.prerelease }
            .mapNotNull { rel ->
                val apkAsset = rel.assets.firstOrNull {
                    it.name.equals(PREFERRED_APK_NAME, ignoreCase = true)
                } ?: rel.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true)
                } ?: return@mapNotNull null

                if (apkAsset.browserDownloadUrl.isBlank()) return@mapNotNull null

                ResolvedRelease(
                    versionTag = rel.tagName.trim(),
                    releaseTitle = rel.name.ifBlank { rel.tagName }.trim(),
                    changelog = rel.body.trim(),
                    apkDownloadUrl = apkAsset.browserDownloadUrl,
                    apkFileName = apkAsset.name,
                    apkSizeBytes = apkAsset.size
                )
            }
            .toList()

        return candidates.maxWithOrNull { a, b ->
            compareVersions(a.versionTag, b.versionTag)
        }
    }

    private fun compareVersions(a: String, b: String): Int {
        val partsA = normalizeVersion(a)
        val partsB = normalizeVersion(b)
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    const val PREFERRED_APK_NAME = "AperoClub.apk"
}

/**
 * Manages OTA update checks against GitHub Releases (`PureTV/AperoClub`),
 * downloads signed APKs into app cache, and triggers Android's package installer.
 */
class UpdateManager(
    private val context: Context,
    private val onStateChanged: (UpdateUiState) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(UpdateUiState(currentVersion = BuildConfig.VERSION_NAME))
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    @Volatile
    private var downloadedApkFile: File? = null

    private fun updateState(transform: (UpdateUiState) -> UpdateUiState) {
        _state.update(transform)
        onStateChanged(_state.value)
    }

    fun openModal() {
        updateState { it.copy(modalVisible = true) }
        val currentStatus = _state.value.status
        if (currentStatus == UpdateStatus.IDLE || currentStatus == UpdateStatus.ERROR || currentStatus == UpdateStatus.UP_TO_DATE) {
            checkForUpdates(manual = true)
        }
    }

    fun dismissModal() {
        updateState { it.copy(modalVisible = false) }
    }

    fun checkForUpdates(manual: Boolean = false) {
        val cur = _state.value.status
        if (cur == UpdateStatus.CHECKING || cur == UpdateStatus.DOWNLOADING) return

        updateState {
            it.copy(
                status = UpdateStatus.CHECKING,
                message = if (manual) "Recherche de mise à jour sur GitHub..." else null,
                modalVisible = if (manual) true else it.modalVisible
            )
        }

        scope.launch {
            try {
                val result = fetchReleasesJson()
                if (result.httpCode == 404 || result.body.isNullOrBlank()) {
                    handleNoReleaseAvailable(manual, "Aucune release publiée pour le moment (v${BuildConfig.VERSION_NAME}).")
                    return@launch
                }
                if (result.httpCode !in 200..299) {
                    handleCheckError(manual, "Erreur GitHub (HTTP ${result.httpCode}).")
                    return@launch
                }

                val latest = UpdateReleaseParser.findLatestApkRelease(result.body)
                if (latest == null) {
                    handleNoReleaseAvailable(manual, "Aucune version APK disponible pour le moment (v${BuildConfig.VERSION_NAME}).")
                    return@launch
                }

                if (UpdateReleaseParser.isRemoteVersionNewer(latest.versionTag, BuildConfig.VERSION_NAME)) {
                    downloadedApkFile = null
                    updateState {
                        it.copy(
                            status = UpdateStatus.AVAILABLE,
                            remoteVersion = latest.versionTag,
                            releaseTitle = latest.releaseTitle,
                            changelog = latest.changelog.ifBlank { "Améliorations et correctifs généraux." },
                            apkDownloadUrl = latest.apkDownloadUrl,
                            apkFileName = latest.apkFileName,
                            apkSizeBytes = latest.apkSizeBytes,
                            downloadProgress = 0,
                            message = "Nouvelle version ${latest.versionTag} disponible !",
                            modalVisible = true
                        )
                    }
                } else {
                    updateState {
                        it.copy(
                            status = UpdateStatus.UP_TO_DATE,
                            remoteVersion = latest.versionTag,
                            message = "Vous utilisez déjà la dernière version (v${BuildConfig.VERSION_NAME}).",
                            modalVisible = manual
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "OTA check failed", e)
                handleCheckError(manual, "Impossible de joindre GitHub : ${e.message ?: "erreur réseau"}")
            }
        }
    }

    private fun handleNoReleaseAvailable(manual: Boolean, infoMsg: String) {
        updateState {
            it.copy(
                status = if (manual) UpdateStatus.UP_TO_DATE else UpdateStatus.IDLE,
                message = if (manual) infoMsg else null,
                modalVisible = manual
            )
        }
    }

    private fun handleCheckError(manual: Boolean, errMsg: String) {
        updateState {
            it.copy(
                status = if (manual) UpdateStatus.ERROR else UpdateStatus.IDLE,
                message = if (manual) errMsg else null,
                modalVisible = manual
            )
        }
    }

    fun downloadAndInstall() {
        val current = _state.value
        val cachedFile = downloadedApkFile
        if (current.status == UpdateStatus.READY_TO_INSTALL || current.status == UpdateStatus.PERMISSION_REQUIRED) {
            if (cachedFile != null && cachedFile.exists()) {
                scope.launch {
                    withContext(Dispatchers.Main) {
                        launchInstallerOrRequestPermission(cachedFile)
                    }
                }
                return
            }
        }

        val url = current.apkDownloadUrl ?: return
        if (current.status == UpdateStatus.DOWNLOADING) return

        updateState {
            it.copy(
                status = UpdateStatus.DOWNLOADING,
                downloadProgress = 0,
                message = "Téléchargement de ${current.remoteVersion ?: "la mise à jour"}...",
                modalVisible = true
            )
        }

        scope.launch {
            try {
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                updatesDir.listFiles()?.forEach { file ->
                    if (file.extension == "apk") file.delete()
                }
                val expectedNeed = if (current.apkSizeBytes > 0L) (current.apkSizeBytes * 2L + 120_000_000L) else 450_000_000L
                val availBytes = runCatching { StatFs(updatesDir.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)
                if (availBytes < expectedNeed) {
                    val availMb = availBytes / (1024L * 1024L)
                    val needMb = expectedNeed / (1024L * 1024L)
                    throw IllegalStateException("Espace insuffisant sur la TV ($availMb Mo libres, ~$needMb Mo requis). Vide le cache de quelques applis.")
                }
                val targetFile = File(updatesDir, "AperoClub-update.apk")

                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "AperoClub-Android/${BuildConfig.VERSION_NAME}")
                }

                conn.connect()
                if (conn.responseCode !in 200..299) {
                    throw IllegalStateException("HTTP ${conn.responseCode}")
                }

                val totalBytes = conn.contentLengthLong.takeIf { it > 0 } ?: current.apkSizeBytes
                var downloaded = 0L
                var lastReportedPct = -1

                conn.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0) {
                                val pct = ((downloaded * 100) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastReportedPct && (pct - lastReportedPct >= 3 || pct == 100)) {
                                    lastReportedPct = pct
                                    updateState {
                                        it.copy(
                                            downloadProgress = pct,
                                            message = "Téléchargement en cours : $pct %"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                conn.disconnect()

                if (totalBytes > 0 && downloaded < totalBytes) {
                    targetFile.delete()
                    throw IllegalStateException("Téléchargement incomplet (${downloaded / (1024 * 1024)} / ${totalBytes / (1024 * 1024)} Mo).")
                }
                if (!targetFile.exists() || targetFile.length() < 1_000_000L) {
                    targetFile.delete()
                    throw IllegalStateException("Fichier APK téléchargé invalide.")
                }
                @Suppress("DEPRECATION")
                val pkgInfo = runCatching {
                    context.packageManager.getPackageArchiveInfo(targetFile.absolutePath, 0)
                }.getOrNull()
                if (pkgInfo == null) {
                    targetFile.delete()
                    throw IllegalStateException("L'APK téléchargé est corrompu. Réessayez.")
                }

                downloadedApkFile = targetFile
                withContext(Dispatchers.Main) {
                    launchInstallerOrRequestPermission(targetFile)
                }
            } catch (e: Exception) {
                Log.e(TAG, "OTA download failed", e)
                updateState {
                    it.copy(
                        status = UpdateStatus.ERROR,
                        downloadProgress = 0,
                        message = "Échec du téléchargement : ${e.message ?: "erreur inconnue"}"
                    )
                }
            }
        }
    }

    private fun launchInstallerOrRequestPermission(apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            updateState {
                it.copy(
                    status = UpdateStatus.PERMISSION_REQUIRED,
                    downloadProgress = 100,
                    message = "Autorisez « Sources inconnues » pour Apéro Club dans les paramètres Android TV, puis relancez l'installation.",
                    modalVisible = true
                )
            }
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val openedUnknown = runCatching { context.startActivity(permIntent) }.isSuccess
            if (!openedUnknown) {
                val fallbackIntent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                runCatching { context.startActivity(fallbackIntent) }
            }
            return
        }

        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
        } else {
            Uri.fromFile(apkFile)
        }
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        runCatching {
            context.startActivity(installIntent)
            updateState {
                it.copy(
                    status = UpdateStatus.READY_TO_INSTALL,
                    downloadProgress = 100,
                    message = "Installateur Android lancé ! Confirmez l'installation sur la TV."
                )
            }
        }.onFailure { err ->
            Log.e(TAG, "Failed to launch installer", err)
            updateState {
                it.copy(
                    status = UpdateStatus.ERROR,
                    message = "Impossible d'ouvrir l'installateur : ${err.message ?: "erreur système"}"
                )
            }
        }
    }

    private data class HttpResult(val httpCode: Int, val body: String?)

    private fun fetchReleasesJson(): HttpResult {
        val conn = (URL(GITHUB_RELEASES_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "AperoClub-Android/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }
            HttpResult(code, body)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val TAG = "UpdateManager"
        const val GITHUB_RELEASES_URL = "https://api.github.com/repos/PureTV/AperoClub/releases"
    }
}
