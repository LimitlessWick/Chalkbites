package app.macrolog.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val version: String,
    val title: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val releaseUrl: String,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val currentVersion: String) : UpdateState
    data class Available(val release: ReleaseInfo, val currentVersion: String) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Int) : UpdateState
    data class Ready(val apk: File, val release: ReleaseInfo) : UpdateState
    data class Error(val message: String) : UpdateState
}

/**
 * Checks GitHub Releases (LimitlessWick/Chalkbites) for newer signed APKs,
 * downloads them into cache/updates/, and launches Android's in-place installer via FileProvider.
 */
object AppUpdater {
    private const val REPO = "LimitlessWick/Chalkbites"
    private const val LATEST_API = "https://api.github.com/repos/$REPO/releases/latest"
    const val RELEASES_PAGE = "https://github.com/$REPO/releases/latest"

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val versionRegex = Regex("""(\d+\.\d+(?:\.\d+)?)""")

    fun currentVersionName(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
    }.getOrDefault("1.0.0")

    fun compareVersions(latest: String, current: String): Int {
        val a = latest.trim().removePrefix("v").removePrefix("V")
            .split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val b = current.trim().removePrefix("v").removePrefix("V")
            .split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val va = a.getOrElse(i) { 0 }
            val vb = b.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    suspend fun checkForUpdate(context: Context): UpdateState = withContext(Dispatchers.IO) {
        val current = currentVersionName(context)
        try {
            val req = Request.Builder()
                .url(LATEST_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Chalkbites-Android/$current")
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.code == 404) return@withContext UpdateState.UpToDate(current)
                if (!resp.isSuccessful) {
                    return@withContext UpdateState.Error("GitHub returned HTTP ${resp.code}.")
                }
                val rel = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val tag = rel["tag_name"]?.jsonPrimitive?.content.orEmpty().trim()
                val title = rel["name"]?.jsonPrimitive?.content.orEmpty().trim()
                val notes = rel["body"]?.jsonPrimitive?.content.orEmpty().trim()
                val releaseUrl = rel["html_url"]?.jsonPrimitive?.content.orEmpty().ifBlank { RELEASES_PAGE }
                val assets = rel["assets"]?.jsonArray

                val apkAsset = assets?.firstOrNull {
                    it.jsonObject["name"]?.jsonPrimitive?.content.orEmpty().endsWith(".apk", ignoreCase = true)
                }?.jsonObject

                val apkName = apkAsset?.get("name")?.jsonPrimitive?.content.orEmpty()
                val apkUrl = apkAsset?.get("browser_download_url")?.jsonPrimitive?.content.orEmpty()
                val latestVer = listOf(tag, title, apkName)
                    .firstNotNullOfOrNull { versionRegex.find(it)?.groupValues?.get(1) }
                    .orEmpty()

                if (latestVer.isBlank() || apkUrl.isBlank()) {
                    return@withContext UpdateState.UpToDate(current)
                }
                if (compareVersions(latestVer, current) > 0) {
                    UpdateState.Available(
                        ReleaseInfo(latestVer, title.ifBlank { "v$latestVer" }, notes, apkUrl, apkName, releaseUrl),
                        current,
                    )
                } else {
                    UpdateState.UpToDate(current)
                }
            }
        } catch (e: Exception) {
            UpdateState.Error("Couldn't check GitHub for updates. Check your connection.")
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (Int) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val outFile = File(dir, release.apkName.ifBlank { "chalkbites-${release.version}.apk" })
            val req = Request.Builder()
                .url(release.apkUrl)
                .header("User-Agent", "Chalkbites-Android/${currentVersionName(context)}")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
                val body = resp.body ?: error("Empty download")
                val total = body.contentLength()
                var readTotal = 0L
                val buf = ByteArray(8192)
                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            readTotal += n
                            if (total > 0) {
                                onProgress(((readTotal * 100L) / total).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                }
            }
            onProgress(100)
            outFile
        }
    }

    fun installApk(context: Context, apkFile: File): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(permIntent)
                return "Allow 'Install unknown apps' for Chalkbites, then tap Install again."
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            null
        } catch (e: Exception) {
            "Couldn't open the installer: ${e.message ?: "unknown error"}"
        }
    }
}
