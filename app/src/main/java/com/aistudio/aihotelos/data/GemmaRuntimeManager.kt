package com.aistudio.aihotelos.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LogSeverity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

private const val GEMMA_TAG = "GemmaRuntimeManager"

/**
 * Manages importing, verifying, loading, running, and unloading a user-supplied
 * Gemma 3 270M LiteRT-LM (`.litertlm` / `.task`) model file strictly inside
 * app-private storage (`filesDir/models/`) with zero broad storage permissions.
 *
 * NOTE: `google/gemma-3-270m` on Hugging Face is gated and requires accepting
 * Google's Terms of Use before downloading. No weights are bundled in this APK.
 */
class GemmaRuntimeManager(
    private val context: Context,
    private val prefs: PreferencesRepository
) {
    private val mutex = Mutex()
    private val modelsDir: File by lazy {
        File(context.filesDir, "models").apply { mkdirs() }
    }

    private var engine: Engine? = null
    private var loadedMeta: GemmaModelMeta? = null

    private val _state = MutableStateFlow<GemmaLoadState>(GemmaLoadState.NotInstalled)
    val state: StateFlow<GemmaLoadState> = _state.asStateFlow()

    suspend fun restoreSavedModelState() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val saved = GemmaModelMeta.fromJsonString(prefs.gemmaModelMetaJson.first())
            if (saved == null) {
                _state.value = GemmaLoadState.NotInstalled
                return@withLock
            }
            val file = File(saved.absolutePath)
            if (!file.exists() || file.length() < GemmaModelMeta.MIN_VALID_MODEL_BYTES) {
                prefs.clearGemmaModelMeta()
                _state.value = GemmaLoadState.NotInstalled
                return@withLock
            }
            loadedMeta = saved
            _state.value = GemmaLoadState.Initializing(saved.fileName)
            initializeEngineLocked(saved)
        }
    }

    /**
     * Copies a model chosen via Android SAF `OpenDocument()` into app-private storage,
     * validates extension and minimum size, records SHA-256 checksum prefix, and loads LiteRT-LM.
     */
    suspend fun importModelFromUri(uri: Uri): Result<GemmaModelMeta> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = queryDisplayName(uri) ?: "gemma-3-270m.litertlm"
            val ext = displayName.substringAfterLast('.', "").lowercase()
            if (ext !in GemmaModelMeta.SUPPORTED_EXTENSIONS) {
                val hint = if (ext == "safetensors" || ext == "gguf" || ext == "pt") {
                    "Unsupported .$ext weights. Export or download a LiteRT-LM (.litertlm) build of gemma-3-270m-it for Android."
                } else {
                    "Please select a .litertlm or .task model file (selected: $displayName)."
                }
                error(hint)
            }

            _state.value = GemmaLoadState.Importing("Copying $displayName…", null)
            val tempFile = File(modelsDir, "importing_${System.currentTimeMillis()}.$ext")
            val finalFile = File(modelsDir, "gemma-3-270m.$ext")
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L

            try {
                val declaredSize = queryFileSize(uri)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(128 * 1024)
                        var lastEmitPct = -1
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            totalBytes += read
                            if (declaredSize != null && declaredSize > 0L) {
                                val pct = ((totalBytes * 100L) / declaredSize).toInt().coerceIn(0, 99)
                                if (pct != lastEmitPct && (pct % 5 == 0 || pct == 99)) {
                                    lastEmitPct = pct
                                    val mb = totalBytes / (1024.0 * 1024.0)
                                    _state.value = GemmaLoadState.Importing(
                                        progressLabel = "Importing $displayName (${String.format("%.1f", mb)} MB · $pct%)",
                                        progressFraction = pct / 100f
                                    )
                                }
                            }
                        }
                        output.flush()
                    }
                } ?: error("Unable to open the selected file stream.")

                if (totalBytes < GemmaModelMeta.MIN_VALID_MODEL_BYTES) {
                    error("File is only ${totalBytes / 1024} KB. Download the full Gemma 3 270M .litertlm model after accepting Hugging Face terms.")
                }

                mutex.withLock {
                    closeEngineLocked()
                    // Remove any old model variant before renaming
                    modelsDir.listFiles()?.forEach { f ->
                        if (f.absolutePath != tempFile.absolutePath && f.extension.lowercase() in GemmaModelMeta.SUPPORTED_EXTENSIONS) {
                            f.delete()
                        }
                    }
                    if (finalFile.exists()) finalFile.delete()
                    if (!tempFile.renameTo(finalFile)) {
                        tempFile.copyTo(finalFile, overwrite = true)
                        tempFile.delete()
                    }

                    val hashHex = digest.digest().take(6).joinToString("") { "%02x".format(it) }
                    val meta = GemmaModelMeta(
                        fileName = displayName,
                        absolutePath = finalFile.absolutePath,
                        sizeBytes = totalBytes,
                        sha256Prefix = hashHex,
                        importedAt = System.currentTimeMillis(),
                        formatLabel = if (ext == "litertlm") "LiteRT-LM" else "MediaPipe Task"
                    )
                    prefs.saveGemmaModelMeta(meta.toJsonString())
                    loadedMeta = meta
                    _state.value = GemmaLoadState.Initializing(meta.fileName)
                    initializeEngineLocked(meta)
                    return@runCatching meta
                }
            } catch (t: Throwable) {
                if (tempFile.exists()) tempFile.delete()
                val msg = t.localizedMessage ?: "Failed to import model file."
                _state.value = GemmaLoadState.Error(msg, loadedMeta)
                throw t
            }
        }
    }

    suspend fun reloadModel() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val meta = loadedMeta ?: GemmaModelMeta.fromJsonString(prefs.gemmaModelMetaJson.first())
            if (meta == null) {
                _state.value = GemmaLoadState.NotInstalled
                return@withLock
            }
            loadedMeta = meta
            closeEngineLocked()
            _state.value = GemmaLoadState.Initializing(meta.fileName)
            initializeEngineLocked(meta)
        }
    }

    suspend fun removeModel() = withContext(Dispatchers.IO) {
        mutex.withLock {
            closeEngineLocked()
            modelsDir.listFiles()?.forEach { it.delete() }
            prefs.clearGemmaModelMeta()
            loadedMeta = null
            _state.value = GemmaLoadState.NotInstalled
        }
    }

    /**
     * Runs single-turn grounded generation against the loaded Gemma 3 270M `.litertlm` engine.
     * Streams partial text callbacks for responsive UI updates.
     */
    suspend fun generateReply(
        systemPrompt: String,
        userPrompt: String,
        onDelta: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        mutex.withLock {
            val activeEngine = engine
                ?: error("On-device Gemma 3 270M model is not loaded. Import a .litertlm model file in Setup.")
            val conversationConfig = ConversationConfig(
                systemInstruction = Contents.of(systemPrompt)
            )
            var conversation: Conversation? = null
            try {
                conversation = activeEngine.createConversation(conversationConfig)
                val sb = StringBuilder()
                conversation.sendMessageStream(userPrompt).collect { chunk ->
                    val piece = chunk.toString()
                    if (piece.isNotEmpty()) {
                        sb.append(piece)
                        onDelta(sb.toString())
                    }
                }
                sb.toString().trim()
            } finally {
                runCatching { conversation?.close() }
            }
        }
    }

    fun close() {
        runCatching { engine?.close() }
        engine = null
    }

    private fun initializeEngineLocked(meta: GemmaModelMeta) {
        try {
            Engine.setNativeMinLogSeverity(LogSeverity.ERROR)
            val cacheDir = File(context.cacheDir, "litertlm_cache").apply { mkdirs() }
            val config = EngineConfig(
                modelPath = meta.absolutePath,
                backend = Backend.CPU(),
                cacheDir = cacheDir.absolutePath
            )
            val created = Engine(config)
            created.initialize()
            engine = created
            _state.value = GemmaLoadState.Ready(meta = meta, backendLabel = "LiteRT-LM · CPU")
        } catch (t: Throwable) {
            Log.e(GEMMA_TAG, "LiteRT-LM initialization failed", t)
            engine = null
            val reason = t.localizedMessage ?: "Unsupported model format or insufficient RAM on this device."
            _state.value = GemmaLoadState.Error(
                message = "Could not load ${meta.fileName}: $reason",
                meta = meta
            )
        }
    }

    private fun closeEngineLocked() {
        runCatching { engine?.close() }
        engine = null
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private fun queryFileSize(uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
        }
    }.getOrNull()
}
