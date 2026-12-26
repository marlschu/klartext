package dev.marlschu.klartext

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Handles the on-device model file: download from a URL (one time) or import
 * from a local file. After that the app runs fully offline.
 */
object ModelManager {

    const val MODEL_FILE = "model.litertlm"

    fun modelFile(ctx: Context): File = File(ctx.filesDir, MODEL_FILE)

    fun hasModel(ctx: Context): Boolean = modelFile(ctx).exists()

    /** Download the .litertlm model, reporting progress in percent (0..100). */
    suspend fun download(ctx: Context, url: String, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            val target = modelFile(ctx)
            val tmp = File(target.absolutePath + ".part")

            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 30_000
            conn.readTimeout = 60_000

            try {
                val total = conn.contentLengthLong
                var read = 0L

                conn.inputStream.use { input ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            read += n
                            if (total > 0) onProgress(((read * 100) / total).toInt())
                        }
                    }
                }

                if (read == 0L) throw IllegalStateException("Downloaded file is empty")
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, bufferSize = 64 * 1024)
                    tmp.delete()
                }
                onProgress(100)
                target
            } finally {
                conn.disconnect()
                if (tmp.exists()) tmp.delete()
            }
        }

    /** Copy a user-picked .litertlm file (SAF) into app storage. */
    suspend fun import(ctx: Context, uri: Uri): File = withContext(Dispatchers.IO) {
        val target = modelFile(ctx)
        ctx.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { input.copyTo(it, 64 * 1024) }
        } ?: throw IllegalStateException("Could not open selected file")
        target
    }

    fun delete(ctx: Context) {
        modelFile(ctx).delete()
    }
}
