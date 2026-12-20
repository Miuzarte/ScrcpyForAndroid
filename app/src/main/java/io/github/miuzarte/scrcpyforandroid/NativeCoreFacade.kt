package io.github.miuzarte.scrcpyforandroid

import android.util.Log
import android.view.Surface
import io.github.miuzarte.scrcpyforandroid.nativecore.DecoderCapabilities
import io.github.miuzarte.scrcpyforandroid.nativecore.PersistentVideoRenderer
import io.github.miuzarte.scrcpyforandroid.nativecore.VideoDecoderController
import io.github.miuzarte.scrcpyforandroid.scrcpy.ClientOptions
import io.github.miuzarte.scrcpyforandroid.scrcpy.Scrcpy
import io.github.miuzarte.scrcpyforandroid.services.AppRuntime
import io.github.miuzarte.scrcpyforandroid.storage.Storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 显示 Surface 的归属方, 数值越大越优先占用输出目标 */
enum class VideoSurfaceRole(val priority: Int) {
    PREVIEW(0),
    FULLSCREEN(1),
}

/**
 * Facade that centralizes video rendering and decoder management.
 *
 * Acts as a thin front-end over [VideoDecoderController] (decoder lifecycle, bootstrap cache, error
 * detection) and [PersistentVideoRenderer] (EGL / surface management).
 *
 * The facade owns the session lifecycle mutex and coordinates surface attach/detach with decoder
 * creation. It also publishes video size / FPS to listeners.
 *
 * Error recovery:
 * - When the local decoder cannot handle the video resolution (e.g. MTK AVC caps at 2048 but scrcpy
 *   sends 2400), the facade can automatically restart the session with a lower `max_size`
 *   (controlled by the "downsize on decode error" app setting).
 * - When the decoder enters an unrecoverable error state at runtime (e.g. MTK OMX buffer conflict
 *   after rotation), the facade restarts the session.
 */
object NativeCoreFacade {
    private val sessionLifecycleMutex = Mutex()
    private val lifecycleScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val renderer = PersistentVideoRenderer()
    private val controller = VideoDecoderController(renderer)

    @Volatile private var activeSurfaceId: Int? = null

    private var activeSurfaceWidth = 0
    private var activeSurfaceHeight = 0

    private data class RegisteredVideoSurface(
        val id: Int,
        val surface: Surface,
        val width: Int,
        val height: Int,
        val role: VideoSurfaceRole,
        val order: Long,
    )

    private val registeredVideoSurfaces = linkedMapOf<Int, RegisteredVideoSurface>()
    private var nextSurfaceRegistrationOrder = 0L

    @Volatile private var recordingSurfaceAttached = false

    // Reference to Scrcpy for reading currentSessionState (set by onScrcpySessionStarted)
    @Volatile private var scrcpyRef: Scrcpy? = null

    @Volatile private var packetCount: Long = 0

    // Cached ClientOptions for session restart (downgrade / error recovery)
    @Volatile private var cachedClientOptions: ClientOptions? = null

    // Guards against recursive restarts (restart triggers onScrcpySessionStopped/Started)
    @Volatile private var isRestarting = false

    // How many times the current connection was downgraded to a smaller max_size.
    // Reset on a user-initiated session start; caps the downgrade loop.
    @Volatile private var downgradeAttempts = 0

    suspend fun close() {
        sessionLifecycleMutex.withLock {
            registeredVideoSurfaces.clear()
            activeSurfaceId = null
            activeSurfaceWidth = 0
            activeSurfaceHeight = 0
            controller.releaseAll()
            renderer.release()
        }
    }

    /**
     * 注册可显示的 [surface], 按 [VideoSurfaceRole.priority] 选择当前输出目标
     *
     * 高优先级 Surface 不会被后注册的低优先级 Surface 抢占 同一 Surface 以新尺寸再次注册时更新渲染 viewport 并重画
     */
    suspend fun attachVideoSurface(
        surface: Surface,
        width: Int,
        height: Int,
        role: VideoSurfaceRole,
    ) {
        sessionLifecycleMutex.withLock {
            val newId = System.identityHashCode(surface)
            if (!surface.isValid || width <= 0 || height <= 0) {
                val removed = registeredVideoSurfaces.remove(newId)
                Log.w(
                    TAG,
                    "attachVideoSurface(): skip invalid surfaceId=$newId " +
                        "valid=${surface.isValid} size=${width}x$height removed=$removed",
                )
                if (removed != null || activeSurfaceId == newId) {
                    updateActiveVideoSurface("invalid-attach")
                }
                return@withLock
            }
            val existing = registeredVideoSurfaces[newId]
            val order = existing?.order ?: ++nextSurfaceRegistrationOrder
            registeredVideoSurfaces[newId] =
                RegisteredVideoSurface(
                    id = newId,
                    surface = surface,
                    width = width,
                    height = height,
                    role = role,
                    order = order,
                )
            Log.i(
                TAG,
                "attachVideoSurface(): request surfaceId=$newId role=$role " +
                    "size=${width}x$height registered=${registeredVideoSurfaces.size} " +
                    "active=$activeSurfaceId",
            )
            updateActiveVideoSurface("attach")
        }
    }

    /**
     * 注销 [surface]; 若它是当前输出目标, 回退到仍有效的最高优先级 Surface
     *
     * 非活动 Surface 的注销不会影响当前输出
     */
    suspend fun detachVideoSurface(surface: Surface? = null, releaseDecoder: Boolean = false) {
        sessionLifecycleMutex.withLock {
            val requestId = surface?.let { System.identityHashCode(it) }
            val removedId = if (surface == null) activeSurfaceId else requestId
            val removed = removedId?.let { registeredVideoSurfaces.remove(it) }
            Log.i(
                TAG,
                "detachVideoSurface(): request surfaceId=$requestId removed=${removed?.id} " +
                    "role=${removed?.role} active=$activeSurfaceId releaseDecoder=$releaseDecoder",
            )
            if (removed == null && requestId != null && requestId != activeSurfaceId) {
                return
            }
            updateActiveVideoSurface("detach")
            if (releaseDecoder && activeSurfaceId == null) {
                controller.releaseAll()
            }
        }
    }

    private fun updateActiveVideoSurface(reason: String) {
        val selected =
            registeredVideoSurfaces.values
                .filter { it.surface.isValid }
                .maxWithOrNull(
                    compareBy<RegisteredVideoSurface> { it.role.priority }.thenBy { it.order }
                )
        if (selected == null) {
            val previous = activeSurfaceId
            activeSurfaceId = null
            activeSurfaceWidth = 0
            activeSurfaceHeight = 0
            if (previous != null) {
                Log.i(TAG, "activateVideoSurface(): reason=$reason clear previous=$previous")
                controller.detachDisplaySurface(null, releaseDecoder = false)
            }
            return
        }
        val sameSurface = selected.id == activeSurfaceId
        if (
            sameSurface &&
                selected.width == activeSurfaceWidth &&
                selected.height == activeSurfaceHeight
        ) {
            return
        }
        val previous = activeSurfaceId
        activeSurfaceId = selected.id
        activeSurfaceWidth = selected.width
        activeSurfaceHeight = selected.height
        Log.i(
            TAG,
            "activateVideoSurface(): reason=$reason surfaceId=${selected.id} role=${selected.role} " +
                "size=${selected.width}x${selected.height} previous=$previous",
        )
        controller.attachDisplaySurface(selected.surface, selected.width, selected.height)
        if (sameSurface) return
        val session = controller.getCurrentSessionInfo() ?: return
        if (controller.isDecoderUsable()) {
            Log.i(TAG, "activateVideoSurface(): try switch decoder output to persistent surface")
            if (controller.trySwitchDecoderSurface()) {
                return
            }
        }
        controller.ensureDecoder(session)
    }

    suspend fun attachRecordingSurface(
        surface: Surface,
        width: Int,
        height: Int,
        onFrameRendered: ((Long) -> Unit)? = null,
    ) {
        sessionLifecycleMutex.withLock {
            recordingSurfaceAttached = true
            controller.attachRecordSurface(surface, width, height, onFrameRendered)
            val session = controller.getCurrentSessionInfo()
            if (session != null && !controller.isDecoderUsable()) {
                controller.ensureDecoder(session)
            }
        }
    }

    suspend fun detachRecordingSurface(
        surface: Surface? = null,
        releaseSurface: Boolean = false,
    ) {
        sessionLifecycleMutex.withLock {
            recordingSurfaceAttached = false
            controller.detachRecordSurface(surface, releaseSurface)
            if (activeSurfaceId == null) {
                controller.releaseAll()
            }
        }
    }

    fun addVideoSizeListener(listener: (Int, Int) -> Unit) =
        controller.addVideoSizeListener(listener)

    fun removeVideoSizeListener(listener: (Int, Int) -> Unit) =
        controller.removeVideoSizeListener(listener)

    fun addVideoFpsListener(listener: (Float) -> Unit) = controller.addVideoFpsListener(listener)

    fun removeVideoFpsListener(listener: (Float) -> Unit) =
        controller.removeVideoFpsListener(listener)

    /**
     * Called by Scrcpy.kt when a session starts. Sets up video decoders for registered surfaces.
     *
     * [options] is cached so the facade can restart the session (with a modified max_size) when the
     * decoder fails.
     */
    suspend fun onScrcpySessionStarted(
        session: Scrcpy.Session.SessionInfo,
        sessionMgr: Scrcpy.Session,
        scrcpy: Scrcpy,
        options: ClientOptions,
    ) = sessionLifecycleMutex.withLock {
        scrcpyRef = scrcpy
        cachedClientOptions = options
        if (!isRestarting) {
            // A user-initiated start: forget the downgrades of the previous connection.
            downgradeAttempts = 0
        }
        isRestarting = false
        controller.releaseAll()
        controller.resetBootstrap()
        runCatching {
            renderer.recreateDecoderSurfaceForNewSession()
        }
            .onFailure { error ->
                Log.w(TAG, "onScrcpySessionStarted(): reset decoder surface failed", error)
            }
        if (activeSurfaceId != null || recordingSurfaceAttached) {
            // v4.0: width/height come from first video session packet, not from initial metadata
            if (session.width > 0 && session.height > 0) {
                Log.i(TAG, "onScrcpySessionStarted(): bind decoder to persistent surface")
                controller.ensureDecoder(session)
            } else {
                Log.i(
                    TAG,
                    "onScrcpySessionStarted(): defer decoder until first video session packet (v4.0)",
                )
            }
        }
        packetCount = 0
        sessionMgr.attachVideoConsumer { packet ->
            cacheAndFeed(packet)
        }
    }

    /**
     * Called by Scrcpy when a video session packet arrives with new dimensions. Launches a
     * coroutine to create or rebuild the decoder under the lifecycle mutex.
     *
     * Before creating the decoder, checks whether the local hardware decoder supports the target
     * resolution. If not, triggers a downgrade restart (when enabled) or shows an error snackbar.
     */
    fun onVideoSizeChanged(width: Int, height: Int) {
        lifecycleScope.launch {
            // Decide under the lock, act outside it: restarting the session calls back into
            // onScrcpySessionStopped() / onScrcpySessionStarted(), which take this same
            // mutex, and it is not reentrant (a nested withLock would deadlock).
            val unsupported =
                sessionLifecycleMutex.withLock {
                    if (isRestarting) return@withLock null
                    val scrcpy = scrcpyRef ?: return@withLock null
                    val info = scrcpy.currentSessionState.value ?: return@withLock null
                    if (info.width <= 0 || info.height <= 0) return@withLock null

                    val mime = info.codec?.mime ?: "video/avc"
                    if (!DecoderCapabilities.isSizeSupported(mime, info.width, info.height)) {
                        Log.w(
                            TAG,
                            "onVideoSizeChanged(): decoder does not support ${info.width}x${info.height} for $mime",
                        )
                        return@withLock UnsupportedVideoSize(
                            info.width,
                            info.height,
                            mime,
                            configureFailed = false,
                        )
                    }

                    controller.rebuildDecoderForSize(info)
                    if (controller.isDecoderUsable()) return@withLock null

                    // MediaCodec.configure() threw although the capability table accepted the
                    // size (see DecoderCapabilities): nothing will ever render, so report it
                    // instead of leaving a silent black screen.
                    Log.w(
                        TAG,
                        "onVideoSizeChanged(): decoder creation failed for ${info.width}x${info.height}",
                    )
                    UnsupportedVideoSize(info.width, info.height, mime, configureFailed = true)
                } ?: return@launch

            handleUnsupportedSize(
                unsupported.width,
                unsupported.height,
                unsupported.mime,
                unsupported.configureFailed,
            )
        }
    }

    /** Called by Scrcpy.kt when a session stops. Cleans up decoders and resets state. */
    suspend fun onScrcpySessionStopped() = sessionLifecycleMutex.withLock {
        controller.releaseAll()
        scrcpyRef = null
        recordingSurfaceAttached = false
    }

    private fun cacheAndFeed(packet: Scrcpy.Session.VideoPacket) {
        packetCount += 1
        if (packetCount == 1L || packetCount % 120L == 0L) {
            Log.i(
                TAG,
                "videoFeed(): packets=$packetCount key=${packet.isKeyFrame} cfg=${packet.isConfig} usable=${controller.isDecoderUsable()}",
            )
        }
        val usable = controller.feed(packet)
        if (!usable && !isRestarting) {
            Log.e(TAG, "videoFeed(): decoder became unusable after feed, packets=$packetCount")
            handleDecoderError()
        }
    }

    /**
     * Handle a video size the local decoder cannot take.
     *
     * When "downsize on decode error" is enabled (default) and a strictly smaller `max_size` is
     * known, restarts the session with it. Otherwise shows an error snackbar and leaves the decoder
     * uncreated (black screen, no crash, no restart loop).
     *
     * [configureFailed] tells whether [MediaCodec.configure] really threw; when the size was
     * rejected by the capability table up front, the message must not claim an initialization
     * failure.
     */
    private suspend fun handleUnsupportedSize(
        width: Int,
        height: Int,
        mime: String,
        configureFailed: Boolean,
    ) {
        val longEdge = maxOf(width, height)
        val downsizeEnabled = Storage.appSettings.bundleState.value.downsizeOnDecodeError
        val maxSize = if (downsizeEnabled) DecoderCapabilities.maxSupportedSize(mime) else 0

        // Only restart when the probe proposes a strictly smaller long edge: otherwise the
        // restarted session reports back the same size and would restart forever.
        val canDowngrade =
            downsizeEnabled &&
                maxSize > 0 &&
                maxSize < longEdge &&
                downgradeAttempts < MAX_DOWNGRADE_ATTEMPTS
        if (!canDowngrade) {
            Log.w(TAG, "handleUnsupportedSize(): giving up on ${width}x$height (maxSize=$maxSize)")
            val sizeArg = "${width}x$height"
            if (configureFailed) {
                AppRuntime.snackbar(R.string.vm_decoder_init_failed, sizeArg)
            } else {
                AppRuntime.snackbar(R.string.vm_decoder_size_unsupported, sizeArg)
            }
            return
        }

        Log.i(TAG, "handleUnsupportedSize(): downgrading to max_size=$maxSize")
        AppRuntime.snackbar(R.string.vm_decoder_unsupported_size, width, height, maxSize)
        downgradeAndRestart(maxSize)
    }

    /**
     * Handle a runtime decoder error (codec entered unrecoverable state).
     *
     * Restarts the scrcpy session so a fresh decoder is created from scratch.
     */
    private fun handleDecoderError() {
        if (isRestarting) return
        isRestarting = true
        Log.i(TAG, "handleDecoderError(): restarting session due to decoder error")
        AppRuntime.snackbar(R.string.vm_decoder_error_restarting)
        lifecycleScope.launch {
            restartSessionWith(cachedClientOptions)
        }
    }

    /**
     * Restart the scrcpy session with a modified `max_size`.
     *
     * The new value lives in memory for as long as the connection does: the restarted session hands
     * it back through [onScrcpySessionStarted] and later restarts reuse it. It is deliberately
     * *not* written back to [Storage.scrcpyOptions], so an automatic downgrade cannot silently
     * overwrite the resolution the user configured.
     */
    private suspend fun downgradeAndRestart(maxSize: Int) {
        val options = cachedClientOptions ?: return
        if (isRestarting) return
        isRestarting = true
        downgradeAttempts += 1
        val newOptions = options.copy(maxSize = maxSize.toUShort()).fix().validate()
        restartSessionWith(newOptions)
    }

    /**
     * Stop the current session and start a new one with [options].
     *
     * Must NOT be called while holding [sessionLifecycleMutex]: Scrcpy calls back into
     * [onScrcpySessionStopped] / [onScrcpySessionStarted] while stopping and starting, and those
     * acquire the mutex. [isRestarting] serializes restarts instead — it is set by the caller and
     * cleared in [onScrcpySessionStarted] when the new session comes up.
     */
    private suspend fun restartSessionWith(options: ClientOptions?) {
        val scrcpy = scrcpyRef ?: return
        if (options == null) return
        Log.i(TAG, "restartSessionWith(): stopping current session")
        runCatching { scrcpy.stop(Scrcpy.StopReason.USER) }
        Log.i(TAG, "restartSessionWith(): starting new session with max_size=${options.maxSize}")
        runCatching { scrcpy.start(options) }
            .onFailure {
                // The new session never came up, so onScrcpySessionStarted() will not clear
                // the flag; without this, recovery would stay disabled for good.
                Log.e(TAG, "restartSessionWith(): restart failed", it)
                isRestarting = false
            }
    }

    // A video size the local decoder cannot take, plus whether configure() actually failed.
    private data class UnsupportedVideoSize(
        val width: Int,
        val height: Int,
        val mime: String,
        val configureFailed: Boolean,
    )

    // Upper bound on automatic downgrades per connection, on top of the "strictly smaller"
    // check in handleUnsupportedSize. Prevents an endless restart loop on devices whose
    // codec table keeps proposing a max_size the decoder still cannot configure.
    private const val MAX_DOWNGRADE_ATTEMPTS = 3

    private const val TAG = "NativeCoreFacade"
}
