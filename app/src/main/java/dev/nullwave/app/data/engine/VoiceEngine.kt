package dev.nullwave.app.data.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import dev.nullwave.app.data.db.CharacterEntity
import dev.nullwave.app.data.model.AmbientSoundbed
import dev.nullwave.app.data.model.PocketVoicePresets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.Random
import java.util.UUID
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

data class VoiceSampleImportResult(
    val localPath: String,
    val displayName: String
)

class VoiceEngine(private val context: Context) {
    private val voicesDir = File(context.filesDir, "voices").apply { mkdirs() }
    private val avatarsDir = File(context.filesDir, "avatars").apply { mkdirs() }
    private val ambientScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var mediaPlayer: MediaPlayer? = null
    private var systemTts: TextToSpeech? = null
    private var ambientJob: Job? = null
    private var ambientTrack: AudioTrack? = null

    @Volatile
    private var ttsReady = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _activeSoundbed = MutableStateFlow(AmbientSoundbed.SILENT)
    val activeSoundbed: StateFlow<AmbientSoundbed> = _activeSoundbed.asStateFlow()

    init {
        systemTts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                systemTts?.language = Locale.US
                systemTts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                    }
                })
                ttsReady = true
            }
        }
    }

    fun importVoiceSample(uri: Uri): Result<VoiceSampleImportResult> = runCatching {
        val displayName = resolveDisplayName(uri) ?: "voice_sample.wav"
        val ext = displayName.substringAfterLast('.', "wav").lowercase().take(6)
        val outFile = File(voicesDir, "sample_${UUID.randomUUID().toString().take(8)}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output)
            }
        } ?: error("Unable to read selected audio file.")
        require(outFile.length() > 0L) { "Selected audio file is empty." }
        VoiceSampleImportResult(
            localPath = outFile.absolutePath,
            displayName = displayName
        )
    }

    fun importAvatarImage(uri: Uri): Result<String> = runCatching {
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input)
        } ?: error("Could not decode selected image.")

        val side = min(rawBitmap.width, rawBitmap.height)
        val xOff = (rawBitmap.width - side) / 2
        val yOff = (rawBitmap.height - side) / 2
        val cropped = Bitmap.createBitmap(rawBitmap, xOff, yOff, side, side)
        val scaled = Bitmap.createScaledBitmap(cropped, 256, 256, true)

        val outFile = File(avatarsDir, "avatar_${UUID.randomUUID().toString().take(8)}.jpg")
        FileOutputStream(outFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        if (cropped !== rawBitmap) cropped.recycle()
        if (scaled !== cropped) scaled.recycle()
        rawBitmap.recycle()

        outFile.absolutePath
    }

    fun deleteAvatarFile(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val file = File(path)
            if (file.exists() && file.canonicalPath.startsWith(avatarsDir.canonicalPath)) {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }

    fun setAmbientSoundbed(bed: AmbientSoundbed) {
        if (_activeSoundbed.value == bed && (bed == AmbientSoundbed.SILENT || ambientJob?.isActive == true)) {
            return
        }
        stopAmbient()
        _activeSoundbed.value = bed
        if (bed == AmbientSoundbed.SILENT) return

        ambientJob = ambientScope.launch {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                _activeSoundbed.value = AmbientSoundbed.SILENT
                return@launch
            }

            ambientTrack = track
            val buffer = ShortArray(2048)
            val rng = Random()
            var brown = 0.0
            var lp = 0.0
            var phase1 = 0.0
            var phase2 = 0.0
            val twoPi = 2.0 * PI

            try {
                track.play()
                while (isActive) {
                    when (bed) {
                        AmbientSoundbed.SOFT_RAIN -> {
                            for (i in buffer.indices) {
                                val white = rng.nextDouble() * 2.0 - 1.0
                                lp = lp * 0.84 + white * 0.16
                                val drop = if (rng.nextInt(1400) == 0) (rng.nextDouble() - 0.5) * 0.35 else 0.0
                                val sample = ((lp * 0.14 + drop) * Short.MAX_VALUE).toInt()
                                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                buffer[i] = sample.toShort()
                            }
                        }

                        AmbientSoundbed.WARM_BROWN -> {
                            for (i in buffer.indices) {
                                val white = rng.nextDouble() * 2.0 - 1.0
                                brown = (brown + 0.025 * white) / 1.025
                                val sample = (brown * 0.42 * Short.MAX_VALUE).toInt()
                                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                buffer[i] = sample.toShort()
                            }
                        }

                        AmbientSoundbed.NIGHT_HUM -> {
                            for (i in buffer.indices) {
                                phase1 += twoPi * 92.0 / sampleRate
                                phase2 += twoPi * 138.2 / sampleRate
                                if (phase1 > twoPi) phase1 -= twoPi
                                if (phase2 > twoPi) phase2 -= twoPi
                                val drone = sin(phase1) * 0.055 + sin(phase2) * 0.032
                                val sample = (drone * Short.MAX_VALUE).toInt()
                                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                buffer[i] = sample.toShort()
                            }
                        }

                        AmbientSoundbed.SILENT -> break
                    }
                    track.write(buffer, 0, buffer.size)
                }
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                } catch (_: Exception) {
                }
                try {
                    track.release()
                } catch (_: Exception) {
                }
                if (ambientTrack === track) ambientTrack = null
            }
        }
    }

    fun stopAmbient() {
        ambientJob?.cancel()
        ambientJob = null
        try {
            ambientTrack?.stop()
        } catch (_: Exception) {
        }
        try {
            ambientTrack?.release()
        } catch (_: Exception) {
        }
        ambientTrack = null
        _activeSoundbed.value = AmbientSoundbed.SILENT
    }

    fun previewPreset(presetId: String, onError: (String) -> Unit = {}) {
        stop()
        val label = PocketVoicePresets.labelFor(presetId).substringBefore(" (")
        applyPresetProsody(presetId)
        speakText("Hello. This is the $label voice preset on Nullwave.", onError)
    }

    fun previewCharacterVoice(character: CharacterEntity, onError: (String) -> Unit = {}) {
        stop()
        val customPath = character.customVoicePath
        if (!customPath.isNullOrBlank()) {
            if (!character.voicePermissionConfirmed) {
                onError("Confirm you have permission to use this custom voice sample before previewing.")
                return
            }
            val file = File(customPath)
            if (!file.exists()) {
                onError("Custom voice sample file could not be found. Re-add it or reset to default.")
                return
            }
            playAudioFile(file, onError)
            return
        }

        applyPresetProsody(character.voicePresetId)
        val sampleLine = "Hello. This is ${character.name}, using the ${character.voicePresetId} voice profile."
        speakText(sampleLine, onError)
    }

    fun speakMessage(text: String, character: CharacterEntity, onError: (String) -> Unit = {}) {
        stop()
        if (text.isBlank()) return
        applyPresetProsody(character.voicePresetId)
        speakText(text.take(1200), onError)
    }

    fun stop() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        try {
            systemTts?.stop()
        } catch (_: Exception) {
        }
        _isSpeaking.value = false
    }

    fun deleteVoiceFile(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val file = File(path)
            if (file.exists() && file.canonicalPath.startsWith(voicesDir.canonicalPath)) {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }

    fun release() {
        stop()
        stopAmbient()
        ambientScope.cancel()
        systemTts?.shutdown()
        systemTts = null
    }

    private fun applyPresetProsody(presetId: String) {
        val tts = systemTts ?: return
        val (pitch, rate) = when (presetId) {
            "marius" -> 0.84f to 0.94f
            "javert" -> 0.88f to 1.04f
            "jean" -> 0.95f to 0.96f
            "fantine" -> 1.08f to 0.90f
            "cosette" -> 1.15f to 1.02f
            "eponine" -> 1.02f to 1.06f
            "azelma" -> 0.98f to 0.98f
            else -> 1.00f to 1.00f
        }
        tts.setPitch(pitch)
        tts.setSpeechRate(rate)
    }

    private fun playAudioFile(file: File, onError: (String) -> Unit) {
        try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    _isSpeaking.value = false
                    release()
                    mediaPlayer = null
                }
                setOnErrorListener { _, _, _ ->
                    _isSpeaking.value = false
                    onError("Could not play this audio sample format.")
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            _isSpeaking.value = true
        } catch (e: Exception) {
            _isSpeaking.value = false
            onError(e.message ?: "Failed to preview audio sample.")
        }
    }

    private fun speakText(text: String, onError: (String) -> Unit) {
        val tts = systemTts
        if (!ttsReady || tts == null) {
            onError("Voice engine is initializing. Tap again in a moment.")
            return
        }
        _isSpeaking.value = true
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nullwave_${System.currentTimeMillis()}")
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        } catch (_: Exception) {
            null
        }
    }
}
