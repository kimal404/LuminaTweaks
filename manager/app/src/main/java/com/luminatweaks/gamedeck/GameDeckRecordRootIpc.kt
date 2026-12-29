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
import java.io.BufferedReader
import java.io.File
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

internal object RecordRootIpc {
    const val DESCRIPTOR = "com.luminatweaks.gamedeck.IRecordRoot"
    const val METHOD_HANDSHAKE = "record_handshake"
    const val KEY_BRIDGE_BINDER = "record_bridge"
    const val KEY_APP_TOKEN = "record_app_token"

    const val TX_PING = IBinder.FIRST_CALL_TRANSACTION + 0
    const val TX_START_SESSION = IBinder.FIRST_CALL_TRANSACTION + 1
    const val TX_SET_PAUSED = IBinder.FIRST_CALL_TRANSACTION + 2
    const val TX_STOP_SESSION = IBinder.FIRST_CALL_TRANSACTION + 3
    const val TX_GET_STATS = IBinder.FIRST_CALL_TRANSACTION + 4
    const val TX_SHUTDOWN = IBinder.FIRST_CALL_TRANSACTION + 5
}

internal data class RecordRootStartResult(
    val ok: Boolean,
    val actualFps: Int = 0,
    val internalAudioOk: Boolean = false,
    val micAudioOk: Boolean = false,
    val encoderName: String = "",
    val error: String? = null
)

internal data class RecordRootStopResult(
    val ok: Boolean,
    val videoFrames: Long = 0L,
    val audioFrames: Long = 0L,
    val bytes: Long = 0L,
    val rotation: Int = 0,
    val error: String? = null
)

class GameDeckRecordProvider : ContentProvider() {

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
        if (method != RecordRootIpc.METHOD_HANDSHAKE) return null
        if (Binder.getCallingUid() != 0) {
            throw SecurityException("Root caller required")
        }
        val expected = pendingToken.get()
        if (expected.isNullOrBlank() || arg != expected) {
            throw SecurityException("Invalid record handshake token")
        }
        val binder = extras?.getBinder(RecordRootIpc.KEY_BRIDGE_BINDER) ?: return null
        pendingToken.compareAndSet(expected, null)
        pendingDeferred.getAndSet(null)?.complete(binder)
        return Bundle().apply {
            putBinder(RecordRootIpc.KEY_APP_TOKEN, appDeathBinder)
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

internal class GameDeckRecordRootClient(private val context: Context) {

    companion object {
        private const val TAG = "GameDeckRecordRoot"
        private const val HANDSHAKE_TIMEOUT_MS = 5_000L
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
        val authority = "${context.packageName}.record.bridge"
        val token = UUID.randomUUID().toString()
        val deferred = GameDeckRecordProvider.expectHandshake(token)

        val escapedApk = apkPath.replace("'", "'\\''")
        val appProcessBin = if (File("/system/bin/app_process64").exists()) {
            "/system/bin/app_process64"
        } else {
            "/system/bin/app_process"
        }
        val cmd = "CLASSPATH='$escapedApk' $appProcessBin /system/bin " +
            "${GameDeckRecordRootEngine::class.java.name} '$authority' '$token'"

        val proc = runCatching {
            ProcessBuilder("su", "-c", cmd)
                .redirectErrorStream(true)
                .start()
        }.getOrElse { err ->
            GameDeckRecordProvider.clearHandshake(token)
            lastError = err.message ?: "Failed to start root record engine"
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
                        if (logLines.length < 1000) {
                            logLines.append(l).append('\n')
                        }
                        Log.i(TAG, "[engine] $l")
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
            GameDeckRecordProvider.clearHandshake(token)
            lastError = logLines.toString().trim().ifEmpty { "Handshake timeout" }
            Log.e(TAG, "Root record engine handshake failed: $lastError")
            teardownProcessLocked()
            return@withLock null
        }

        runCatching { binder.linkToDeath(deathRecipient, 0) }
        remoteBinder = binder
        lastError = null
        binder
    }

    suspend fun startSession(
        width: Int,
        height: Int,
        fps: Int,
        bitrateBps: Int,
        audioModeKey: String,
        outputPath: String
    ): RecordRootStartResult = withContext(Dispatchers.IO) {
        val binder = ensureConnected()
            ?: return@withContext RecordRootStartResult(ok = false, error = lastError ?: "Engine unavailable")
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(RecordRootIpc.DESCRIPTOR)
            data.writeInt(width)
            data.writeInt(height)
            data.writeInt(fps)
            data.writeInt(bitrateBps)
            data.writeString(audioModeKey)
            data.writeString(outputPath)
            val ok = binder.transact(RecordRootIpc.TX_START_SESSION, data, reply, 0)
            if (!ok) {
                return@withContext RecordRootStartResult(ok = false, error = "IPC start failed")
            }
            reply.readException()
            val started = reply.readInt() != 0
            val actualFps = reply.readInt()
            val internalOk = reply.readInt() != 0
            val micOk = reply.readInt() != 0
            val encoderName = reply.readString().orEmpty()
            val err = reply.readString()
            RecordRootStartResult(
                ok = started,
                actualFps = actualFps,
                internalAudioOk = internalOk,
                micAudioOk = micOk,
                encoderName = encoderName,
                error = err
            )
        } catch (e: Exception) {
            Log.e(TAG, "startSession failed", e)
            RecordRootStartResult(ok = false, error = e.message ?: "startSession error")
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    suspend fun setPaused(paused: Boolean): Boolean = withContext(Dispatchers.IO) {
        val binder = remoteBinder ?: return@withContext false
        if (!binder.isBinderAlive) return@withContext false
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(RecordRootIpc.DESCRIPTOR)
            data.writeInt(if (paused) 1 else 0)
            if (!binder.transact(RecordRootIpc.TX_SET_PAUSED, data, reply, 0)) return@withContext false
            reply.readException()
            reply.readInt() != 0
        } catch (e: Exception) {
            Log.w(TAG, "setPaused failed: ${e.message}")
            false
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    suspend fun stopSession(): RecordRootStopResult = withContext(Dispatchers.IO) {
        val binder = remoteBinder
            ?: return@withContext RecordRootStopResult(ok = false, error = "Engine disconnected")
        if (!binder.isBinderAlive) {
            return@withContext RecordRootStopResult(ok = false, error = "Engine died")
        }
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(RecordRootIpc.DESCRIPTOR)
            val ok = binder.transact(RecordRootIpc.TX_STOP_SESSION, data, reply, 0)
            if (!ok) {
                return@withContext RecordRootStopResult(ok = false, error = "IPC stop failed")
            }
            reply.readException()
            val stopped = reply.readInt() != 0
            val videoFrames = reply.readLong()
            val audioFrames = reply.readLong()
            val bytes = reply.readLong()
            val rotation = reply.readInt()
            val err = reply.readString()
            RecordRootStopResult(
                ok = stopped,
                videoFrames = videoFrames,
                audioFrames = audioFrames,
                bytes = bytes,
                rotation = rotation,
                error = err
            )
        } catch (e: Exception) {
            Log.e(TAG, "stopSession failed", e)
            RecordRootStopResult(ok = false, error = e.message ?: "stopSession error")
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    suspend fun shutdown() = withContext(Dispatchers.IO) {
        connectMutex.withLock {
            val binder = remoteBinder
            if (binder != null && binder.isBinderAlive) {
                val data = Parcel.obtain()
                val reply = Parcel.obtain()
                try {
                    data.writeInterfaceToken(RecordRootIpc.DESCRIPTOR)
                    binder.transact(RecordRootIpc.TX_SHUTDOWN, data, reply, IBinder.FLAG_ONEWAY)
                } catch (_: Exception) {
                } finally {
                    reply.recycle()
                    data.recycle()
                }
            }
            teardownProcessLocked()
        }
    }

    private fun pingBinder(binder: IBinder): Boolean {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(RecordRootIpc.DESCRIPTOR)
            if (!binder.transact(RecordRootIpc.TX_PING, data, reply, 0)) return false
            reply.readException()
            reply.readInt() == 1
        } catch (_: Exception) {
            false
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    private fun teardownProcessLocked() {
        val old = remoteBinder
        if (old != null) {
            runCatching { old.unlinkToDeath(deathRecipient, 0) }
        }
        remoteBinder = null
        val proc = rootProcess
        rootProcess = null
        if (proc != null) {
            runCatching { proc.destroy() }
        }
    }
}
