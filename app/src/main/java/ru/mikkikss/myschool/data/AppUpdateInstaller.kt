package ru.mikkikss.myschool.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

object AppUpdateInstaller {
    private const val MIN_APK_BYTES = 1_000_000L

    private val downloadClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun updatesDir(context: Context): File =
        File(context.cacheDir, "updates").apply { mkdirs() }

    fun targetApkFile(context: Context, versionName: String): File {
        val safeVer = versionName.trim().replace(Regex("[^0-9A-Za-z._-]"), "_")
        return File(updatesDir(context), "MySchool-$safeVer.apk")
    }

    fun isValidApkFile(file: File, expectedBytes: Long = 0L): Boolean {
        if (!file.exists() || !file.isFile) return false
        val len = file.length()
        if (len < MIN_APK_BYTES) return false
        if (expectedBytes > 0L && len != expectedBytes) return false
        return runCatching {
            FileInputStream(file).use { input ->
                val b0 = input.read()
                val b1 = input.read()
                b0 == 0x50 && b1 == 0x4B // 'P', 'K' ZIP/APK magic bytes
            }
        }.getOrDefault(false)
    }

    fun cleanupOldApks(context: Context, currentVersion: String) {
        runCatching {
            val dir = updatesDir(context)
            dir.listFiles()?.forEach { f ->
                when {
                    f.name.endsWith(".part", ignoreCase = true) -> f.delete()
                    f.name.endsWith(".apk", ignoreCase = true) -> {
                        val ver = f.name
                            .removePrefix("MySchool-")
                            .removeSuffix(".apk")
                        if (!AppUpdateChecker.isNewerVersion(ver, currentVersion)) {
                            f.delete()
                        }
                    }
                }
            }
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val url = info.apkDownloadUrl?.trim()
        if (url.isNullOrBlank()) {
            return@withContext Result.failure(Exception("В релизе не найден APK-файл"))
        }

        val dir = updatesDir(context)
        val dest = targetApkFile(context, info.versionName)
        if (isValidApkFile(dest, info.apkSizeBytes)) {
            onProgress(dest.length(), dest.length())
            return@withContext Result.success(dest)
        }

        val partFile = File(dir, "${dest.name}.part")
        try {
            if (partFile.exists()) partFile.delete()
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "MySchool-M3-Updater")
                .build()

            downloadClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("Ошибка загрузки APK (HTTP ${resp.code})")
                }
                val body = resp.body ?: error("Пустой ответ от сервера")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: info.apkSizeBytes
                var downloaded = 0L
                var lastReportMs = 0L
                val buf = ByteArray(32 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 120L) {
                                lastReportMs = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }
                onProgress(downloaded, totalBytes)

                val expected = totalBytes.takeIf { it > 0L } ?: info.apkSizeBytes
                if (!isValidApkFile(partFile, expectedBytes = expected)) {
                    partFile.delete()
                    error("Скачанный файл повреждён или неполный")
                }
            }

            if (dest.exists()) dest.delete()
            if (!partFile.renameTo(dest)) {
                partFile.copyTo(dest, overwrite = true)
                partFile.delete()
            }
            Result.success(dest)
        } catch (ce: CancellationException) {
            runCatching { partFile.delete() }
            throw ce
        } catch (t: Throwable) {
            runCatching { partFile.delete() }
            Result.failure(t)
        }
    }

    fun canInstallPackages(context: Context): Boolean =
        runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)

    fun buildInstallSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun launchInstall(context: Context, apkFile: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun formatSizeMb(bytes: Long): String =
        if (bytes <= 0L) "" else String.format(Locale.US, "%.1f МБ", bytes / (1024.0 * 1024.0))
}
