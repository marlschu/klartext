package dev.marlschu.klartext

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object ModelManager {

    const val MODEL_FILE = "model.litertlm"
    const val MODEL_DIRECTORY = "models"
    const val IMPORTED_MODEL_ID = "imported"

    private fun legacyModelFile(ctx: Context): File = File(ctx.filesDir, MODEL_FILE)

    private fun modelDirectory(ctx: Context): File = File(ctx.filesDir, MODEL_DIRECTORY)

    private fun importedModelFile(ctx: Context): File =
        File(modelDirectory(ctx), "$IMPORTED_MODEL_ID.litertlm")

    fun modelFile(ctx: Context, option: ModelOption): File =
        File(modelDirectory(ctx), "${option.id}.litertlm")

    fun modelFile(ctx: Context): File {
        val legacy = legacyModelFile(ctx)
        val selectedId = Prefs.selectedModelId
        val option = ModelCatalog.byId(selectedId)
        val target = when {
            option != null -> modelFile(ctx, option)
            selectedId == IMPORTED_MODEL_ID -> importedModelFile(ctx)
            else -> legacy
        }
        if (target != legacy && legacy.isFile && !target.exists()) {
            target.parentFile?.mkdirs()
            legacy.renameTo(target)
        }
        return when {
            target.isFile -> target
            legacy.isFile -> legacy
            else -> target
        }
    }

    fun hasModel(ctx: Context): Boolean = modelFile(ctx).let { it.isFile && it.length() > 0L }

    fun isInstalled(ctx: Context, option: ModelOption): Boolean {
        val target = modelFile(ctx, option)
        if (target.isFile && target.length() > 0L) return true
        return Prefs.selectedModelId == option.id && legacyModelFile(ctx).let {
            it.isFile && it.length() > 0L
        }
    }

    fun isImportedInstalled(ctx: Context): Boolean {
        val imported = importedModelFile(ctx)
        if (imported.isFile && imported.length() > 0L) return true
        return Prefs.selectedModelId == IMPORTED_MODEL_ID && legacyModelFile(ctx).let {
            it.isFile && it.length() > 0L
        }
    }

    fun modelSize(ctx: Context): Long = modelFile(ctx).takeIf { it.exists() }?.length() ?: 0L

    suspend fun download(
        ctx: Context,
        option: ModelOption,
        onProgress: (Int) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        downloadBlocking(option.url, modelFile(ctx, option), onProgress)
    }

    private suspend fun downloadBlocking(
        url: String,
        target: File,
        onProgress: (Int) -> Unit,
    ): File {
        ensureParentDirectory(target)
        val tmp = File(target.absolutePath + ".part")
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 30_000
        conn.readTimeout = 60_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "klartext-Android")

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
                        currentCoroutineContext().ensureActive()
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
            if (total > 0L && read != total) {
                throw IOException("Incomplete download: expected $total bytes, received $read")
            }
            replaceFile(tmp, target)
            onProgress(100)
            return target
        } finally {
            conn.disconnect()
            if (tmp.exists()) tmp.delete()
        }
    }

    suspend fun import(ctx: Context, uri: Uri): File = withContext(Dispatchers.IO) {
        val target = importedModelFile(ctx)
        ensureParentDirectory(target)
        val tmp = File(target.absolutePath + ".part")
        try {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count <= 0) break
                        out.write(buffer, 0, count)
                    }
                }
            } ?: throw IOException("Could not open selected file")
            if (tmp.length() == 0L) throw IOException("Imported file is empty")
            replaceFile(tmp, target)
            target
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    fun delete(ctx: Context) {
        val target = modelFile(ctx)
        target.delete()
        File(target.absolutePath + ".part").delete()
        Prefs.selectedModelId = ""
        Prefs.modelUrl = ""

        val fallback = ModelCatalog.models.firstOrNull { isInstalled(ctx, it) }
        if (fallback != null) {
            Prefs.selectedModelId = fallback.id
            Prefs.backend = fallback.backend
            Prefs.modelUrl = fallback.url
        } else if (isImportedInstalled(ctx)) {
            Prefs.selectedModelId = IMPORTED_MODEL_ID
        }
    }

    private fun ensureParentDirectory(target: File) {
        val parent = target.parentFile
        if (parent != null && !parent.isDirectory && !parent.mkdirs()) {
            throw IOException("Could not create the model directory")
        }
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
