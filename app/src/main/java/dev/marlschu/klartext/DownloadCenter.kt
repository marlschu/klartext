package dev.marlschu.klartext

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DownloadCenterState(
    val progress: Map<String, Int> = emptyMap(),
    val message: String? = null,
    val revision: Long = 0L,
)

object DownloadCenter {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val jobs = mutableMapOf<String, Job>()
    private val _state = MutableStateFlow(DownloadCenterState())
    val state = _state.asStateFlow()

    fun start(
        id: String,
        name: String,
        operationName: String = "Download",
        onSuccess: () -> Unit,
        operation: suspend ((Int) -> Unit) -> Unit,
    ): Boolean {
        synchronized(lock) {
            if (jobs[id]?.isActive == true) return false
            val job = scope.launch {
                updateProgress(id, 0)
                _state.update {
                    it.copy(message = "$operationName $name. Keep klartext. open until it finishes.")
                }
                try {
                    operation { progress -> updateProgress(id, progress) }
                    updateProgress(id, 100)
                    onSuccess()
                    _state.update {
                        it.copy(
                            message = "$name is ready for offline use.",
                            revision = it.revision + 1,
                        )
                    }
                } catch (e: CancellationException) {
                    _state.update {
                        it.copy(
                            message = "$operationName canceled: $name",
                            revision = it.revision + 1,
                        )
                    }
                    throw e
                } catch (t: Throwable) {
                    _state.update {
                        it.copy(
                            message = "$operationName failed: ${t.message ?: "unknown error"}",
                            revision = it.revision + 1,
                        )
                    }
                } finally {
                    _state.update { current ->
                        current.copy(progress = current.progress - id)
                    }
                    synchronized(lock) { jobs.remove(id) }
                }
            }
            jobs[id] = job
            return true
        }
    }

    private fun updateProgress(id: String, progress: Int) {
        _state.update { current ->
            current.copy(progress = current.progress + (id to progress.coerceIn(0, 100)))
        }
    }
}
