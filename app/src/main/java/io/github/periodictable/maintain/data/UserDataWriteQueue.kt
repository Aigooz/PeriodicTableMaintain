package io.github.periodictable.maintain.data

import android.annotation.SuppressLint
import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.io.Closeable

/**
 * Serializes user-data mutations on a process-owned worker so a write is not
 * cancelled when the Activity's ViewModel is cleared.
 */
class UserDataWriteQueue(
    private val store: UserDataStore,
    dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
) : Closeable {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val requests = Channel<WriteRequest>(Channel.UNLIMITED)

    init {
        scope.launch {
            try {
                for (request in requests) {
                    val result = runCatching { request.execute(store) }
                    if (!request.completion.isCompleted) {
                        request.completion.complete(result)
                    }
                }
            } finally {
                while (true) {
                    val pending = requests.tryReceive().getOrNull() ?: break
                    if (!pending.completion.isCompleted) {
                        pending.completion.complete(
                            Result.failure(IllegalStateException("用户数据写入队列已关闭")),
                        )
                    }
                }
                scope.cancel()
            }
        }
    }

    fun setFavorite(elementNumber: Int, isFavorite: Boolean): Deferred<Result<Unit>> =
        enqueue { it.setFavorite(elementNumber, isFavorite) }

    fun setPreference(key: String, value: String): Deferred<Result<Unit>> =
        enqueue { it.setPreference(key, value) }

    fun saveNote(elementNumber: Int, text: String): Deferred<Result<Unit>> =
        enqueue { it.saveNote(elementNumber, text) }

    fun deleteNote(elementNumber: Int): Deferred<Result<Unit>> =
        enqueue { it.deleteNote(elementNumber) }

    fun replaceUserData(backup: UserDataBackup): Deferred<Result<Unit>> =
        enqueue { it.replaceUserData(backup) }

    fun recoverCorruptedDatabase(): Deferred<Result<Unit>> =
        enqueue { it.recoverCorruptedDatabase() }

    suspend fun awaitIdle() {
        val completion = CompletableDeferred<Result<Unit>>()
        check(requests.trySend(WriteRequest.Barrier(completion)).isSuccess) {
            "用户数据写入队列已关闭"
        }
        completion.await().getOrThrow()
    }

    private fun enqueue(block: (UserDataStore) -> Unit): Deferred<Result<Unit>> {
        val completion = CompletableDeferred<Result<Unit>>()
        val request = WriteRequest.Mutation(completion, block)
        if (requests.trySend(request).isFailure) {
            completion.complete(Result.failure(IllegalStateException("用户数据写入队列已关闭")))
        }
        return completion
    }

    override fun close() {
        requests.close()
    }

    private sealed interface WriteRequest {
        val completion: CompletableDeferred<Result<Unit>>
        fun execute(store: UserDataStore)

        data class Mutation(
            override val completion: CompletableDeferred<Result<Unit>>,
            val block: (UserDataStore) -> Unit,
        ) : WriteRequest {
            override fun execute(store: UserDataStore) = block(store)
        }

        data class Barrier(
            override val completion: CompletableDeferred<Result<Unit>>,
        ) : WriteRequest {
            override fun execute(store: UserDataStore) = Unit
        }
    }
}

/**
 * Production ViewModels share one SQLite helper and write queue for the
 * lifetime of the process. Tests that need isolation still construct
 * [UserDataStore] directly.
 */
object UserDataServices {
    // The singleton intentionally lives for the process lifetime and retains
    // only an application context. This is not an Activity leak; the lint
    // check cannot distinguish the application context from a shorter-lived
    // Context held by the SQLite helper.
    @SuppressLint("StaticFieldLeak")
    @Volatile
    private var store: UserDataStore? = null

    @Volatile
    private var writeQueue: UserDataWriteQueue? = null

    @Synchronized
    fun store(context: Context): UserDataStore =
        store ?: UserDataStore(context.applicationContext).also { store = it }

    @Synchronized
    fun writeQueue(context: Context): UserDataWriteQueue =
        writeQueue ?: UserDataWriteQueue(store(context)).also { writeQueue = it }
}
