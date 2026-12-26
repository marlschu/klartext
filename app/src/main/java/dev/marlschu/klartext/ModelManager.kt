package dev.marlschu.klartext

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object ModelManager {

    const val MODEL_FILE = "model.litertlm"

    fun modelFile(ctx: Context): File = File(ctx.filesDir, MODEL_FILE)

    fun hasModel(ctx: Context): Boolean = modelFile(ctx).exists()

    fun modelSize(ctx: Context): Long = modelFile(ctx).takeIf { it.exists() }?.length() ?: 0L

    suspend fun download(
        ctx: Context,
        option: ModelOption,
        onProgress: (Int) -> Unit,
    ): File = download(ctx, option.url, onProgress)

    suspend fun download(ctx: Context, url: String, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            val target = modelFile(ctx)
            val tmp = File(target.absolutePath + ".part")
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 30_000
            conn.readTimeout = 60_000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "KlarText-Android")

            try {
                if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                    throw IOException("Download failed with HTTP ${conn.responseCode}")
                }
                val total = conn.contentLengthLong
                var read = 0L
                var lastProgress = -1

                conn.inputStream.use { input ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            read += n
                            if (total > 0) {
                                val progress = ((read * 100) / total).toInt()
                                if (progress != lastProgress) {
                                    lastProgress = progress
                                    onProgress(progress)
                                }
                            }
                        }
                    }
                }

                if (read == 0L) throw IOException("Downloaded file is empty")
                replaceFile(tmp, target)
                onProgress(100)
                target
            } finally {
                conn.disconnect()
                if (tmp.exists()) tmp.delete()
            }
        }

    suspend fun import(ctx: Context, uri: Uri): File = withContext(Dispatchers.IO) {
        val target = modelFile(ctx)
        val tmp = File(target.absolutePath + ".part")
        try {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { out -> input.copyTo(out, bufferSize = 64 * 1024) }
            } ?: throw IOException("Could not open selected file")
            if (tmp.length() == 0L) throw IOException("Imported file is empty")
            replaceFile(tmp, target)
            Prefs.selectedModelId = "imported"
            Prefs.modelUrl = ""
            target
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    fun delete(ctx: Context) {
        modelFile(ctx).delete()
        File(modelFile(ctx).absolutePath + ".part").delete()
        Prefs.selectedModelId = ""
        Prefs.modelUrl = ""
    }

    private fun replaceFile(tmp: File, target: File) {
        if (target.exists() && !target.delete()) {
            throw IOException("Could not replace the existing model")
        }
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = false, bufferSize = 64 * 1024)
            if (!target.exists() || target.length() != tmp.length()) {
                throw IOException("Could not verify the copied model")
            }
            if (!tmp.delete()) throw IOException("Could not remove the temporary model")
        }
    }
}
