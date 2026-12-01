package io.github.periodictable.maintain.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Debounces draft writes and serializes writes with deletes. A newer request
 * always wins, and an in-flight older write must finish before a delete runs,
 * so a canceled save cannot recreate a draft after the user discarded it.
 */
internal class NoteDraftPersistence(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val writeDraft: (elementNumber: Int, text: String) -> Unit,
    private val deleteDrafts: () -> Unit,
) {
    private val operationMutex = Mutex()
    private var scheduledOperation: Job? = null
    private var latestGeneration = 0L

    fun scheduleLatest(
        elementNumber: Int,
        text: String,
        delayMillis: Long,
        onComplete: (Result<Unit>) -> Unit = {},
    ) {
        require(elementNumber in 1..118) { "笔记元素编号不合法" }
        require(delayMillis >= 0) { "草稿保存延迟不能为负数" }
        val generation = ++latestGeneration
        scheduledOperation?.cancel()
        scheduledOperation = scope.launch {
            try {
                if (delayMillis > 0) delay(delayMillis)
                withContext(ioDispatcher) {
                    operationMutex.withLock {
                        if (generation != latestGeneration) return@withLock
                        if (text.isBlank()) {
                            deleteDrafts()
                        } else {
                            writeDraft(elementNumber, text)
                        }
                    }
                }
                if (generation == latestGeneration) {
                    onComplete(Result.success(Unit))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (generation == latestGeneration) {
                    onComplete(Result.failure(error))
                }
            }
        }
    }

    fun deleteNow(onComplete: (Result<Unit>) -> Unit = {}) {
        scheduleLatest(
            elementNumber = 1,
            text = "",
            delayMillis = 0,
            onComplete = onComplete,
        )
    }

    suspend fun awaitIdle() {
        scheduledOperation?.join()
    }
}
