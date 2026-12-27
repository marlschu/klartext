package dev.marlschu.klartext

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object VoiceModelManager {

    private const val ROOT_DIRECTORY = "voice_models"
    private val downloadMutex = Mutex()

    fun modelDir(context: Context, option: VoiceModelOption): File =
        File(File(context.filesDir, ROOT_DIRECTORY), option.id)

    fun modelFile(context: Context, option: VoiceModelOption, path: String): File =
        File(modelDir(context, option), path)

    fun isInstalled(context: Context, option: VoiceModelOption): Boolean =
        option.files.all { modelFile(context, option, it.path).let { file ->
            file.isFile && file.length() > 0L
        } }

    fun selectedStt(context: Context): VoiceModelOption? =
        VoiceModelCatalog.sttById(Prefs.selectedSttModelId)
            ?.takeIf { isInstalled(context, it) }

    fun selectedTts(context: Context): VoiceModelOption? =
        VoiceModelCatalog.ttsById(Prefs.selectedTtsModelId)
            ?.takeIf { isInstalled(context, it) }

    fun hasStt(context: Context): Boolean = selectedStt(context) != null

    fun hasTts(context: Context): Boolean = selectedTts(context) != null

    fun select(option: VoiceModelOption) {
        when (option.engine) {
            VoiceModelEngine.STT -> Prefs.selectedSttModelId = option.id
            VoiceModelEngine.TTS -> Prefs.selectedTtsModelId = option.id
        }
    }

    suspend fun download(
        context: Context,
        option: VoiceModelOption,
        onProgress: (Int) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        downloadMutex.withLock {
            val directory = modelDir(context, option)
            if (!directory.isDirectory && !directory.mkdirs()) {
                throw IOException("Could not create the voice model directory")
            }
            option.files.forEachIndexed { index, remoteFile ->
                currentCoroutineContext().ensureActive()
                val target = modelFile(context, option, remoteFile.path)
                if (target.isFile && target.length() > 0L) {
                    onProgress(((index + 1) * 100) / option.files.size)
                    return@forEachIndexed
                }
                downloadFile(remoteFile.url, target) { fileProgress ->
                    val progress = (index * 100 + fileProgress) / option.files.size
                    onProgress(progress.coerceIn(0, 100))
                }
            }
            currentCoroutineContext().ensureActive()
            if (!isInstalled(context, option)) {
                throw IOException("The voice model download is incomplete")
            }
            onProgress(100)
            directory
        }
    }

    fun delete(context: Context, option: VoiceModelOption) {
        modelDir(context, option).deleteRecursively()
        when (option.engine) {
            VoiceModelEngine.STT -> if (Prefs.selectedSttModelId == option.id) {
                Prefs.selectedSttModelId = ""
            }
            VoiceModelEngine.TTS -> if (Prefs.selectedTtsModelId == option.id) {
                Prefs.selectedTtsModelId = ""
            }
        }
    }

    private suspend fun downloadFile(
        url: String,
        target: File,
        onProgress: (Int) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val temporary = File(target.absolutePath + ".part")
        target.parentFile?.let { parent ->
            if (!parent.isDirectory && !parent.mkdirs()) {
                throw IOException("Could not create the model directory")
            }
        }
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 30_000
        connection.readTimeout = 60_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "klartext-Android")
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Download failed with HTTP ${connection.responseCode}")
            }
            val total = connection.contentLengthLong
            var read = 0L
            var lastProgress = -1
            connection.inputStream.use { input ->
                temporary.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count <= 0) break
                        output.write(buffer, 0, count)
                        read += count
                        if (total > 0L) {
                            val progress = ((read * 100L) / total).toInt()
                            if (progress != lastProgress) {
                                lastProgress = progress
                                onProgress(progress.coerceIn(0, 100))
                            }
                        }
                    }
                }
            }
            if (read == 0L) throw IOException("Downloaded file is empty")
            if (total > 0L && read != total) {
                throw IOException("Incomplete download: expected $total bytes, received $read")
            }
            replaceFile(temporary, target)
            onProgress(100)
        } finally {
            connection.disconnect()
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun replaceFile(temporary: File, target: File) {
        if (target.exists() && !target.delete()) {
            throw IOException("Could not replace the existing voice model file")
        }
        if (!temporary.renameTo(target)) {
            temporary.copyTo(target, overwrite = false, bufferSize = 64 * 1024)
            if (!target.isFile || target.length() != temporary.length()) {
                throw IOException("Could not verify the copied voice model file")
            }
            if (!temporary.delete()) {
                throw IOException("Could not remove the temporary voice model file")
            }
        }
    }
}
