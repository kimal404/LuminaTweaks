package com.luminatweaks.gamedeck

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class GameDeckRecordPermissionActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_QUALITY = "extra_quality"
        private const val EXTRA_FPS = "extra_fps"
        private const val EXTRA_BITRATE = "extra_bitrate"
        private const val EXTRA_AUDIO = "extra_audio"
        private const val EXTRA_AUTO_COLLAPSE = "extra_auto_collapse"
        private const val EXTRA_TARGET_WIDTH = "extra_target_width"
        private const val EXTRA_TARGET_HEIGHT = "extra_target_height"
        private const val EXTRA_WAS_LANDSCAPE = "extra_was_landscape"

        internal fun launch(
            context: Context,
            config: ScreenRecordConfig,
            targetWidth: Int = 0,
            targetHeight: Int = 0,
            wasLandscape: Boolean = false
        ) {
            val intent = Intent(context, GameDeckRecordPermissionActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
                putExtra(EXTRA_QUALITY, config.quality.key)
                putExtra(EXTRA_FPS, config.fps)
                putExtra(EXTRA_BITRATE, config.bitrateMbps)
                putExtra(EXTRA_AUDIO, config.audioMode.key)
                putExtra(EXTRA_AUTO_COLLAPSE, config.autoCollapse)
                putExtra(EXTRA_TARGET_WIDTH, targetWidth)
                putExtra(EXTRA_TARGET_HEIGHT, targetHeight)
                putExtra(EXTRA_WAS_LANDSCAPE, wasLandscape)
            }
            context.startActivity(intent)
        }
    }

    private lateinit var pendingConfig: ScreenRecordConfig
    private var preTargetWidth = 0
    private var preTargetHeight = 0

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted && pendingConfig.audioMode.needsRecordAudioPermission) {
            pendingConfig = pendingConfig.copy(audioMode = ScreenRecordAudioMode.OFF)
            GameDeckRecordService.emitNotice(
                deckText(this, "Izin audio ditolak · Rekam tanpa suara", "Audio permission denied · Recording muted"),
                "info"
            )
        }
        requestScreenCapture()
    }

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null) {
            GameDeckRecordService.startRecording(
                this,
                result.resultCode,
                data,
                pendingConfig,
                targetWidth = preTargetWidth,
                targetHeight = preTargetHeight
            )
        } else {
            GameDeckRecordService.emitNotice(
                deckText(this, "Rekaman dibatalkan", "Recording cancelled"),
                "info"
            )
        }
        finishSilently()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disableTransitions()

        preTargetWidth = intent.getIntExtra(EXTRA_TARGET_WIDTH, 0)
        preTargetHeight = intent.getIntExtra(EXTRA_TARGET_HEIGHT, 0)
        val wasLandscape = intent.getBooleanExtra(EXTRA_WAS_LANDSCAPE, preTargetWidth > preTargetHeight)
        runCatching {
            requestedOrientation = if (wasLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_BEHIND
            }
        }

        pendingConfig = ScreenRecordConfig(
            quality = ScreenRecordQuality.fromKey(intent.getStringExtra(EXTRA_QUALITY)),
            fps = intent.getIntExtra(EXTRA_FPS, 60).let { if (it in RECORD_FPS_OPTIONS) it else 60 },
            bitrateMbps = intent.getIntExtra(EXTRA_BITRATE, 8).coerceIn(4, 16),
            audioMode = ScreenRecordAudioMode.fromKey(intent.getStringExtra(EXTRA_AUDIO)),
            autoCollapse = intent.getBooleanExtra(EXTRA_AUTO_COLLAPSE, true)
        )

        if (!pendingConfig.audioMode.needsRecordAudioPermission || hasRecordAudioPermission()) {
            requestScreenCapture()
        } else {
            // Try silent root grant first so rooted users don't see an extra permission dialog
            thread(name = "lumina-rec-perm", isDaemon = true) {
                runCatching {
                    ProcessBuilder(
                        "su",
                        "-c",
                        "pm grant $packageName android.permission.RECORD_AUDIO"
                    ).start().waitFor(1500, TimeUnit.MILLISECONDS)
                }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (hasRecordAudioPermission()) {
                        requestScreenCapture()
                    } else {
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            }
        }
    }

    private fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    private fun requestScreenCapture() {
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (manager == null) {
            GameDeckRecordService.emitNotice(
                deckText(this, "MediaProjection tidak tersedia", "MediaProjection unavailable"),
                "error"
            )
            finishSilently()
            return
        }
        runCatching {
            captureLauncher.launch(manager.createScreenCaptureIntent())
        }.onFailure {
            GameDeckRecordService.emitNotice(
                deckText(this, "Gagal membuka izin rekam layar", "Failed to open screen record permission"),
                "error"
            )
            finishSilently()
        }
    }

    private fun disableTransitions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun finishSilently() {
        finish()
        disableTransitions()
    }
}
