package com.luminatweaks.gamedeck

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.IBinder
import android.os.Parcel
import android.util.Log
import android.view.MotionEvent
import android.view.Surface
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal object FreeformIpc {
    const val DESCRIPTOR = "com.luminatweaks.gamedeck.IFreeformRoot"
    const val METHOD_HANDSHAKE = "handshake"
    const val KEY_BRIDGE_BINDER = "bridge"
    const val KEY_APP_TOKEN = "app_token"

    const val TX_PING = IBinder.FIRST_CALL_TRANSACTION + 0
    const val TX_CREATE_DISPLAY = IBinder.FIRST_CALL_TRANSACTION + 1
    const val TX_RESIZE_DISPLAY = IBinder.FIRST_CALL_TRANSACTION + 2
    const val TX_SET_SURFACE = IBinder.FIRST_CALL_TRANSACTION + 3
    const val TX_RELEASE_DISPLAY = IBinder.FIRST_CALL_TRANSACTION + 4
    const val TX_LAUNCH_APP = IBinder.FIRST_CALL_TRANSACTION + 5
    const val TX_INJECT_MOTION = IBinder.FIRST_CALL_TRANSACTION + 6
    const val TX_INJECT_KEY = IBinder.FIRST_CALL_TRANSACTION + 7
    const val TX_SHUTDOWN = IBinder.FIRST_CALL_TRANSACTION + 8
    const val TX_START_TOUCH_CAPTURE = IBinder.FIRST_CALL_TRANSACTION + 9
    const val TX_STOP_TOUCH_CAPTURE = IBinder.FIRST_CALL_TRANSACTION + 10
    const val TX_INJECT_TOUCH_SLOT = IBinder.FIRST_CALL_TRANSACTION + 11
    const val TX_RELEASE_TOUCH_SLOTS = IBinder.FIRST_CALL_TRANSACTION + 12

    const val TOUCH_CALLBACK_DESCRIPTOR = "com.luminatweaks.gamedeck.ITouchCaptureCallback"
    const val TX_ON_RAW_TOUCH = IBinder.FIRST_CALL_TRANSACTION + 0
}

class GameDeckFreeformProvider : ContentProvider() {

    companion object {
        private val appDeathBinder = Binder()
        private val pendingToken = AtomicReference<String?>(null)
        private val pendingDeferred = AtomicReference<CompletableDeferred<IBinder?>?>(null)

        internal fun expectHandshake(token: String): CompletableDeferred<IBinder?> {
            val deferred = CompletableDeferred<IBinder?>()
            pendingToken.set(token)
            pendingDeferred.getAndSet(deferred)?.complete(null)
            return deferred
        }

        internal fun clearHandshake(token: String) {
            if (pendingToken.compareAndSet(token, null)) {
                pendingDeferred.getAndSet(null)?.complete(null)
            }
        }
    }

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != FreeformIpc.METHOD_HANDSHAKE) return null
        if (Binder.getCallingUid() != 0) {
            throw SecurityException("Root caller required")
        }
        val expected = pendingToken.get()
        if (expected.isNullOrBlank() || arg != expected) {
            throw SecurityException("Invalid handshake token")
        }
        val binder = extras?.getBinder(FreeformIpc.KEY_BRIDGE_BINDER) ?: return null
        pendingToken.compareAndSet(expected, null)
        pendingDeferred.getAndSet(null)?.complete(binder)
        return Bundle().apply {
            putBinder(FreeformIpc.KEY_APP_TOKEN, appDeathBinder)
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0
}

internal class GameDeckFreeformClient(private val context: Context) {

    companion object {
        private const val TAG = "LuminaFreeform"
        private const val HANDSHAKE_TIMEOUT_MS = 4_500L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectMutex = Mutex()

    @Volatile
    private var remoteBinder: IBinder? = null

    @Volatile
    private var rootProcess: Process? = null

    @Volatile
    var lastError: String? = null
        private set

    private val deathRecipient = IBinder.DeathRecipient {
        remoteBinder = null
    }

    suspend fun ensureConnected(): IBinder? = connectMutex.withLock {
        val current = remoteBinder
        if (current != null && current.isBinderAlive && pingBinder(current)) {
            return@withLock current
        }
        teardownProcessLocked()

        val apkPath = context.applicationInfo.sourceDir
        if (apkPath.isNullOrBlank()) {
            lastError = "APK path unavailable"
            return@withLock null
        }
        val authority = "${context.packageName}.freeform.bridge"
        val token = UUID.randomUUID().toString()
        val deferred = GameDeckFreeformProvider.expectHandshake(token)

        val escapedApk = apkPath.replace("'", "'\\''")
        val appProcessBin = if (java.io.File("/system/bin/app_process64").exists()) {
            "/system/bin/app_process64"
        } else {
            "/system/bin/app_process"
        }
        val cmd = "CLASSPATH='$escapedApk' $appProcessBin /system/bin " +
            "${GameDeckFreeformRoot::class.java.name} '$authority' '$token'"

        val proc = runCatching {
            ProcessBuilder("su", "-c", cmd)
                .redirectErrorStream(true)
                .start()
        }.getOrElse { err ->
            GameDeckFreeformProvider.clearHandshake(token)
            lastError = err.message ?: "Failed to start root helper"
            return@withLock null
        }
        rootProcess = proc

        val logLines = StringBuilder()
        scope.launch {
            runCatching {
                BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        val l = line ?: continue
                        if (logLines.length < 600) {
                            logLines.append(l).append('\n')
                        }
                        Log.e(TAG, "[root] $l")
                    }
                }
            }
            if (!deferred.isCompleted) {
                deferred.complete(null)
            }
        }

        val binder = withTimeoutOrNull(HANDSHAKE_TIMEOUT_MS) {
            deferred.await()
        }
        if (binder == null || !binder.isBinderAlive) {
            GameDeckFreeformProvider.clearHandshake(token)
            lastError = logLines.toString().trim().ifEmpty { "Handshake timeout" }
            Log.e(TAG, "Root helper handshake failed: $lastError")
            teardownProcessLocked()
            return@withLock null
        }

        runCatching { binder.linkToDeath(deathRecipient, 0) }
        remoteBinder = binder
        lastError = null
        binder
    }

    suspend fun createDisplay(
        width: Int,
        height: Int,
        dpi: Int,
        surface: Surface
    ): Int = withContext(Dispatchers.IO) {
        val binder = ensureConnected() ?: return@withContext -1
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(FreeformIpc.DESCRIPTOR)
            data.writeInt(width)
            data.writeInt(height)
            data.writeInt(dpi)
            surface.writeToParcel(data, 0)
            if (!binder.transact(FreeformIpc.TX_CREATE_DISPLAY, data, reply, 0)) {
                lastError = "createDisplay transact failed"
                return@withContext -1
            }
            reply.readException()
            val displayId = reply.readInt()
            val err = reply.readString()
            if (displayId < 0) {
                lastError = err ?: "createDisplay returned -1"
                Log.e(TAG, "createDisplay failed: $lastError")
            }
            displayId
        } catch (t: Throwable) {
            lastError = t.message
            Log.w(TAG, "createDisplay exception: ${t.message}")
            -1
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    suspend fun resizeDisplay(displayId: Int, width: Int, height: Int, dpi: Int): Boolean =
        withContext(Dispatchers.IO) {
            val binder = remoteBinder ?: return@withContext false
            if (!binder.isBinderAlive) return@withContext false
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                data.writeInterfaceToken(FreeformIpc.DESCRIPTOR)
                data.writeInt(displayId)
                data.writeInt(width)
                data.writeInt(height)
                data.writeInt(dpi)
                if (!binder.transact(FreeformIpc.TX_RESIZE_DISPLAY, data, reply, 0)) {
                    return@withContext false
                }
                reply.readException()
                reply.readInt() == 1
            } catch (_: Throwable) {
                false
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

    suspend fun setDisplaySurface(displayId: Int, surface: Surface?): Boolean =
        withContext(Dispatchers.IO) {
            val binder = remoteBinder ?: return@withContext false
            if (!binder.isBinderAlive) return@withContext false
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                data.writeInterfaceToken(FreeformIpc.DESCRIPTOR)
                data.writeInt(displayId)
                if (surface != null && surface.isValid) {
                    data.writeInt(1)
                    surface.writeToParcel(data, 0)
                } else {
                    data.writeInt(0)
                }
                if (!binder.transact(FreeformIpc.TX_SET_SURFACE, data, reply, 0)) {
                    return@withContext false
                }
                reply.readException()
                reply.readInt() == 1
            } catch (_: Throwable) {
                false
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

    suspend fun releaseDisplay(displayId: Int) = withContext(Dispatchers.IO) {
        val binder = remoteBinder ?: return@withContext
        if (!binder.isBinderAlive) return@withContext
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(FreeformIpc.DESCRIPTOR)
            data.writeInt(displayId)
            binder.transact(FreeformIpc.TX_RELEASE_DISPLAY, data, reply, 0)
            reply.readException()
        } catch (_: Throwable) {
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    suspend fun launchAppOnDisplay(
        displayId: Int,
        packageName: String,
        componentName: String
    ): Boolean = withContext(Dispatchers.IO) {
        val binder = remoteBinder ?: return@withContext false
        if (!binder.isBinderAlive) return@withContext false
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(FreeformIpc.DESCRIPTOR)
            data.writeInt(displayId)
            data.writeString(packageName)
            data.writeString(componentName)
            if (!binder.transact(FreeformIpc.TX_LAUNCH_APP, data, reply, 0)) {
                return@withContext false
            }
            reply.readException()
            val ok = reply.readInt() == 1
            val err = reply.readString()
            if (!ok) {
                lastError = err
                Log.w(TAG, "launchAppOnDisplay failed: $err")
            }
            ok
        } catch (t: Throwable) {
            lastError = t.message
            false
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    fun injectMotionEvent(displayId: Int, event: MotionEvent) {
        val binder = remoteBinder ?: return
        if (!binder.isBinderAlive) return
        val data = Parcel.obtain()
        try {
            data.writeInterfaceToken(FreeformIpc.DESCRIPTOR)
            data.writeInt(displayId)
            event.writeToParcel(data, 0)
            binder.transact(FreeformIpc.TX_INJECT_MOTION, data, null, IBinder.FLAG_ONEWAY)
        } catch (_: Throwable) {
        } finally {
            data.recycle()
        }
    }

    fun injectTouchSlot(action: StepAction, callerKey: Int, fx: Float, fy: Float, rotation: Int) {
        val binder = remoteBinder ?: return
        if (!binder.isBinderAlive) return
        val data = Parcel.obtain()
        try {
            data.writeInterfaceToken(FreeformIpc.DESCRIPTOR)
            data.writeInt(action.ordinal)
            data.writeInt(callerKey)
            data.writeFloat(fx)
            data.writeFloat(fy)
            data.writeInt(rotation)
            binder.transact(FreeformIpc.TX_INJECT_TOUCH_SLOT, data, null, IBinder.FLAG_ONEWAY)
        } catch (_: Throwable) {
        } finally {
            data.recycle()
        }
    }

    fun releaseTouchSlots() {
        val binder = remoteBinder ?: return
        if (!binder.isBinderAlive) return
        val data = Parcel.obtain()
        try {
            data.writeInterfaceToken(FreeformIpc.DESCRIPTOR)
            binder.transact(FreeformIpc.TX_RELEASE_TOUCH_SLOTS, data, null, IBinder.FLAG_ONEWAY)
        } catch (_: Throwable) {
        } finally {
            data.recycle()
        }
    }

    fun injectKeyCode(displayId: Int, keyCode: Int) {
        val binder = remoteBinder ?: return
        if (!binder.isBinderAlive) return
        val data = Parcel.obtain()
        try {
            data.writeInterfaceToken(FreeformIpc.DESCRIPTOR)
            data.writeInt(displayId)
            data.writeInt(keyCode)
            binder.transact(FreeformIpc.TX_INJECT_KEY, data, null, IBinder.FLAG_ONEWAY)
        } catch (_: Throwable) {
        } finally {
            data.recycle()
        }
    }

    val isConnected: Boolean
        get() = remoteBinder?.isBinderAlive == true

    @Volatile
    private var activeTouchCallbackBinder: Binder? = null

    /**
     * Starts unbuffered kernel `/dev/input/event*` capture inside the root helper process.
     * Returns `null` on success or a diagnostic error key (`"root"` / `"device"` / detail).
     */
    suspend fun startTouchCapture(onRawTouch: (RawTouch) -> Unit): String? =
        withContext(Dispatchers.IO) {
            val binder = ensureConnected() ?: return@withContext "root"
            val callback = object : Binder() {
                override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
                    if (code == FreeformIpc.TX_ON_RAW_TOUCH) {
                        data.enforceInterface(FreeformIpc.TOUCH_CALLBACK_DESCRIPTOR)
                        val actionOrd = data.readInt()
                        val slot = data.readInt()
                        val nx = data.readFloat()
                        val ny = data.readFloat()
                        val timeMs = data.readLong()
                        val action = StepAction.entries.getOrElse(actionOrd) { StepAction.MOVE }
                        onRawTouch(RawTouch(action, slot, nx, ny, timeMs))
                        return true
                    }
                    return super.onTransact(code, data, reply, flags)
                }
            }
            activeTouchCallbackBinder = callback
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                data.writeInterfaceToken(FreeformIpc.DESCRIPTOR)
                data.writeStrongBinder(callback)
                if (!binder.transact(FreeformIpc.TX_START_TOUCH_CAPTURE, data, reply, 0)) {
                    activeTouchCallbackBinder = null
                    return@withContext "root"
                }
                reply.readException()
                val ok = reply.readInt() == 1
                val err = reply.readString()
                if (ok) null else (err ?: "device")
            } catch (t: Throwable) {
                activeTouchCallbackBinder = null
                Log.w(TAG, "startTouchCapture failed: ${t.message}")
                "root"
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

    fun stopTouchCapture() {
        activeTouchCallbackBinder = null
        val binder = remoteBinder ?: return
        if (!binder.isBinderAlive) return
        val data = Parcel.obtain()
        try {
            data.writeInterfaceToken(FreeformIpc.DESCRIPTOR)
            binder.transact(FreeformIpc.TX_STOP_TOUCH_CAPTURE, data, null, IBinder.FLAG_ONEWAY)
        } catch (_: Throwable) {
        } finally {
            data.recycle()
        }
    }

    fun shutdown() {
        stopTouchCapture()
        val binder = remoteBinder
        remoteBinder = null
        if (binder != null && binder.isBinderAlive) {
            val data = Parcel.obtain()
            try {
                data.writeInterfaceToken(FreeformIpc.DESCRIPTOR)
                binder.transact(FreeformIpc.TX_SHUTDOWN, data, null, IBinder.FLAG_ONEWAY)
            } catch (_: Throwable) {
            } finally {
                data.recycle()
            }
            runCatching { binder.unlinkToDeath(deathRecipient, 0) }
        }
        runCatching { rootProcess?.destroy() }
        rootProcess = null
    }

    private fun pingBinder(binder: IBinder): Boolean {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(FreeformIpc.DESCRIPTOR)
            binder.transact(FreeformIpc.TX_PING, data, reply, 0) && run {
                reply.readException()
                reply.readInt() == 1
            }
        } catch (_: Throwable) {
            false
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    private fun teardownProcessLocked() {
        remoteBinder?.let { b ->
            runCatching { b.unlinkToDeath(deathRecipient, 0) }
        }
        remoteBinder = null
        runCatching { rootProcess?.destroyForcibly() }
        rootProcess = null
    }
}
