package com.deltadeck.demo.updater

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** Terminal failure: the update's signer does not match. Never install. */
class SignerMismatchException : Exception("signer mismatch")

/** Patch-stage failure carrying a short reason; triggers the full-download fallback. */
class PatchStageException(reason: String) : Exception(reason)

/**
 * On-device updater for demo-udu releases on GitHub (public repo, GET only,
 * no token). All entry points are synchronous — call from a background
 * thread. Status callbacks carry the exact user-visible texts.
 */
class Updater(private val context: Context) {
    private val client = OkHttpClient()

    fun checkAndUpdate(onStatus: (String) -> Unit, onFinished: () -> Unit) {
        try {
            run(onStatus)
        } catch (e: SignerMismatchException) {
            onStatus(TEXT_SIGNER)
        } catch (e: Exception) {
            onStatus(TEXT_GENERIC_ERROR)
        } finally {
            onFinished()
        }
    }

    private fun run(onStatus: (String) -> Unit) {
        onStatus(TEXT_CHECKING)
        val installedName = installedVersionName()
        val installedCode = installedVersionCode()

        val latest = JSONObject(httpGetText(LATEST_RELEASE_URL))
        val assets = latest.getJSONArray("assets")
        var updateJsonUrl: String? = null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.optString("name") == "update.json") {
                updateJsonUrl = a.getString("browser_download_url")
            }
        }
        val manifestUrl = updateJsonUrl ?: throw IOException("update.json asset missing")
        val manifest = UpdateManifestParser.parse(httpGetText(manifestUrl), context.packageName)

        if (manifest.versionCode <= installedCode) {
            onStatus("You are on the latest version ($installedName).")
            return
        }

        val patch = manifest.patches.firstOrNull {
            it.format == "bsdiff" && it.fromVersionCode == installedCode
        }
        val file: File = if (patch != null) {
            try {
                patchStage(manifest, patch, onStatus)
            } catch (e: SignerMismatchException) {
                throw e
            } catch (e: Exception) {
                onStatus("Patch failed (${shortReason(e)}). Downloading full update instead…")
                fullStage(manifest, onStatus)
            }
        } else {
            fullStage(manifest, onStatus)
        }

        if (!canRequestInstalls()) {
            onStatus(TEXT_PERMISSION)
            return
        }
        onStatus(TEXT_READY)
        openInstaller(file)
    }

    private fun patchStage(manifest: UpdateManifest, patch: PatchEntry, onStatus: (String) -> Unit): File {
        onStatus(
            "Update v${manifest.versionName} available: patch ${formatSize(patch.size)} " +
                "instead of full ${formatSize(manifest.fullApk.size)}. Downloading patch…"
        )
        val patchBytes = httpGetBytes(patch.url)
        onStatus(TEXT_VERIFYING)
        if (patchBytes.size.toLong() != patch.size ||
            Verifier.sha256Hex(patchBytes) != patch.sha256.lowercase()
        ) {
            throw PatchStageException("patch verification failed")
        }

        val oldBytes = File(installedSourceDir()).readBytes()
        onStatus(TEXT_REBUILDING)
        val rebuilt: ByteArray = try {
            Bspatch.apply(oldBytes, patchBytes)
        } catch (e: Exception) {
            throw PatchStageException(shortReason(e))
        }

        onStatus(TEXT_VERIFYING)
        if (Verifier.sha256Hex(rebuilt) != manifest.fullApk.sha256.lowercase()) {
            throw PatchStageException("rebuilt hash mismatch")
        }
        val outFile = updateFile()
        outFile.writeBytes(rebuilt)
        checkSigner(outFile, manifest)
        return outFile
    }

    private fun fullStage(manifest: UpdateManifest, onStatus: (String) -> Unit): File {
        val bytes = httpGetBytes(manifest.fullApk.url)
        onStatus(TEXT_VERIFYING)
        if (bytes.size.toLong() != manifest.fullApk.size ||
            Verifier.sha256Hex(bytes) != manifest.fullApk.sha256.lowercase()
        ) {
            throw IOException("full download verification failed")
        }
        val outFile = updateFile()
        outFile.writeBytes(bytes)
        checkSigner(outFile, manifest)
        return outFile
    }

    private fun checkSigner(file: File, manifest: UpdateManifest) {
        val installed = SignerCheck.installedSignerSha256(context)
            ?: throw SignerMismatchException()
        val archive = SignerCheck.archiveSignerSha256(context, file)
            ?: throw SignerMismatchException()
        if (!archive.equals(installed, ignoreCase = true)) throw SignerMismatchException()
        val expected = manifest.signerCertSha256
        if (expected != null && !archive.equals(expected, ignoreCase = true)) {
            throw SignerMismatchException()
        }
    }

    private fun canRequestInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= 26) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    private fun openInstaller(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun updateFile(): File {
        val dir = File(context.cacheDir, "updates")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "update.apk")
    }

    private fun installedVersionName(): String {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return info.versionName ?: "?"
    }

    private fun installedVersionCode(): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    private fun installedSourceDir(): String {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return info.applicationInfo?.sourceDir ?: throw IOException("installed source missing")
    }

    private fun httpGetText(url: String): String {
        return httpGetBytes(url).toString(Charsets.UTF_8)
    }

    private fun httpGetBytes(url: String): ByteArray {
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("empty response")
            return body.bytes()
        }
    }

    private fun shortReason(e: Exception): String {
        val raw = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
        return raw.replace('\n', ' ').take(60)
    }

    private fun formatSize(size: Long): String {
        return when {
            size < 1024L -> "$size B"
            size < 1024L * 1024L -> "${size / 1024L} KB"
            else -> "${size / (1024L * 1024L)} MB"
        }
    }

    companion object {
        private const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/Almuarif17/demo-udu/releases/latest"
        private const val TEXT_CHECKING = "Checking for updates…"
        private const val TEXT_VERIFYING = "Verifying download…"
        private const val TEXT_REBUILDING = "Rebuilding update on this phone…"
        private const val TEXT_READY = "Ready — opening Android installer…"
        private const val TEXT_SIGNER = "Update blocked: signer mismatch. Nothing installed."
        private const val TEXT_PERMISSION =
            "Allow installs for this app in Android settings, then tap Check for updates again."
        private const val TEXT_GENERIC_ERROR = "Could not check for updates. Try again later."
    }
}
