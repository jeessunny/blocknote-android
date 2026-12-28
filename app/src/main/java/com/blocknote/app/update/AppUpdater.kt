package com.blocknote.app.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

const val GITHUB_OWNER = "jeessunny"
const val GITHUB_REPO = "blocknote-android"
const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

data class UpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(
        val info: UpdateInfo,
        val bytesRead: Long,
        val totalBytes: Long,
    ) : UpdateState {
        val fraction: Float
            get() = if (totalBytes > 0L) (bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }
    data class ReadyToInstall(val info: UpdateInfo, val file: File) : UpdateState
    data class Error(val message: String) : UpdateState
}

@Serializable
private data class GitHubReleaseAsset(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val url: String = "",
)

@Serializable
private data class GitHubReleaseResponse(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val assets: List<GitHubReleaseAsset> = emptyList(),
)

object AppUpdater {
    private val jsonCodec = Json { ignoreUnknownKeys = true }

    /**
     * Compares two semantic version strings (e.g. "0.1.2" vs "v0.2.0").
     * Returns > 0 if [latest] is newer than [current], 0 if equal, < 0 if older.
     */
    fun compareVersions(current: String, latest: String): Int {
        val a = parseVersionParts(current)
        val b = parseVersionParts(latest)
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (bv != av) return bv.compareTo(av)
        }
        return 0
    }

    private fun parseVersionParts(raw: String): List<Int> =
        raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }

    /**
     * Converts GitHub Release Markdown into clean, readable plain text with zero markup symbols
     * and removes noisy auto-generated "Full Changelog" URL lines.
     */
    fun stripReleaseNotesMarkup(raw: String): String {
        if (raw.isBlank()) return "Bug fixes and improvements."
        val cleanedLines = raw.lines().mapNotNull { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@mapNotNull ""
            // Drop noisy auto-generated compare links
            if (trimmed.contains("Full Changelog", ignoreCase = true) ||
                trimmed.startsWith("https://github.com/")
            ) {
                return@mapNotNull null
            }
            var text = trimmed
                // Headings: "## What's Changed" -> "What's Changed"
                .replace(Regex("^#{1,6}\\s+"), "")
                // Markdown links: "[label](url)" -> "label"
                .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
                // Strip bold, italic, underline, strikethrough, code backticks
                .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
                .replace(Regex("__([^_]+)__"), "$1")
                .replace(Regex("\\*([^*]+)\\*"), "$1")
                .replace(Regex("~~([^~]+)~~"), "$1")
            // Clean bullet markers into simple dot bullets first
            text = when {
                text.startsWith("- ") -> "• " + text.removePrefix("- ").trim()
                text.startsWith("* ") -> "• " + text.removePrefix("* ").trim()
                else -> text
            }
            // Strip ALL remaining Markdown symbols including stray stars (*)
            text = text
                .replace("**", "")
                .replace("__", "")
                .replace("*", "")
                .replace("`", "")
                .trim()
            text
        }

        // Collapse multiple blank lines
        val result = buildList<String> {
            for (line in cleanedLines) {
                if (line.isEmpty() && (isEmpty() || last().isEmpty())) continue
                add(line)
            }
        }.dropLastWhile { it.isEmpty() }.joinToString("\n")

        return result.ifBlank { "Bug fixes and improvements." }
    }

    suspend fun checkForUpdate(
        currentVersion: String,
    ): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "BLOCKNOTE-Android/$currentVersion")
            }
            try {
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    error("No public release found yet (if repo is private, make releases public or check GitHub).")
                }
                if (code !in 200..299) {
                    error("GitHub returned HTTP $code")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val release = jsonCodec.decodeFromString<GitHubReleaseResponse>(body)
                val apkAsset = release.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true)
                } ?: return@runCatching null

                val cleanLatest = release.tagName.trim().removePrefix("v").removePrefix("V")
                if (compareVersions(currentVersion, cleanLatest) > 0) {
                    UpdateInfo(
                        versionName = cleanLatest,
                        tagName = release.tagName,
                        releaseNotes = stripReleaseNotesMarkup(release.body),
                        apkDownloadUrl = apkAsset.browserDownloadUrl,
                        apkFileName = apkAsset.name,
                        apkSizeBytes = apkAsset.size,
                    )
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Clean older cached APKs to keep storage tidy
            updatesDir.listFiles()?.forEach { old ->
                if (old.name != info.apkFileName) old.delete()
            }
            val targetFile = File(updatesDir, info.apkFileName)
            val tempFile = File(updatesDir, "${info.apkFileName}.part")

            val conn = (URL(info.apkDownloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "BLOCKNOTE-Android")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    error("Download failed (HTTP ${conn.responseCode})")
                }
                val total = if (conn.contentLengthLong > 0L) conn.contentLengthLong else info.apkSizeBytes
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                conn.inputStream.use { input ->
                    tempFile.outputStream().use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                    }
                }
                if (targetFile.exists()) targetFile.delete()
                check(tempFile.renameTo(targetFile)) { "Could not finalize APK file" }
                targetFile
            } finally {
                conn.disconnect()
            }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }

    fun formatMb(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(java.util.Locale.US, "%.2f MB", mb)
    }
}
