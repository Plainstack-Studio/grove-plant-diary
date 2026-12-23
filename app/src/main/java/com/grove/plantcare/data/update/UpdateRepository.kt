package com.grove.plantcare.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.grove.plantcare.BuildConfig
import com.grove.plantcare.data.remote.GitHubRelease
import com.grove.plantcare.data.remote.NetworkModule
import com.grove.plantcare.domain.update.VersionCompare
import okhttp3.Request
import java.io.File

data class UpdateCheckResult(
    val upToDate: Boolean,
    val latestVersion: String,
    val releaseNotes: String,
    val apkUrl: String?,
    val message: String,
)

class UpdateRepository(private val context: Context) {
    suspend fun checkForUpdates(): UpdateCheckResult {
        val release = NetworkModule.github.latestRelease(UpdateCheckerConfig.LATEST_RELEASE_URL)
        return evaluate(release, BuildConfig.VERSION_NAME)
    }

    fun evaluate(release: GitHubRelease, currentVersion: String): UpdateCheckResult {
        val tag = release.tagName.orEmpty()
        val latest = VersionCompare.normalize(tag.ifBlank { release.name.orEmpty() })
        val apk = release.assets.firstOrNull { asset ->
            asset.name?.endsWith(".apk", ignoreCase = true) == true &&
                !asset.browserDownloadUrl.isNullOrBlank()
        }
        val newer = latest.isNotBlank() && VersionCompare.isNewer(latest, currentVersion)
        return if (!newer) {
            UpdateCheckResult(
                upToDate = true,
                latestVersion = latest.ifBlank { VersionCompare.normalize(currentVersion) },
                releaseNotes = release.body.orEmpty(),
                apkUrl = apk?.browserDownloadUrl,
                message = "You're up to date",
            )
        } else {
            UpdateCheckResult(
                upToDate = false,
                latestVersion = latest,
                releaseNotes = release.body.orEmpty().ifBlank { "A newer Grove - Plant Diary release is available." },
                apkUrl = apk?.browserDownloadUrl,
                message = "Version $latest is available.",
            )
        }
    }

    fun downloadApk(url: String): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val dest = File(dir, "grove-update.apk")
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "Grove-Plant-Diary")
            .build()
        NetworkModule.httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Download failed (${response.code})")
            val body = response.body ?: error("Empty update download")
            dest.outputStream().use { output -> body.byteStream().copyTo(output) }
        }
        return dest
    }

    fun installApk(apk: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settings)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
