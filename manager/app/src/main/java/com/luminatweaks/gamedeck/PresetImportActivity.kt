package com.luminatweaks.gamedeck

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.widget.Toast
import java.io.ByteArrayOutputStream
import java.io.File

internal object PresetImportBridge {
    @Volatile
    var onImported: ((PresetPayload) -> Unit)? = null

    @Volatile
    var onClosed: (() -> Unit)? = null
}

internal object PresetFileIO {
    private const val SUBDIR = "LuminaTweaks"

    fun saveMacroToDownloads(
        context: Context,
        macro: Macro,
        boundButton: MapButton?
    ): Result<String> = runCatching {
        val fileName = "${sanitizeFileName(macro.name)}.json"
        val bytes = MappingPresetCodec.encodeSingleJson(macro, boundButton)
            .toByteArray(Charsets.UTF_8)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SUBDIR")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gagal membuat file di Download")
            try {
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw IllegalStateException("Gagal menulis file preset")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            }
            runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: fileName
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                SUBDIR
            )
            if (!dir.exists() && !dir.mkdirs()) {
                throw IllegalStateException("Gagal membuat folder Download/$SUBDIR")
            }
            val outFile = File(dir, fileName)
            outFile.writeBytes(bytes)
            outFile.name
        }
    }

    private fun sanitizeFileName(name: String): String =
        name.trim()
            .replace(Regex("[^a-zA-Z0-9_-]+"), "_")
            .trim('_')
            .take(40)
            .ifEmpty { "macro" }
}

class PresetImportActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            val pickIntent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            runCatching {
                @Suppress("DEPRECATION")
                startActivityForResult(pickIntent, REQ_PICK_PRESET)
            }.onFailure {
                Toast.makeText(this, "Tidak ada pemilih file", Toast.LENGTH_SHORT).show()
                finishQuietly()
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PICK_PRESET) {
            finishQuietly()
            return
        }
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) {
            finishQuietly()
            return
        }
        val text = runCatching { readTextWithLimit(uri) }
            .onFailure {
                Toast.makeText(this, it.message ?: "Gagal membaca file", Toast.LENGTH_SHORT).show()
            }
            .getOrNull()
        if (text != null) {
            MappingPresetCodec.decode(text).onSuccess { payload ->
                val callback = PresetImportBridge.onImported
                if (callback != null) {
                    callback(payload)
                } else {
                    val (nextCfg, info) = MappingPresetCodec.applyImport(
                        current = MappingStore.load(this),
                        payload = payload,
                        replaceAll = false
                    )
                    MappingStore.save(this, nextCfg)
                    val dropNote = if (info.droppedButtons > 0) " (${info.droppedButtons} dilewati)" else ""
                    Toast.makeText(
                        this,
                        "Impor berhasil: ${info.macroCount} makro & ${info.addedButtons} trigger$dropNote",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }.onFailure { err ->
                Toast.makeText(this, err.message ?: "File preset tidak valid", Toast.LENGTH_SHORT).show()
            }
        }
        finishQuietly()
    }

    override fun onDestroy() {
        if (isFinishing) {
            val closed = PresetImportBridge.onClosed
            PresetImportBridge.onImported = null
            PresetImportBridge.onClosed = null
            closed?.invoke()
        }
        super.onDestroy()
    }

    private fun readTextWithLimit(uri: android.net.Uri): String {
        val stream = contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("File tidak bisa dibuka")
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        stream.use { input ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > MAX_IMPORT_BYTES) {
                    throw IllegalStateException("File terlalu besar (maks 256 KB)")
                }
                out.write(buf, 0, n)
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun finishQuietly() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private companion object {
        const val REQ_PICK_PRESET = 4102
        const val MAX_IMPORT_BYTES = 262_144
    }
}
