package com.luminatweaks.gamedeck

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.net.HttpURLConnection
import java.net.URL
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.ui.component.pressScale
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Controller musik mandiri. Tidak bergantung pada Service/Overlay:
 * kartu memanggil langsung DeckMusic.playPause()/next()/previous()/seekTo().
 *
 * Tiap perintah dicoba bertingkat sampai benar-benar berefek:
 * 1. transportControls  2. tombol media langsung ke sesi  3. root `cmd media_session dispatch`
 * Catatan hasil tiap langkah ditampilkan sebentar di kartu.
 */
object DeckMusic {

    data class Info(
        val title: String = "",
        val artist: String = "",
        val pkg: String? = null,
        val art: Bitmap? = null,
        val playing: Boolean = false,
        val durationMs: Long = 0L,
        val note: String = "",
        val noteStamp: Long = 0L
    )

    private enum class Act(val key: Int, val cmd: String) {
        PLAY(KeyEvent.KEYCODE_MEDIA_PLAY, "play"),
        PAUSE(KeyEvent.KEYCODE_MEDIA_PAUSE, "pause"),
        NEXT(KeyEvent.KEYCODE_MEDIA_NEXT, "next"),
        PREV(KeyEvent.KEYCODE_MEDIA_PREVIOUS, "previous")
    }

    private data class Snap(val title: String, val playing: Boolean, val pos: Long)

    private val _state = MutableStateFlow(Info())
    val state: StateFlow<Info> = _state.asStateFlow()

    private val main = Handler(Looper.getMainLooper())
    private var appCtx: Context? = null
    private var started = false
    private var controller: MediaController? = null
    private var lastArtSrc: Bitmap? = null
    private var lastArtScaled: Bitmap? = null

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
        override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
        override fun onSessionDestroyed() = pick()
    }

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list.orEmpty()) }

    /* ---------- sesi ---------- */

    fun start(context: Context) {
        if (started) {
            main.post { pick() }
            return
        }
        val ctx = context.applicationContext
        appCtx = ctx
        started = true
        main.post {
            runCatching {
                sessionManager(ctx)?.addOnActiveSessionsChangedListener(sessionsListener, component(ctx), main)
            }
            pick()
        }
    }

    // Cuma meminjam identitas listener yang sudah diizinkan (izin akses notifikasi).
    private fun component(ctx: Context) = ComponentName(ctx, LuminaMediaListenerService::class.java)

    private fun sessionManager(ctx: Context): MediaSessionManager? =
        ctx.getSystemService(MediaSessionManager::class.java)

    private fun isPlaying(s: PlaybackState?): Boolean =
        s?.state == PlaybackState.STATE_PLAYING || s?.state == PlaybackState.STATE_BUFFERING

    private fun pick(list: List<MediaController>? = null) {
        val ctx = appCtx ?: return
        val sessions = list ?: runCatching {
            sessionManager(ctx)?.getActiveSessions(component(ctx))
        }.getOrNull().orEmpty()

        val current = controller?.let { c -> sessions.firstOrNull { it.sessionToken == c.sessionToken } }
        val best = sessions.firstOrNull { isPlaying(it.playbackState) } ?: current ?: sessions.firstOrNull()

        if (best?.sessionToken != controller?.sessionToken) {
            controller?.let { runCatching { it.unregisterCallback(callback) } }
            controller = best
            best?.let { runCatching { it.registerCallback(callback, main) } }
        }
        refresh()
    }

    private fun refresh() {
        val c = controller
        if (c == null) {
            _state.value = _state.value.copy(
                title = "", artist = "", pkg = null, art = null, playing = false, durationMs = 0L
            )
            return
        }
        val m = c.metadata
        val title = (m?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: m?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "").trim()
        val artist = (m?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: m?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: m?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: "").trim()
        val artUri = listOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
            MediaMetadata.METADATA_KEY_ART_URI,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI
        ).firstNotNullOfOrNull { k -> m?.getString(k)?.takeIf { it.isNotBlank() } }
        val direct = m?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: m?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: m?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: m?.description?.iconBitmap
        if (direct == null && artUri != null && artUri != uriKey && artUri != uriLoading) {
            loadArt(artUri)
        }
        val raw = direct ?: if (artUri != null && artUri == uriKey) uriBmp else null
        val duration = (m?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)

        _state.value = _state.value.copy(
            title = title,
            artist = artist.ifBlank { appLabel(c.packageName) },
            pkg = c.packageName,
            art = scaledArt(raw),
            playing = isPlaying(c.playbackState),
            durationMs = duration
        )
    }

    private var uriKey: String? = null
    private var uriBmp: Bitmap? = null
    private var uriLoading: String? = null

    private fun loadArt(uri: String) {
        val ctx = appCtx ?: return
        uriLoading = uri
        Thread {
            val bmp = runCatching { decodeArt(ctx, uri) }.getOrNull()
            main.post {
                uriLoading = null
                uriKey = uri
                uriBmp = bmp
                refresh()
            }
        }.start()
    }

    private fun decodeArt(ctx: Context, uri: String): Bitmap? {
        val u = android.net.Uri.parse(uri)
        val stream = when (u.scheme) {
            "http", "https" -> {
                val conn = URL(uri).openConnection() as HttpURLConnection
                conn.connectTimeout = 3000
                conn.readTimeout = 4000
                conn.inputStream
            }
            else -> ctx.contentResolver.openInputStream(u)
        } ?: return null
        return stream.use { BitmapFactory.decodeStream(it) }
    }

    private fun scaledArt(raw: Bitmap?): Bitmap? {
        if (raw == null || raw.isRecycled) {
            lastArtSrc = null
            lastArtScaled = null
            return null
        }
        if (raw === lastArtSrc && lastArtScaled?.isRecycled == false) return lastArtScaled
        val bmp = runCatching { Bitmap.createScaledBitmap(raw, 128, 128, true) }.getOrNull()
        lastArtSrc = raw
        lastArtScaled = bmp
        return bmp
    }

    private fun appLabel(pkg: String): String {
        val pm = appCtx?.packageManager ?: return ""
        return runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault("")
    }

    /** Posisi lagu saat ini, dihitung dari PlaybackState (aman dipanggil tiap 400ms). */
    fun positionNow(): Long {
        val c = controller ?: return 0L
        val pb = c.playbackState ?: return 0L
        val base = pb.position.coerceAtLeast(0L)
        val pos = if (isPlaying(pb) && pb.lastPositionUpdateTime > 0L) {
            base + ((SystemClock.elapsedRealtime() - pb.lastPositionUpdateTime) * pb.playbackSpeed).toLong()
        } else base
        val d = _state.value.durationMs
        return if (d > 0L) pos.coerceIn(0L, d) else pos.coerceAtLeast(0L)
    }

    /* ---------- kontrol ---------- */

    fun playPause() = perform(if (_state.value.playing) Act.PAUSE else Act.PLAY)
    fun next() = perform(Act.NEXT)
    fun previous() = perform(Act.PREV)

    fun seekTo(ms: Long) {
        val c = controller ?: return say("tidak ada sesi media")
        runCatching { c.transportControls.seekTo(ms.coerceAtLeast(0L)) }
            .onFailure { say("seek gagal") }
    }

    fun openApp(context: Context) {
        val pkg = _state.value.pkg ?: return
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return
        runCatching { context.startActivity(intent) }
    }

    private fun snap(): Snap {
        refresh()
        return Snap(_state.value.title, isPlaying(controller?.playbackState), positionNow())
    }

    private fun worked(act: Act, before: Snap): Boolean {
        val now = snap()
        return when (act) {
            Act.PLAY -> now.playing
            Act.PAUSE -> !now.playing
            Act.NEXT -> now.title != before.title || now.pos + 2500L < before.pos
            Act.PREV -> now.title != before.title || now.pos + 2500L < before.pos || now.pos < 2000L
        }
    }

    private fun perform(act: Act) {
        val c = controller
        if (c == null) {
            rootDispatch(act)
            say("tanpa sesi: root ${act.cmd}")
            return
        }
        val before = snap()
        runCatching {
            val t = c.transportControls
            when (act) {
                Act.PLAY -> t.play()
                Act.PAUSE -> t.pause()
                Act.NEXT -> t.skipToNext()
                Act.PREV -> t.skipToPrevious()
            }
        }
        val wait = if (act == Act.NEXT || act == Act.PREV) 800L else 500L
        main.postDelayed({
            if (worked(act, before)) {
                say("${act.cmd}: transport ok")
            } else {
                val t = SystemClock.uptimeMillis()
                runCatching {
                    c.dispatchMediaButtonEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, act.key, 0))
                    c.dispatchMediaButtonEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, act.key, 0))
                }
                main.postDelayed({
                    if (worked(act, before)) {
                        say("${act.cmd}: tombol media ok")
                    } else {
                        rootDispatch(act)
                        main.postDelayed({
                            say(if (worked(act, before)) "${act.cmd}: root ok" else "${act.cmd}: gagal semua")
                        }, wait)
                    }
                }, wait)
            }
        }, wait)
    }

    private fun rootDispatch(act: Act) {
        Thread {
            runCatching {
                Runtime.getRuntime()
                    .exec(arrayOf("su", "-c", "cmd media_session dispatch ${act.cmd}"))
                    .waitFor()
            }
        }.start()
    }

    private fun say(msg: String) {
        _state.value = _state.value.copy(note = msg, noteStamp = SystemClock.elapsedRealtime())
    }
}

/* ======================= UI ======================= */

private fun musicTxt(size: TextUnit, weight: FontWeight = FontWeight.SemiBold, tnum: Boolean = false) = TextStyle(
    fontSize = size,
    fontWeight = weight,
    fontFeatureSettings = if (tnum) "tnum" else null,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

private fun musicClock(ms: Long): String {
    val t = (ms / 1000).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", t / 60, t % 60)
}

@Composable
internal fun DeckMusicCard(
    preview: Boolean = false,
    cornerRadiusDp: Int = 22,
    compact: Boolean = true
) {
    val ctx = LocalContext.current
    val info by DeckMusic.state.collectAsState()
    LaunchedEffect(Unit) { DeckMusic.start(ctx) }

    val pos by produceState(0L, info.title, info.playing) {
        while (true) {
            value = DeckMusic.positionNow()
            delay(400)
        }
    }

    val scheme = MaterialTheme.colorScheme
    val duration = info.durationMs
    val frac = if (duration > 0L) (pos.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val artSrc = remember { MutableInteractionSource() }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadiusDp.dp),
        color = scheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 10.dp else 13.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(scheme.secondaryContainer)
                        .clickable(interactionSource = artSrc, indication = null) { DeckMusic.openApp(ctx) },
                    contentAlignment = Alignment.Center
                ) {
                    val art = info.art
                    if (art != null) {
                        Image(
                            bitmap = art.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = scheme.onSecondaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = info.title.ifBlank { if (preview) deckLabel("Tidak ada musik", "No music") else "-" },
                        style = musicTxt(12.sp, FontWeight.Bold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = info.artist.ifBlank { "-" },
                        style = musicTxt(10.5.sp, FontWeight.Medium),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                MusicRoundButton(Icons.Rounded.SkipPrevious, 32, false, playing = false) { DeckMusic.previous() }
                MusicRoundButton(
                    if (info.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    38,
                    true,
                    playing = info.playing
                ) { DeckMusic.playPause() }
                MusicRoundButton(Icons.Rounded.SkipNext, 32, false, playing = false) { DeckMusic.next() }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(musicClock(pos), style = musicTxt(9.5.sp, FontWeight.Medium, true), color = scheme.onSurfaceVariant)
                MusicWaveBar(
                    frac = frac,
                    playing = info.playing,
                    modifier = Modifier
                        .weight(1f)
                        .height(24.dp)
                ) { f ->
                    if (duration > 0L) DeckMusic.seekTo((f * duration).toLong())
                }
                Text(musicClock(duration), style = musicTxt(9.5.sp, FontWeight.Medium, true), color = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MusicRoundButton(
    icon: ImageVector,
    sizeDp: Int,
    filled: Boolean,
    playing: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    val corner by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (filled && playing) 12.dp else (sizeDp / 2).dp,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "musicBtnCorner"
    )
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .then(pressScale(src, 0.9f))
            .clip(RoundedCornerShape(corner))
            .background(if (filled) scheme.primary else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (filled) scheme.onPrimary else scheme.onSurfaceVariant,
            modifier = Modifier.size(if (filled) 22.dp else 20.dp)
        )
    }
}

@Composable
private fun MusicWaveBar(
    frac: Float,
    playing: Boolean,
    modifier: Modifier = Modifier,
    onSeekFraction: (Float) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var dragging by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(frac) }
    val currentDragFrac by rememberUpdatedState(dragFrac)
    val currentSeek by rememberUpdatedState(onSeekFraction)
    val shown = if (dragging) dragFrac else frac
    val amp by animateFloatAsState(
        targetValue = if (playing && !dragging) 1f else 0f,
        animationSpec = tween(300),
        label = "waveAmp"
    )
    val phase: Float by rememberInfiniteTransition(label = "wave").animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "wavePhase"
    )
    val fillColor = scheme.primary
    val trackColor = scheme.onSurface.copy(alpha = 0.12f)

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { off ->
                    val f = (off.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    dragFrac = f
                    currentSeek(f)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { off ->
                        dragging = true
                        dragFrac = (off.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        dragging = false
                        currentSeek(currentDragFrac)
                    },
                    onDragCancel = { dragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFrac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    }
                )
            }
    ) {
        val w = size.width
        val cy = size.height / 2f
        val stroke = 4.dp.toPx()
        val ampPx = 3.dp.toPx() * amp
        val wavelength = 22.dp.toPx()
        val endX = (w * shown).coerceIn(0f, w)
        val twoPi = (2 * PI).toFloat()

        drawLine(
            color = trackColor,
            start = Offset(endX, cy),
            end = Offset(w, cy),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        if (endX > 0.5f) {
            val path = Path()
            val step = 2.dp.toPx()
            path.moveTo(0f, cy + sin(-phase) * ampPx)
            var x = step
            while (x < endX) {
                path.lineTo(x, cy + sin(x / wavelength * twoPi - phase) * ampPx)
                x += step
            }
            path.lineTo(endX, cy + sin(endX / wavelength * twoPi - phase) * ampPx)
            drawPath(
                path = path,
                color = fillColor,
                style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        drawRoundRect(
            color = fillColor,
            topLeft = Offset(endX - 2.dp.toPx(), cy - 9.dp.toPx()),
            size = Size(4.dp.toPx(), 18.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
    }
}
