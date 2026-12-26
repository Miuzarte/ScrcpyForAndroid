package io.github.miuzarte.scrcpyforandroid.services

import java.io.Closeable
import java.util.concurrent.Executors
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher

/** Owns the single worker thread used by the keep-alive and auto reconnect loops. */
internal class DeviceAdbBackgroundRunner : Closeable {
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "device-adb-monitor").apply { isDaemon = true }
    }
    val dispatcher: ExecutorCoroutineDispatcher = executor.asCoroutineDispatcher()

    override fun close() {
        dispatcher.close()
        executor.shutdownNow()
    }
}
