package com.caly.studio.desktop.engine

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.caly.studio.core.model.VoiceEnhanceModel
import com.caly.studio.core.model.VoiceEnhancePreset
import com.caly.studio.engine.nativecore.CalyNativeEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min

enum class DesktopVoiceAiStage {
    IDLE,
    DOWNLOADING_MODEL,
    DECODING_AUDIO,
    ENHANCING_AI,
    MASTERING,
    COMPLETED,
    FAILED
}

data class DesktopVoiceAiProgress(
    val stage: DesktopVoiceAiStage = DesktopVoiceAiStage.IDLE,
    val progress: Float = 0f,
    val detail: String = "",
    val model: VoiceEnhanceModel = VoiceEnhanceModel.STUDIO_FAST,
    val clipId: String? = null
)

object DesktopVoiceAiEngine {
    private const val TARGET_OUTPUT_SR = 48_000
    private const val GTCRN_SR = 16_000
    private const val GTCRN_WIN = 512
    private const val GTCRN_HOP = 256
    private const val MOSS_CHUNK_SAMPLES = 192_000
    private const val MOSS_STRIDE_SAMPLES = 144_000
    private const val MOSS_FRAMES = 496
    private const val MOSS_FREQ_BINS = 961

    private const val GTCRN_URL =
        "https://huggingface.co/Vasubuha/gtcrn-speech-enhancement/resolve/main/gtcrn_stream.onnx"
    private const val GTCRN_DATA_URL =
        "https://huggingface.co/Vasubuha/gtcrn-speech-enhancement/resolve/main/gtcrn_stream.onnx.data"
    private const val MOSS_URL =
        "https://huggingface.co/ipsilondev/MossFormer2-SE-48K-ONNX/resolve/main/model.onnx"

    fun modelFile(model: VoiceEnhanceModel): File = when (model) {
        VoiceEnhanceModel.STUDIO_FAST -> File(DesktopPaths.voiceModelsDir, "gtcrn_stream.onnx")
        VoiceEnhanceModel.ULTRA_48K -> File(DesktopPaths.voiceModelsDir, "mossformer2_se_48k.onnx")
    }

    private fun modelDataFile(model: VoiceEnhanceModel): File? = when (model) {
        VoiceEnhanceModel.STUDIO_FAST -> File(DesktopPaths.voiceModelsDir, "gtcrn_stream.onnx.data")
        VoiceEnhanceModel.ULTRA_48K -> null
    }

    fun isModelDownloaded(model: VoiceEnhanceModel): Boolean {
        val f = modelFile(model)
        return when (model) {
            VoiceEnhanceModel.STUDIO_FAST -> {
                val data = modelDataFile(model)
                f.exists() && f.length() >= 400_000L && data != null && data.exists() && data.length() >= 400_000L
            }
            VoiceEnhanceModel.ULTRA_48K -> f.exists() && f.length() >= 70_000_000L
        }
    }

    fun deleteModel(model: VoiceEnhanceModel) {
        runCatching { modelFile(model).delete() }
        runCatching { modelDataFile(model)?.delete() }
    }

    private fun dryCacheFile(clipId: String, model: VoiceEnhanceModel): File =
        File(DesktopPaths.voiceCacheDir, "${clipId}_${model.name}_dry.f32")

    private fun wetCacheFile(clipId: String, model: VoiceEnhanceModel): File =
        File(DesktopPaths.voiceCacheDir, "${clipId}_${model.name}_wet.f32")

    fun enhancedWavFile(clipId: String, nonce: Long): File =
        File(DesktopPaths.voiceCacheDir, "${clipId}_enhanced_${nonce}.wav")

    fun hasCachedStems(clipId: String, model: VoiceEnhanceModel): Boolean {
        val dry = dryCacheFile(clipId, model)
        val wet = wetCacheFile(clipId, model)
        return dry.exists() && wet.exists() && dry.length() > 16L && wet.length() > 16L
    }

    suspend fun downloadModel(
        model: VoiceEnhanceModel,
        onProgress: (Float, String) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val dest = modelFile(model)
        if (isModelDownloaded(model)) {
            onProgress(1f, "Modelo pronto")
            return@withContext dest
        }
        when (model) {
            VoiceEnhanceModel.STUDIO_FAST -> {
                val dataDest = modelDataFile(model)!!
                if (!dest.exists() || dest.length() < 400_000L) {
                    downloadFileAtomic(GTCRN_URL, dest, 754_057L) { frac, detail ->
                        onProgress(frac * 0.5f, "Baixando Voz Clara ($detail)")
                    }
                }
                if (!dataDest.exists() || dataDest.length() < 400_000L) {
                    downloadFileAtomic(GTCRN_DATA_URL, dataDest, 741_232L) { frac, detail ->
                        onProgress(0.5f + frac * 0.5f, "Finalizando Voz Clara ($detail)")
                    }
                }
                onProgress(1f, "Pronto")
                dest
            }
            VoiceEnhanceModel.ULTRA_48K -> {
                downloadFileAtomic(MOSS_URL, dest, (model.sizeMb * 1024f * 1024f).toLong(), onProgress)
                onProgress(1f, "Pronto")
                dest
            }
        }
    }

    suspend fun enhanceClipAudio(
        clipId: String,
        mediaUri: String,
        model: VoiceEnhanceModel,
        preset: VoiceEnhancePreset,
        strength: Float,
        onUpdate: (DesktopVoiceAiProgress) -> Unit
    ): String = withContext(Dispatchers.Default) {
        if (!isModelDownloaded(model)) {
            onUpdate(DesktopVoiceAiProgress(DesktopVoiceAiStage.DOWNLOADING_MODEL, 0f, "Conectando...", model, clipId))
            downloadModel(model) { frac, detail ->
                onUpdate(DesktopVoiceAiProgress(DesktopVoiceAiStage.DOWNLOADING_MODEL, frac, detail, model, clipId))
            }
        }

        currentCoroutineContext().ensureActive()
        onUpdate(DesktopVoiceAiProgress(DesktopVoiceAiStage.DECODING_AUDIO, 0.15f, "Extraindo faixa de áudio...", model, clipId))

        val dry48k = decodeMono48kViaFfmpeg(mediaUri)
        if (dry48k.size < 256) {
            throw IllegalStateException("Este clipe não possui faixa de áudio ou o FFmpeg não foi encontrado")
        }

        currentCoroutineContext().ensureActive()
        onUpdate(
            DesktopVoiceAiProgress(
                stage = DesktopVoiceAiStage.ENHANCING_AI,
                progress = 0.02f,
                detail = if (model == VoiceEnhanceModel.ULTRA_48K) "Voz de Estúdio isolando sua voz..." else "Voz Clara limpando ruídos...",
                model = model,
                clipId = clipId
            )
        )

        val modelPath = modelFile(model).absolutePath
        val wet48k = when (model) {
            VoiceEnhanceModel.STUDIO_FAST -> {
                val pcm16k = resampleLinear(dry48k, TARGET_OUTPUT_SR, GTCRN_SR)
                val clean16k = runGtcrnInference(modelPath, pcm16k) { frac ->
                    onUpdate(
                        DesktopVoiceAiProgress(
                            stage = DesktopVoiceAiStage.ENHANCING_AI,
                            progress = frac,
                            detail = "Limpando ruídos (${(frac * 100).toInt()}%)...",
                            model = model,
                            clipId = clipId
                        )
                    )
                }
                resampleLinearToLength(clean16k, dry48k.size)
            }
            VoiceEnhanceModel.ULTRA_48K -> {
                runMossFormer2Inference(modelPath, dry48k) { frac ->
                    onUpdate(
                        DesktopVoiceAiProgress(
                            stage = DesktopVoiceAiStage.ENHANCING_AI,
                            progress = frac,
                            detail = "Isolando sua voz (${(frac * 100).toInt()}%)...",
                            model = model,
                            clipId = clipId
                        )
                    )
                }
            }
        }

        currentCoroutineContext().ensureActive()
        onUpdate(DesktopVoiceAiProgress(DesktopVoiceAiStage.MASTERING, 0.85f, "Aplicando acabamento de estúdio...", model, clipId))

        saveFloatArray(dryCacheFile(clipId, model), dry48k)
        saveFloatArray(wetCacheFile(clipId, model), wet48k)

        cleanupOldWavForClip(clipId)
        val outWav = enhancedWavFile(clipId, System.currentTimeMillis())
        val mastered = CalyNativeEngine.applyBroadcastVoiceChain(
            dryPcm = dry48k,
            wetPcm = wet48k,
            sampleRate = TARGET_OUTPUT_SR,
            presetOrdinal = preset.ordinal,
            strength = strength
        )
        writeWav16BitMono(outWav, mastered, TARGET_OUTPUT_SR)

        onUpdate(DesktopVoiceAiProgress(DesktopVoiceAiStage.COMPLETED, 1f, "Voz tratada pronta!", model, clipId))
        outWav.absolutePath
    }

    suspend fun remasterFromCache(
        clipId: String,
        model: VoiceEnhanceModel,
        preset: VoiceEnhancePreset,
        strength: Float
    ): String? = withContext(Dispatchers.Default) {
        if (!hasCachedStems(clipId, model)) return@withContext null
        val dry = readFloatArray(dryCacheFile(clipId, model)) ?: return@withContext null
        val wet = readFloatArray(wetCacheFile(clipId, model)) ?: return@withContext null
        val mastered = CalyNativeEngine.applyBroadcastVoiceChain(
            dryPcm = dry,
            wetPcm = wet,
            sampleRate = TARGET_OUTPUT_SR,
            presetOrdinal = preset.ordinal,
            strength = strength
        )
        cleanupOldWavForClip(clipId)
        val outWav = enhancedWavFile(clipId, System.currentTimeMillis())
        writeWav16BitMono(outWav, mastered, TARGET_OUTPUT_SR)
        outWav.absolutePath
    }

    private suspend fun decodeMono48kViaFfmpeg(mediaUri: String): FloatArray = withContext(Dispatchers.IO) {
        val ffmpeg = DesktopHardwareDetector.detect().ffmpegPath
            ?: throw IllegalStateException("FFmpeg não encontrado no PC")
        val file = DesktopMediaProbe.resolveLocalFile(mediaUri)
        if (!file.exists()) throw IllegalStateException("Arquivo de mídia não encontrado")
        val proc = ProcessBuilder(
            ffmpeg, "-nostdin", "-hide_banner", "-v", "error",
            "-i", file.absolutePath,
            "-vn", "-ac", "1", "-ar", TARGET_OUTPUT_SR.toString(),
            "-f", "f32le", "pipe:1"
        ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(32 * 1024)
        proc.inputStream.use { input ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buf)
                if (read <= 0) break
                out.write(buf, 0, read)
            }
        }
        proc.waitFor()
        val raw = out.toByteArray()
        val sampleCount = raw.size / 4
        if (sampleCount <= 0) return@withContext FloatArray(0)
        val floats = FloatArray(sampleCount)
        ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(floats)
        floats
    }

    private suspend fun runGtcrnInference(
        modelPath: String,
        audio16k: FloatArray,
        onProgress: (Float) -> Unit
    ): FloatArray {
        val env = OrtEnvironment.getEnvironment()
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 8))
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }
        val session = env.createSession(modelPath, opts)
        try {
            val totalLen = audio16k.size
            val paddedLen = ((totalLen + GTCRN_HOP - 1) / GTCRN_HOP) * GTCRN_HOP + GTCRN_WIN
            val padded = FloatArray(paddedLen)
            System.arraycopy(audio16k, 0, padded, 0, totalLen)

            val output = FloatArray(paddedLen)
            val inBuffer = FloatArray(GTCRN_WIN)
            val outBuffer = FloatArray(GTCRN_WIN)
            val specBuf = FloatArray(514)
            val synthFrame = FloatArray(GTCRN_WIN)

            val convCache = FloatArray(2 * 1 * 16 * 16 * 33)
            val traCache = FloatArray(2 * 3 * 1 * 1 * 16)
            val interCache = FloatArray(2 * 1 * 33 * 16)

            val specShape = longArrayOf(1L, 257L, 1L, 2L)
            val convShape = longArrayOf(2L, 1L, 16L, 16L, 33L)
            val traShape = longArrayOf(2L, 3L, 1L, 1L, 16L)
            val interShape = longArrayOf(2L, 1L, 33L, 16L)

            val inputNames = session.inputNames.toList()
            val specName = inputNames.firstOrNull { it.contains("spec") || it.contains("mix") } ?: inputNames[0]
            val convName = inputNames.firstOrNull { it.contains("conv") } ?: inputNames[1]
            val traName = inputNames.firstOrNull { it.contains("tra") } ?: inputNames[2]
            val interName = inputNames.firstOrNull { it.contains("inter") } ?: inputNames[3]

            val totalHops = paddedLen / GTCRN_HOP
            for (h in 0 until totalHops) {
                if (h % 16 == 0) {
                    currentCoroutineContext().ensureActive()
                    onProgress((h.toFloat() / totalHops.coerceAtLeast(1)).coerceIn(0f, 0.99f))
                }
                System.arraycopy(inBuffer, GTCRN_HOP, inBuffer, 0, GTCRN_HOP)
                System.arraycopy(padded, h * GTCRN_HOP, inBuffer, GTCRN_HOP, GTCRN_HOP)
                CalyNativeEngine.gtcrnExtractSpec(inBuffer, specBuf)

                val tSpec = OnnxTensor.createTensor(env, FloatBuffer.wrap(specBuf), specShape)
                val tConv = OnnxTensor.createTensor(env, FloatBuffer.wrap(convCache), convShape)
                val tTra = OnnxTensor.createTensor(env, FloatBuffer.wrap(traCache), traShape)
                val tInter = OnnxTensor.createTensor(env, FloatBuffer.wrap(interCache), interShape)
                var result: OrtSession.Result? = null
                try {
                    result = session.run(mapOf(specName to tSpec, convName to tConv, traName to tTra, interName to tInter))
                    extractFloatTensor(result[0] as OnnxTensor, specBuf)
                    extractFloatTensor(result[1] as OnnxTensor, convCache)
                    extractFloatTensor(result[2] as OnnxTensor, traCache)
                    extractFloatTensor(result[3] as OnnxTensor, interCache)
                } finally {
                    result?.close()
                    tSpec.close()
                    tConv.close()
                    tTra.close()
                    tInter.close()
                }

                CalyNativeEngine.gtcrnSynthesize(specBuf, synthFrame)

                val outOffset = h * GTCRN_HOP
                for (i in 0 until GTCRN_HOP) {
                    val sample = outBuffer[i] + synthFrame[i]
                    output[outOffset + i] = if (sample.isFinite()) sample else 0f
                }
                for (i in 0 until GTCRN_HOP) {
                    outBuffer[i] = outBuffer[i + GTCRN_HOP] + synthFrame[i + GTCRN_HOP]
                }
                for (i in GTCRN_HOP until GTCRN_WIN) {
                    outBuffer[i] = 0f
                }
            }
            onProgress(1f)
            val trimmed = FloatArray(totalLen)
            val shift = min(GTCRN_HOP, paddedLen - totalLen)
            System.arraycopy(output, shift.coerceAtLeast(0), trimmed, 0, totalLen)
            return trimmed
        } finally {
            session.close()
            opts.close()
        }
    }

    private suspend fun runMossFormer2Inference(
        modelPath: String,
        audio48k: FloatArray,
        onProgress: (Float) -> Unit
    ): FloatArray {
        val env = OrtEnvironment.getEnvironment()
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 8))
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }
        val session = env.createSession(modelPath, opts)
        try {
            val inputName = session.inputNames.first()
            val totalLen = audio48k.size
            val outAcc = FloatArray(totalLen)
            val weightAcc = FloatArray(totalLen)

            val chunkBuf = FloatArray(MOSS_CHUNK_SAMPLES)
            val fbanks = FloatArray(MOSS_FRAMES * 180)
            val stftReal = FloatArray(MOSS_FRAMES * MOSS_FREQ_BINS)
            val stftImag = FloatArray(MOSS_FRAMES * MOSS_FREQ_BINS)
            val maskBuf = FloatArray(MOSS_FRAMES * MOSS_FREQ_BINS)
            val inputShape = longArrayOf(1L, MOSS_FRAMES.toLong(), 180L)

            val overlapSamples = MOSS_CHUNK_SAMPLES - MOSS_STRIDE_SAMPLES
            val chunkCount = if (totalLen <= MOSS_CHUNK_SAMPLES) {
                1
            } else {
                ((totalLen - MOSS_CHUNK_SAMPLES + MOSS_STRIDE_SAMPLES - 1) / MOSS_STRIDE_SAMPLES) + 1
            }

            for (c in 0 until chunkCount) {
                currentCoroutineContext().ensureActive()
                onProgress((c.toFloat() / chunkCount.coerceAtLeast(1)).coerceIn(0f, 0.96f))

                val startIdx = if (c == chunkCount - 1 && totalLen > MOSS_CHUNK_SAMPLES) {
                    totalLen - MOSS_CHUNK_SAMPLES
                } else {
                    c * MOSS_STRIDE_SAMPLES
                }
                val copyLen = min(MOSS_CHUNK_SAMPLES, totalLen - startIdx).coerceAtLeast(0)
                chunkBuf.fill(0f)
                if (copyLen > 0) System.arraycopy(audio48k, startIdx, chunkBuf, 0, copyLen)

                CalyNativeEngine.mossComputeChunk(chunkBuf, MOSS_FRAMES, fbanks, stftReal, stftImag)

                val tIn = OnnxTensor.createTensor(env, FloatBuffer.wrap(fbanks), inputShape)
                var result: OrtSession.Result? = null
                try {
                    result = session.run(mapOf(inputName to tIn))
                    extractFloatTensor(result[0] as OnnxTensor, maskBuf)
                } finally {
                    result?.close()
                    tIn.close()
                }

                val cleanChunk = CalyNativeEngine.mossSynthesizeChunk(
                    stftReal = stftReal,
                    stftImag = stftImag,
                    mask = maskBuf,
                    numFrames = MOSS_FRAMES,
                    outSampleCount = MOSS_CHUNK_SAMPLES
                )

                val fadeIn = c > 0
                val fadeOut = c < chunkCount - 1
                for (i in 0 until copyLen) {
                    var w = 1f
                    if (fadeIn && i < overlapSamples) {
                        val t = i.toFloat() / overlapSamples.toFloat()
                        w = (0.5 - 0.5 * cos(PI * t)).toFloat()
                    } else if (fadeOut && i >= copyLen - overlapSamples) {
                        val t = (copyLen - 1 - i).toFloat() / overlapSamples.toFloat()
                        w = (0.5 - 0.5 * cos(PI * t)).toFloat()
                    }
                    outAcc[startIdx + i] += cleanChunk[i] * w
                    weightAcc[startIdx + i] += w
                }
            }

            for (i in 0 until totalLen) {
                val denom = if (weightAcc[i] > 1e-4f) weightAcc[i] else 1f
                outAcc[i] = (outAcc[i] / denom).coerceIn(-1.5f, 1.5f)
            }
            onProgress(1f)
            return outAcc
        } finally {
            session.close()
            opts.close()
        }
    }

    private fun extractFloatTensor(tensor: OnnxTensor, dst: FloatArray) {
        val fb = tensor.floatBuffer
        val count = min(dst.size, fb.remaining())
        fb.get(dst, 0, count)
    }

    private fun resampleLinear(input: FloatArray, srcSr: Int, dstSr: Int): FloatArray {
        if (srcSr == dstSr || input.isEmpty()) return input.copyOf()
        val outLen = ((input.size.toLong() * dstSr.toLong()) / srcSr.toLong()).toInt().coerceAtLeast(1)
        return resampleLinearToLength(input, outLen)
    }

    private fun resampleLinearToLength(input: FloatArray, outLen: Int): FloatArray {
        if (input.isEmpty() || outLen <= 0) return FloatArray(0)
        if (input.size == outLen) return input.copyOf()
        val out = FloatArray(outLen)
        val scale = (input.size - 1).toDouble() / (outLen - 1).coerceAtLeast(1).toDouble()
        for (i in 0 until outLen) {
            val pos = i * scale
            val i0 = pos.toInt().coerceIn(0, input.lastIndex)
            val i1 = (i0 + 1).coerceIn(0, input.lastIndex)
            val frac = (pos - i0).toFloat()
            out[i] = input[i0] + (input[i1] - input[i0]) * frac
        }
        return out
    }

    private fun saveFloatArray(file: File, data: FloatArray) {
        DataOutputStream(BufferedOutputStream(FileOutputStream(file), 64 * 1024)).use { out ->
            out.writeInt(data.size)
            val bb = ByteBuffer.allocate(min(data.size, 8192) * 4).order(ByteOrder.LITTLE_ENDIAN)
            var idx = 0
            while (idx < data.size) {
                val chunk = min(8192, data.size - idx)
                bb.clear()
                for (i in 0 until chunk) bb.putFloat(data[idx + i])
                out.write(bb.array(), 0, chunk * 4)
                idx += chunk
            }
        }
    }

    private fun readFloatArray(file: File): FloatArray? = runCatching {
        DataInputStream(BufferedInputStream(FileInputStream(file), 64 * 1024)).use { input ->
            val len = input.readInt()
            if (len <= 0 || len > 100_000_000) return@runCatching null
            val bytes = ByteArray(len * 4)
            input.readFully(bytes)
            val out = FloatArray(len)
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(out)
            out
        }
    }.getOrNull()

    private fun cleanupOldWavForClip(clipId: String) {
        DesktopPaths.voiceCacheDir.listFiles { f ->
            f.name.startsWith("${clipId}_enhanced_") && f.name.endsWith(".wav")
        }?.forEach { runCatching { it.delete() } }
    }

    private fun writeWav16BitMono(file: File, samples: ShortArray, sampleRate: Int) {
        val dataSize = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize)
        }
        BufferedOutputStream(FileOutputStream(file), 64 * 1024).use { out ->
            out.write(header.array())
            val buf = ByteArray(16 * 1024)
            var pos = 0
            for (v in samples) {
                buf[pos++] = (v.toInt() and 0xFF).toByte()
                buf[pos++] = ((v.toInt() ushr 8) and 0xFF).toByte()
                if (pos == buf.size) {
                    out.write(buf, 0, pos)
                    pos = 0
                }
            }
            if (pos > 0) out.write(buf, 0, pos)
        }
    }

    internal suspend fun downloadFileAtomic(
        urlStr: String,
        dest: File,
        fallbackTotalBytes: Long,
        onProgress: (Float, String) -> Unit
    ) {
        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        if (tmp.exists()) tmp.delete()

        var currentUrl = urlStr
        var conn: HttpURLConnection? = null
        try {
            var redirects = 0
            while (redirects < 6) {
                currentCoroutineContext().ensureActive()
                val connection = (URI(currentUrl).toURL().openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "CalyStudio-Desktop/1.0")
                }
                val code = connection.responseCode
                if (code in 301..308) {
                    val loc = connection.getHeaderField("Location")
                    connection.disconnect()
                    if (loc.isNullOrBlank()) throw IllegalStateException("Redirect vazio")
                    currentUrl = if (loc.startsWith("http")) loc else URI(currentUrl).resolve(loc).toString()
                    redirects++
                } else if (code == HttpURLConnection.HTTP_OK) {
                    conn = connection
                    break
                } else {
                    connection.disconnect()
                    throw IllegalStateException("Erro HTTP $code ao baixar modelo")
                }
            }
            val activeConn = conn ?: throw IllegalStateException("Falha ao conectar para download")
            val totalBytes = activeConn.contentLengthLong.takeIf { it > 0L } ?: fallbackTotalBytes
            var downloaded = 0L
            val buffer = ByteArray(64 * 1024)

            BufferedInputStream(activeConn.inputStream, 64 * 1024).use { input ->
                BufferedOutputStream(FileOutputStream(tmp), 64 * 1024).use { output ->
                    var lastEmitNs = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.nanoTime()
                        if (now - lastEmitNs >= 80_000_000L || downloaded >= totalBytes) {
                            lastEmitNs = now
                            val frac = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                            val mbDone = downloaded / (1024f * 1024f)
                            val mbTot = totalBytes / (1024f * 1024f)
                            onProgress(frac, String.format(Locale.US, "%.1f / %.1f MB", mbDone, mbTot))
                        }
                    }
                    output.flush()
                }
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
        } catch (t: Throwable) {
            runCatching { tmp.delete() }
            throw t
        } finally {
            conn?.disconnect()
        }
    }
}
