package com.luminatweaks.gamedeck

import android.content.AttributionSource
import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.Process
import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import androidx.annotation.Keep
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

@Keep
object GameDeckFreeformRoot {

    private const val VD_FLAG_PUBLIC = 1 shl 0
    private const val VD_FLAG_PRESENTATION = 1 shl 1
    private const val VD_FLAG_OWN_CONTENT_ONLY = 1 shl 3
    private const val VD_FLAG_SUPPORTS_TOUCH = 1 shl 6
    private const val VD_FLAG_DESTROY_CONTENT_ON_REMOVAL = 1 shl 8
    private const val VD_FLAG_TRUSTED = 1 shl 10
    private const val VD_FLAG_ALWAYS_UNLOCKED = 1 shl 12
    private const val VD_FLAG_OWN_FOCUS = 1 shl 14

    private val displays = ConcurrentHashMap<Int, VirtualDisplay>()
    private val surfaces = ConcurrentHashMap<Int, Surface>()

    private var systemContext: Context? = null
    private var displayManager: DisplayManager? = null
    private var mainHandler: Handler? = null

    private val inputLock = Any()
    private var setDisplayIdMethod: Method? = null
    private var inputInjectorTarget: Any? = null
    private var injectInputEventMethod: Method? = null

    @Keep
    @JvmStatic
    fun main(args: Array<String>) {
        if (args.size < 2) {
            System.err.println("Usage: GameDeckFreeformRoot <authority> <token>")
            exitProcess(1)
        }
        val authority = args[0]
        val token = args[1]

        bypassHiddenApi()

        @Suppress("DEPRECATION")
        Looper.prepareMainLooper()
        mainHandler = Handler(Looper.getMainLooper())

        val ctx = initSystemContext()
        if (ctx == null) {
            System.err.println("Failed to obtain systemContext")
            exitProcess(2)
        }
        systemContext = ctx
        displayManager = ctx.getSystemService(DisplayManager::class.java)
        initInputInjection(ctx)

        val rootBinder = RootBridgeBinder()
        val extras = Bundle().apply {
            putBinder(FreeformIpc.KEY_BRIDGE_BINDER, rootBinder)
        }
        val reply = callProviderExternal(
            authority = authority,
            method = FreeformIpc.METHOD_HANDSHAKE,
            arg = token,
            extras = extras
        )

        if (reply == null) {
            exitProcess(3)
        }

        val appToken = reply.getBinder(FreeformIpc.KEY_APP_TOKEN)
        if (appToken != null) {
            runCatching {
                appToken.linkToDeath({
                    releaseTouchSlots()
                    cleanupAllDisplays()
                    exitProcess(0)
                }, 0)
            }
        }

        Looper.loop()
    }

    private fun callProviderExternal(
        authority: String,
        method: String,
        arg: String,
        extras: Bundle
    ): Bundle? {
        val iam = getActivityManagerService()
        if (iam == null) {
            System.err.println("Failed to obtain IActivityManager")
            return null
        }
        val userId = getCurrentUserId()
        val holderToken = Binder()
        var acquired = false
        try {
            val holder = acquireExternalProvider(iam, authority, userId, holderToken)
            if (holder == null) {
                System.err.println("getContentProviderExternal returned null for $authority")
                return null
            }
            acquired = true
            val provider = holder.javaClass.getField("provider").get(holder)
            if (provider == null) {
                System.err.println("ContentProviderHolder.provider is null for $authority")
                return null
            }
            return invokeIContentProviderCall(provider, authority, method, arg, extras)
        } catch (t: Throwable) {
            val cause = (t as? java.lang.reflect.InvocationTargetException)?.targetException ?: t
            System.err.println("Handshake call failed: ${cause.javaClass.simpleName}: ${cause.message}")
            return null
        } finally {
            if (acquired) {
                releaseExternalProvider(iam, authority, holderToken, userId)
            }
        }
    }

    private fun getActivityManagerService(): Any? {
        runCatching {
            val amClass = Class.forName("android.app.ActivityManager")
            val svc = amClass.getMethod("getService").invoke(null)
            if (svc != null) return svc
        }
        return runCatching {
            val sm = Class.forName("android.os.ServiceManager")
            val binder = sm.getMethod("getService", String::class.java).invoke(null, "activity") as? IBinder
                ?: return null
            val stub = Class.forName("android.app.IActivityManager\$Stub")
            stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
        }.getOrNull()
    }

    private fun getCurrentUserId(): Int {
        return runCatching {
            val amClass = Class.forName("android.app.ActivityManager")
            (amClass.getMethod("getCurrentUser").invoke(null) as? Int) ?: 0
        }.getOrDefault(0)
    }

    private fun acquireExternalProvider(
        iam: Any,
        authority: String,
        userId: Int,
        token: IBinder
    ): Any? {
        val cls = iam.javaClass
        val m4 = runCatching {
            cls.getMethod(
                "getContentProviderExternal",
                String::class.java,
                Int::class.javaPrimitiveType,
                IBinder::class.java,
                String::class.java
            )
        }.getOrNull()
        if (m4 != null) {
            return m4.invoke(iam, authority, userId, token, "*lumina*")
        }
        val m3 = cls.getMethod(
            "getContentProviderExternal",
            String::class.java,
            Int::class.javaPrimitiveType,
            IBinder::class.java
        )
        return m3.invoke(iam, authority, userId, token)
    }

    private fun releaseExternalProvider(
        iam: Any,
        authority: String,
        token: IBinder,
        userId: Int
    ) {
        val cls = iam.javaClass
        val releasedAsUser = runCatching {
            val m = cls.getMethod(
                "removeContentProviderExternalAsUser",
                String::class.java,
                IBinder::class.java,
                Int::class.javaPrimitiveType
            )
            m.invoke(iam, authority, token, userId)
            true
        }.getOrDefault(false)
        if (!releasedAsUser) {
            runCatching {
                val m = cls.getMethod(
                    "removeContentProviderExternal",
                    String::class.java,
                    IBinder::class.java
                )
                m.invoke(iam, authority, token)
            }
        }
    }

    private fun invokeIContentProviderCall(
        provider: Any,
        authority: String,
        method: String,
        arg: String,
        extras: Bundle
    ): Bundle? {
        val callingPkg = if (Process.myUid() == Process.ROOT_UID) "root" else "com.android.shell"
        val callMethods = provider.javaClass.methods.filter { it.name == "call" }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mAttr = callMethods.firstOrNull { m ->
                val p = m.parameterTypes
                p.size == 5 &&
                    p[0].name == "android.content.AttributionSource" &&
                    p[1] == String::class.java &&
                    p[2] == String::class.java &&
                    p[3] == String::class.java &&
                    p[4] == Bundle::class.java
            }
            if (mAttr != null) {
                val attrSource = AttributionSource.Builder(Process.myUid())
                    .setPackageName(callingPkg)
                    .build()
                return mAttr.invoke(provider, attrSource, authority, method, arg, extras) as? Bundle
            }
        }

        val m6 = callMethods.firstOrNull { m ->
            val p = m.parameterTypes
            p.size == 6 && p[0] == String::class.java && p[5] == Bundle::class.java
        }
        if (m6 != null) {
            return m6.invoke(provider, callingPkg, null, authority, method, arg, extras) as? Bundle
        }

        val m5 = callMethods.firstOrNull { m ->
            val p = m.parameterTypes
            p.size == 5 && p[0] == String::class.java && p[4] == Bundle::class.java
        }
        if (m5 != null) {
            return m5.invoke(provider, callingPkg, authority, method, arg, extras) as? Bundle
        }

        val m4 = callMethods.firstOrNull { m ->
            val p = m.parameterTypes
            p.size == 4 && p[0] == String::class.java && p[3] == Bundle::class.java
        }
        if (m4 != null) {
            return m4.invoke(provider, callingPkg, method, arg, extras) as? Bundle
        }

        throw NoSuchMethodException("No compatible IContentProvider.call() found")
    }

    private fun bypassHiddenApi() {
        runCatching {
            val vmRuntimeClass = Class.forName("dalvik.system.VMRuntime")
            val getRuntime = vmRuntimeClass.getDeclaredMethod("getRuntime")
            val runtime = getRuntime.invoke(null)
            val setExemptions = vmRuntimeClass.getDeclaredMethod(
                "setHiddenApiExemptions",
                Array<String>::class.java
            )
            setExemptions.invoke(runtime, arrayOf("L"))
        }
    }

    private fun initSystemContext(): Context? {
        return runCatching {
            val atClass = Class.forName("android.app.ActivityThread")
            val systemMain = atClass.getDeclaredMethod("systemMain")
            val thread = systemMain.invoke(null)
            val getSystemContext = atClass.getDeclaredMethod("getSystemContext")
            getSystemContext.invoke(thread) as? Context
        }.onFailure { err ->
            System.err.println("initSystemContext error: ${err.message}")
        }.getOrNull()
    }

    private fun initInputInjection(ctx: Context) {
        setDisplayIdMethod = runCatching {
            InputEvent::class.java.getMethod("setDisplayId", Int::class.javaPrimitiveType)
        }.getOrNull()

        val globalFound = runCatching {
            val cls = Class.forName("android.hardware.input.InputManagerGlobal")
            val inst = cls.getMethod("getInstance").invoke(null)
            val m = cls.getMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType)
            if (inst != null) {
                inputInjectorTarget = inst
                injectInputEventMethod = m
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (globalFound) return

        val serviceFound = runCatching {
            val im = ctx.getSystemService(Context.INPUT_SERVICE)
            if (im != null) {
                val m = im.javaClass.getMethod(
                    "injectInputEvent",
                    InputEvent::class.java,
                    Int::class.javaPrimitiveType
                )
                inputInjectorTarget = im
                injectInputEventMethod = m
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (serviceFound) return

        runCatching {
            val sm = Class.forName("android.os.ServiceManager")
            val binder = sm.getMethod("getService", String::class.java).invoke(null, "input") as? IBinder
                ?: return@runCatching
            val stub = Class.forName("android.hardware.input.IInputManager\$Stub")
            val iim = stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
                ?: return@runCatching
            val m = iim.javaClass.getMethod(
                "injectInputEvent",
                InputEvent::class.java,
                Int::class.javaPrimitiveType
            )
            inputInjectorTarget = iim
            injectInputEventMethod = m
        }
    }

    private fun createVirtualDisplay(
        width: Int,
        height: Int,
        dpi: Int,
        surface: Surface
    ): Pair<Int, String?> {
        val dm = displayManager ?: return -1 to "DisplayManager unavailable"
        val baseFlags = VD_FLAG_PUBLIC or
            VD_FLAG_OWN_CONTENT_ONLY or
            VD_FLAG_SUPPORTS_TOUCH or
            VD_FLAG_DESTROY_CONTENT_ON_REMOVAL

        val flagCandidates = intArrayOf(
            baseFlags or VD_FLAG_TRUSTED or VD_FLAG_ALWAYS_UNLOCKED or VD_FLAG_OWN_FOCUS,
            baseFlags or VD_FLAG_TRUSTED or VD_FLAG_ALWAYS_UNLOCKED,
            baseFlags or VD_FLAG_TRUSTED,
            baseFlags or VD_FLAG_PRESENTATION or VD_FLAG_TRUSTED,
            VD_FLAG_PUBLIC or VD_FLAG_PRESENTATION or VD_FLAG_OWN_CONTENT_ONLY or VD_FLAG_SUPPORTS_TOUCH,
            VD_FLAG_PUBLIC or VD_FLAG_PRESENTATION or VD_FLAG_OWN_CONTENT_ONLY
        )

        var lastErr: String? = null
        for (flags in flagCandidates) {
            try {
                val vd = dm.createVirtualDisplay(
                    "LuminaFreeform",
                    width.coerceAtLeast(240),
                    height.coerceAtLeast(240),
                    dpi.coerceIn(120, 640),
                    surface,
                    flags,
                    null,
                    mainHandler
                )
                if (vd != null) {
                    val id = vd.display?.displayId ?: -1
                    if (id > 0) {
                        displays[id] = vd
                        surfaces[id] = surface
                        return id to null
                    }
                    vd.release()
                }
            } catch (t: Throwable) {
                lastErr = "${t.javaClass.simpleName}: ${t.message}"
            }
        }
        runCatching { surface.release() }
        return -1 to (lastErr ?: "createVirtualDisplay returned null")
    }

    private fun resizeVirtualDisplay(displayId: Int, width: Int, height: Int, dpi: Int): Boolean {
        val vd = displays[displayId] ?: return false
        return runCatching {
            vd.resize(
                width.coerceAtLeast(240),
                height.coerceAtLeast(240),
                dpi.coerceIn(120, 640)
            )
            true
        }.getOrDefault(false)
    }

    private fun setDisplaySurface(displayId: Int, surface: Surface?): Boolean {
        val vd = displays[displayId] ?: return false
        return runCatching {
            val prev = if (surface != null) surfaces.put(displayId, surface) else surfaces.remove(displayId)
            vd.surface = surface
            if (prev != null && prev !== surface) {
                runCatching { prev.release() }
            }
            true
        }.getOrDefault(false)
    }

    private fun releaseVirtualDisplay(displayId: Int) {
        val vd = displays.remove(displayId)
        val surf = surfaces.remove(displayId)
        runCatching { vd?.surface = null }
        runCatching { vd?.release() }
        runCatching { surf?.release() }
    }

    private fun cleanupAllDisplays() {
        val ids = displays.keys.toList()
        for (id in ids) {
            releaseVirtualDisplay(id)
        }
    }

    private fun launchOnDisplay(
        displayId: Int,
        packageName: String,
        componentName: String
    ): Pair<Boolean, String?> {
        if (displayId <= 0) return false to "Invalid displayId"
        val args = mutableListOf(
            "/system/bin/am",
            "start",
            "--user", "current",
            "--display", displayId.toString(),
            "--windowingMode", "1",
            "-f", "0x18000000"
        )
        if (componentName.isNotBlank()) {
            args.add("-n")
            args.add(componentName)
        } else {
            args.add("-a")
            args.add("android.intent.action.MAIN")
            args.add("-c")
            args.add("android.intent.category.LAUNCHER")
            args.add(packageName)
        }
        return runCatching {
            val proc = ProcessBuilder(args).redirectErrorStream(true).start()
            val finished = proc.waitFor(5, TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                return false to "am start timeout"
            }
            val output = proc.inputStream.bufferedReader().use { it.readText() }.trim()
            val ok = proc.exitValue() == 0 &&
                !output.contains("Error:", ignoreCase = true) &&
                !output.contains("Exception", ignoreCase = true)
            ok to if (ok) null else output.ifEmpty { "am start exit=${proc.exitValue()}" }
        }.getOrElse { err ->
            false to err.message
        }
    }

    @Volatile
    private var touchCaptureSessionId = 0

    private val touchCaptureLock = Any()
    private val touchCaptureStreams = ArrayList<java.io.Closeable>()
    private val touchCaptureProcesses = ArrayList<java.lang.Process>()
    private val touchCaptureThreads = ArrayList<Thread>()

    private fun startRootTouchCapture(callback: IBinder): Pair<Boolean, String?> {
        stopRootTouchCapture()
        val listing = runCatching {
            val proc = ProcessBuilder("/system/bin/getevent", "-pl")
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().use { it.readText() }
            proc.waitFor(2, TimeUnit.SECONDS)
            out
        }.getOrDefault("")

        val devices = selectTouchDevices(parseTouchDevices(listing))
        if (devices.isEmpty()) {
            System.err.println("startRootTouchCapture: no touch devices in getevent -pl")
            return false to "device"
        }

        val sessionId: Int
        synchronized(touchCaptureLock) {
            touchCaptureSessionId += 1
            sessionId = touchCaptureSessionId
        }

        runCatching {
            callback.linkToDeath({
                synchronized(touchCaptureLock) {
                    if (touchCaptureSessionId == sessionId) {
                        stopRootTouchCapture()
                    }
                }
            }, 0)
        }

        val emitRaw: (RawTouch) -> Unit = { raw ->
            if (callback.isBinderAlive) {
                val p = Parcel.obtain()
                try {
                    p.writeInterfaceToken(FreeformIpc.TOUCH_CALLBACK_DESCRIPTOR)
                    p.writeInt(raw.action.ordinal)
                    p.writeInt(raw.slot)
                    p.writeFloat(raw.x)
                    p.writeFloat(raw.y)
                    p.writeLong(raw.timeMs)
                    callback.transact(FreeformIpc.TX_ON_RAW_TOUCH, p, null, IBinder.FLAG_ONEWAY)
                } catch (_: Throwable) {
                } finally {
                    p.recycle()
                }
            }
        }

        val is64 = Process.is64Bit()
        var startedCount = 0

        synchronized(touchCaptureLock) {
            for (dev in devices) {
                val fis = runCatching { java.io.FileInputStream(dev.path) }.getOrNull()
                if (fis != null) {
                    touchCaptureStreams.add(fis)
                    val parser = EvdevBinaryParser(dev, is64Bit = is64, emit = emitRaw)
                    val stride = if (is64) 24 else 16
                    val t = Thread({
                        val buf = ByteArray(stride * 32)
                        try {
                            while (touchCaptureSessionId == sessionId && !Thread.currentThread().isInterrupted) {
                                val n = fis.read(buf)
                                if (n <= 0) break
                                if (touchCaptureSessionId == sessionId) {
                                    parser.feed(buf, n)
                                }
                            }
                        } catch (_: Throwable) {
                        } finally {
                            runCatching { fis.close() }
                        }
                    }, "lumina-evdev-${dev.path.substringAfterLast('/')}").apply {
                        isDaemon = true
                        start()
                    }
                    touchCaptureThreads.add(t)
                    startedCount += 1
                } else {
                    // Fallback: allocate PTY via `script` so getevent flushes every line immediately
                    val proc = runCatching {
                        ProcessBuilder(
                            "/system/bin/sh",
                            "-c",
                            "exec script -q -c \"getevent -lt '${dev.path}'\" /dev/null"
                        ).redirectErrorStream(true).start()
                    }.getOrNull()
                    if (proc != null) {
                        touchCaptureProcesses.add(proc)
                        val parser = GetEventParser(dev, rotation = { 0 }, emit = emitRaw)
                        val t = Thread({
                            try {
                                proc.inputStream.bufferedReader().use { reader ->
                                    var line = reader.readLine()
                                    while (line != null && touchCaptureSessionId == sessionId) {
                                        parser.feed(line)
                                        line = reader.readLine()
                                    }
                                }
                            } catch (_: Throwable) {
                            } finally {
                                runCatching { proc.destroyForcibly() }
                            }
                        }, "lumina-pty-${dev.path.substringAfterLast('/')}").apply {
                            isDaemon = true
                            start()
                        }
                        touchCaptureThreads.add(t)
                        startedCount += 1
                    }
                }
            }
        }

        if (startedCount == 0) {
            System.err.println("startRootTouchCapture: failed to open ${devices.map { it.path }}")
            return false to "root"
        }
        return true to null
    }

    private fun stopRootTouchCapture() {
        synchronized(touchCaptureLock) {
            touchCaptureSessionId += 1
            touchCaptureStreams.forEach { runCatching { it.close() } }
            touchCaptureStreams.clear()
            touchCaptureProcesses.forEach { runCatching { it.destroyForcibly() } }
            touchCaptureProcesses.clear()
            touchCaptureThreads.forEach { runCatching { it.interrupt() } }
            touchCaptureThreads.clear()
        }
    }

    private val slotLock = Any()
    private var slotProbed = false
    private var slotStream: java.io.FileOutputStream? = null
    private var slotBuilder: EvdevSlotFrameBuilder? = null
    private var slotReader: java.io.FileInputStream? = null

    private val fallbackSender: MultiPointerMotionSender by lazy {
        MultiPointerMotionSender(
            screenW = { realDisplaySize().first },
            screenH = { realDisplaySize().second },
            sink = { ev ->
                ev.source = InputDevice.SOURCE_TOUCHSCREEN
                injectEvent(android.view.Display.DEFAULT_DISPLAY, ev)
            }
        )
    }

    private fun realDisplaySize(): Pair<Int, Int> {
        val d = displayManager?.getDisplay(android.view.Display.DEFAULT_DISPLAY)
        val pt = android.graphics.Point()
        @Suppress("DEPRECATION")
        d?.getRealSize(pt)
        return if (pt.x > 0 && pt.y > 0) pt.x to pt.y else 1080 to 2400
    }

    /** Opens the primary touchscreen for writing; must be called with [slotLock] held. */
    private fun ensureSlotStream(): Boolean {
        if (slotStream != null) return true
        if (slotProbed) return false
        slotProbed = true
        val listing = runCatching {
            val proc = ProcessBuilder("/system/bin/getevent", "-pl").redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader().use { it.readText() }
            proc.waitFor(2, TimeUnit.SECONDS)
            out
        }.getOrDefault("")
        val dev = selectTouchDevices(parseTouchDevices(listing))
            .firstOrNull { it.hasMtSlot && it.maxSlot >= 3 } ?: return false
        val out = runCatching { java.io.FileOutputStream(dev.path) }.getOrNull() ?: return false
        val builder = EvdevSlotFrameBuilder(dev, Process.is64Bit())
        val input = runCatching { java.io.FileInputStream(dev.path) }.getOrNull()
        slotStream = out
        slotBuilder = builder
        slotReader = input
        if (input != null) {
            val stride = if (Process.is64Bit()) 24 else 16
            Thread({
                val buf = ByteArray(stride * 32)
                try {
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        builder.observeHardwareBytes(buf, n)
                    }
                } catch (_: Throwable) {
                }
            }, "lumina-slot-observer").apply { isDaemon = true; start() }
        }
        return true
    }

    private fun injectTouchSlot(actionOrd: Int, key: Int, fx: Float, fy: Float, rotation: Int) {
        val action = StepAction.entries.getOrElse(actionOrd) { StepAction.MOVE }
        synchronized(slotLock) {
            if (ensureSlotStream()) {
                val b = slotBuilder
                val packet = when (action) {
                    StepAction.DOWN -> b?.buildDown(key, fx, fy, rotation)
                    StepAction.MOVE -> b?.buildMove(key, fx, fy, rotation)
                    StepAction.UP -> b?.buildUp(key)
                }
                if (packet != null) {
                    val ok = runCatching { slotStream?.write(packet); slotStream?.flush() }.isSuccess
                    if (ok) return
                    runCatching { slotStream?.close() }
                    slotStream = null
                    System.err.println("evdev slot write failed; using MotionEvent fallback")
                } else if (b != null) {
                    return
                }
            }
        }
        when (action) {
            StepAction.DOWN -> fallbackSender.down(key, fx, fy)
            StepAction.MOVE -> fallbackSender.move(key, fx, fy)
            StepAction.UP -> fallbackSender.up(key)
        }
    }

    private fun releaseTouchSlots() {
        synchronized(slotLock) {
            slotBuilder?.buildReleaseAll()?.let { pkt ->
                runCatching { slotStream?.write(pkt); slotStream?.flush() }
            }
        }
        fallbackSender.releaseAll()
    }

    private fun injectEvent(displayId: Int, event: InputEvent) {
        val target = inputInjectorTarget
        val method = injectInputEventMethod
        if (target == null || method == null) {
            System.err.println("injectEvent: inputInjectorTarget unavailable")
            return
        }
        synchronized(inputLock) {
            runCatching {
                setDisplayIdMethod?.invoke(event, displayId)
                method.invoke(target, event, 0)
            }.onFailure { err ->
                val cause = (err as? java.lang.reflect.InvocationTargetException)?.targetException ?: err
                System.err.println("injectEvent failed: ${cause.javaClass.simpleName}: ${cause.message}")
            }
        }
    }

    private fun injectKey(displayId: Int, keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        val down = KeyEvent(
            now, now, KeyEvent.ACTION_DOWN, keyCode, 0, 0,
            -1, 0, 0, InputDevice.SOURCE_KEYBOARD
        )
        val up = KeyEvent(
            now, now + 15L, KeyEvent.ACTION_UP, keyCode, 0, 0,
            -1, 0, 0, InputDevice.SOURCE_KEYBOARD
        )
        injectEvent(displayId, down)
        injectEvent(displayId, up)
    }

    private class RootBridgeBinder : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            return when (code) {
                FreeformIpc.TX_PING -> {
                    data.enforceInterface(FreeformIpc.DESCRIPTOR)
                    reply?.writeNoException()
                    reply?.writeInt(1)
                    true
                }
                FreeformIpc.TX_CREATE_DISPLAY -> {
                    data.enforceInterface(FreeformIpc.DESCRIPTOR)
                    val w = data.readInt()
                    val h = data.readInt()
                    val dpi = data.readInt()
                    val surface = Surface.CREATOR.createFromParcel(data)
                    val (displayId, err) = createVirtualDisplay(w, h, dpi, surface)
                    reply?.writeNoException()
                    reply?.writeInt(displayId)
                    reply?.writeString(err)
                    true
                }
                FreeformIpc.TX_RESIZE_DISPLAY -> {
                    data.enforceInterface(FreeformIpc.DESCRIPTOR)
                    val displayId = data.readInt()
                    val w = data.readInt()
                    val h = data.readInt()
                    val dpi = data.readInt()
                    val ok = resizeVirtualDisplay(displayId, w, h, dpi)
                    reply?.writeNoException()
                    reply?.writeInt(if (ok) 1 else 0)
                    true
                }
                FreeformIpc.TX_SET_SURFACE -> {
                    data.enforceInterface(FreeformIpc.DESCRIPTOR)
                    val displayId = data.readInt()
                    val hasSurface = data.readInt() != 0
                    val surface = if (hasSurface) Surface.CREATOR.createFromParcel(data) else null
                    val ok = setDisplaySurface(displayId, surface)
                    reply?.writeNoException()
                    reply?.writeInt(if (ok) 1 else 0)
                    true
                }
                FreeformIpc.TX_RELEASE_DISPLAY -> {
                    data.enforceInterface(FreeformIpc.DESCRIPTOR)
                    val displayId = data.readInt()
                    releaseVirtualDisplay(displayId)
                    reply?.writeNoException()
                    true
                }
                FreeformIpc.TX_LAUNCH_APP -> {
                    data.enforceInterface(FreeformIpc.DESCRIPTOR)
                    val displayId = data.readInt()
                    val pkg = data.readString().orEmpty()
                    val comp = data.readString().orEmpty()
                    val (ok, err) = launchOnDisplay(displayId, pkg, comp)
                    reply?.writeNoException()
                    reply?.writeInt(if (ok) 1 else 0)
                    reply?.writeString(err)
                    true
                }
                FreeformIpc.TX_INJECT_MOTION -> {
                    data.enforceInterface(FreeformIpc.DESCRIPTOR)
                    val displayId = data.readInt()
                    val event = MotionEvent.CREATOR.createFromParcel(data)
                    try {
                        event.source = InputDevice.SOURCE_TOUCHSCREEN
                        injectEvent(displayId, event)
                    } finally {
                        event.recycle()
                    }
                    true
                }
                FreeformIpc.TX_INJECT_KEY -> {
                    data.enforceInterface(FreeformIpc.DESCRIPTOR)
                    val displayId = data.readInt()
                    val keyCode = data.readInt()
                    injectKey(displayId, keyCode)
                    true
                }
                FreeformIpc.TX_START_TOUCH_CAPTURE -> {
                    data.enforceInterface(FreeformIpc.DESCRIPTOR)
                    val callback = data.readStrongBinder()
                    val (ok, err) = startRootTouchCapture(callback)
                    reply?.writeNoException()
                    reply?.writeInt(if (ok) 1 else 0)
                    reply?.writeString(err)
                    true
                }
                FreeformIpc.TX_STOP_TOUCH_CAPTURE -> {
                    data.enforceInterface(FreeformIpc.DESCRIPTOR)
                    stopRootTouchCapture()
                    true
                }
                FreeformIpc.TX_INJECT_TOUCH_SLOT -> {
                    data.enforceInterface(FreeformIpc.DESCRIPTOR)
                    val a = data.readInt()
                    val k = data.readInt()
                    val x = data.readFloat()
                    val y = data.readFloat()
                    val r = data.readInt()
                    injectTouchSlot(a, k, x, y, r)
                    true
                }
                FreeformIpc.TX_RELEASE_TOUCH_SLOTS -> {
                    data.enforceInterface(FreeformIpc.DESCRIPTOR)
                    releaseTouchSlots()
                    true
                }
                FreeformIpc.TX_SHUTDOWN -> {
                    data.enforceInterface(FreeformIpc.DESCRIPTOR)
                    releaseTouchSlots()
                    stopRootTouchCapture()
                    cleanupAllDisplays()
                    mainHandler?.post { exitProcess(0) }
                    true
                }
                else -> super.onTransact(code, data, reply, flags)
            }
        }
    }
}
