package com.caly.studio.engine.media

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.caly.studio.core.model.VoiceEnhanceModel
import com.caly.studio.core.model.VoiceEnhancePreset
import com.caly.studio.engine.nativecore.CalyNativeEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min

enum class VoiceAiStage {
    IDLE,
    DOWNLOADING_MODEL,
    DECODING_AUDIO,
    ENHANCING_AI,
    MASTERING,
    COMPLETED,
    FAILED
}

data class VoiceAiProgress(
    val stage: VoiceAiStage = VoiceAiStage.IDLE,
    val progress: Float = 0f,
    val detail: String = "",
    val model: VoiceEnhanceModel = VoiceEnhanceModel.STUDIO_FAST,
    val clipId: String? = null
)

object CalyVoiceAiEngine {
    private const val TARGET_OUTPUT_SR = 48_000
    private const val GTCRN_SR = 16_000
    private const val GTCRN_WIN = 512
    private const val GTCRN_HOP = 256
    private const val MOSS_SR = 48_000
    private const val MOSS_CHUNK_SAMPLES = 192_000
    private const val MOSS_STRIDE_SAMPLES = 144_000
    private const val MOSS_FRAMES = 496
    private const val MOSS_FREQ_BINS = 961

    private const val GTCRN_URL = "https://huggingface.co/Vasubuha/gtcrn-speech-enhancement/resolve/main/gtcrn_stream.onnx"
    private const val GTCRN_DATA_URL = "https://huggingface.co/Vasubuha/gtcrn-speech-enhancement/resolve/main/gtcrn_stream.onnx.data"
    private const val MOSS_URL = "https://huggingface.co/ipsilondev/MossFormer2-SE-48K-ONNX/resolve/main/model.onnx"

    fun modelFile(context: Context, model: VoiceEnhanceModel): File {
        val dir = File(context.filesDir, "ai_models").apply { mkdirs() }
        return when (model) {
            VoiceEnhanceModel.STUDIO_FAST -> File(dir, "gtcrn_stream.onnx")
            VoiceEnhanceModel.ULTRA_48K -> File(dir, "mossformer2_se_48k.onnx")
        }
    }

    private fun modelDataFile(context: Context, model: VoiceEnhanceModel): File? {
        val dir = File(context.filesDir, "ai_models").apply { mkdirs() }
        return when (model) {
            VoiceEnhanceModel.STUDIO_FAST -> File(dir, "gtcrn_stream.onnx.data")
            VoiceEnhanceModel.ULTRA_48K -> null
        }
    }

    fun isModelDownloaded(context: Context, model: VoiceEnhanceModel): Boolean {
        val f = modelFile(context, model)
        return when (model) {
            VoiceEnhanceModel.STUDIO_FAST -> {
                val dataFile = modelDataFile(context, model)
                f.exists() && f.length() >= 400_000L &&
                    dataFile != null && dataFile.exists() && dataFile.length() >= 400_000L
            }
            VoiceEnhanceModel.ULTRA_48K -> f.exists() && f.length() >= 70_000_000L
        }
    }

    fun deleteModel(context: Context, model: VoiceEnhanceModel) {
        runCatching { modelFile(context, model).delete() }
        runCatching { modelDataFile(context, model)?.delete() }
    }

    private fun cacheDir(context: Context): File =
        File(context.filesDir, "voice_ai_cache").apply { mkdirs() }

    private fun dryCacheFile(context: Context, clipId: String, model: VoiceEnhanceModel): File =
        File(cacheDir(context), "${clipId}_${model.name}_dry.f32")

    private fun wetCacheFile(context: Context, clipId: String, model: VoiceEnhanceModel): File =
        File(cacheDir(context), "${clipId}_${model.name}_wet.f32")

    fun enhancedWavFile(context: Context, clipId: String, nonce: Long): File =
        File(cacheDir(context), "${clipId}_enhanced_${nonce}.wav")

    fun hasCachedStems(context: Context, clipId: String, model: VoiceEnhanceModel): Boolean {
        val dry = dryCacheFile(context, clipId, model)
        val wet = wetCacheFile(context, clipId, model)
        return dry.exists() && wet.exists() && dry.length() > 16L && wet.length() > 16L
    }

    suspend fun downloadModel(
        context: Context,
        model: VoiceEnhanceModel,
        onProgress: (Float, String) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val dest = modelFile(context, model)
        if (isModelDownloaded(context, model)) {
            onProgress(1f, "Modelo pronto")
            return@withContext dest
        }
        when (model) {
            VoiceEnhanceModel.STUDIO_FAST -> {
                val dataDest = modelDataFile(context, model)!!
                if (!dest.exists() || dest.length() < 400_000L) {
                    downloadFileAtomic(
                        urlStr = GTCRN_URL,
                        dest = dest,
                        fallbackTotalBytes = 754_057L
                    ) { frac, detail ->
                        onProgress(frac * 0.5f, "Baixando Voz Clara ($detail)")
                    }
                }
                if (!dataDest.exists() || dataDest.length() < 400_000L) {
                    downloadFileAtomic(
                        urlStr = GTCRN_DATA_URL,
                        dest = dataDest,
                        fallbackTotalBytes = 741_232L
                    ) { frac, detail ->
                        onProgress(0.5f + frac * 0.5f, "Finalizando Voz Clara ($detail)")
                    }
                }
                onProgress(1f, "Modelo baixado")
                dest
            }
            VoiceEnhanceModel.ULTRA_48K -> {
                downloadFileAtomic(
                    urlStr = MOSS_URL,
                    dest = dest,
                    fallbackTotalBytes = (model.sizeMb * 1024f * 1024f).toLong(),
                    onProgress = onProgress
                )
                onProgress(1f, "Modelo baixado")
                dest
            }
        }
    }

    private suspend fun downloadFileAtomic(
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
                val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "CalyStudio-Android/1.0")
                }
                val code = connection.responseCode
                if (code in 301..308) {
                    val loc = connection.getHeaderField("Location")
                    connection.disconnect()
                    if (loc.isNullOrBlank()) throw IllegalStateException("Redirect vazio")
                    currentUrl = if (loc.startsWith("http")) loc else URL(URL(currentUrl), loc).toString()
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
                            onProgress(frac, String.format(java.util.Locale.US, "%.1f / %.1f MB", mbDone, mbTot))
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

    suspend fun enhanceClipAudio(
        context: Context,
        clipId: String,
        mediaUri: String,
        model: VoiceEnhanceModel,
        preset: VoiceEnhancePreset,
        strength: Float,
        onUpdate: (VoiceAiProgress) -> Unit
    ): String = withContext(Dispatchers.Default) {
        if (!isModelDownloaded(context, model)) {
            onUpdate(
                VoiceAiProgress(
                    stage = VoiceAiStage.DOWNLOADING_MODEL,
                    progress = 0f,
                    detail = "Conectando...",
                    model = model,
                    clipId = clipId
                )
            )
            downloadModel(context, model) { frac, detail ->
                onUpdate(
                    VoiceAiProgress(
                        stage = VoiceAiStage.DOWNLOADING_MODEL,
                        progress = frac,
                        detail = detail,
                        model = model,
                        clipId = clipId
                    )
                )
            }
        }

        currentCoroutineContext().ensureActive()
        onUpdate(
            VoiceAiProgress(
                stage = VoiceAiStage.DECODING_AUDIO,
                progress = 0.05f,
                detail = "Extraindo faixa de áudio...",
                model = model,
                clipId = clipId
            )
        )

        val decoded = decodeMonoFloatAudio(context, mediaUri) { frac ->
            onUpdate(
                VoiceAiProgress(
                    stage = VoiceAiStage.DECODING_AUDIO,
                    progress = frac,
                    detail = "Decodificando áudio...",
                    model = model,
                    clipId = clipId
                )
            )
        }
        val dry48k = if (decoded.sampleRate == TARGET_OUTPUT_SR) {
            decoded.samples
        } else {
            resampleLinear(decoded.samples, decoded.sampleRate, TARGET_OUTPUT_SR)
        }
        if (dry48k.size < 256) {
            throw IllegalStateException("Faixa de áudio muito curta ou sem som")
        }

        currentCoroutineContext().ensureActive()
        onUpdate(
            VoiceAiProgress(
                stage = VoiceAiStage.ENHANCING_AI,
                progress = 0.02f,
                detail = if (model == VoiceEnhanceModel.ULTRA_48K) "Voz de Estúdio isolando sua voz..." else "Voz Clara limpando ruídos...",
                model = model,
                clipId = clipId
            )
        )

        val modelPath = modelFile(context, model).absolutePath
        val wet48k = when (model) {
            VoiceEnhanceModel.STUDIO_FAST -> {
                val pcm16k = resampleLinear(dry48k, TARGET_OUTPUT_SR, GTCRN_SR)
                val clean16k = runGtcrnInference(modelPath, pcm16k) { frac ->
                    onUpdate(
                        VoiceAiProgress(
                            stage = VoiceAiStage.ENHANCING_AI,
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
                        VoiceAiProgress(
                            stage = VoiceAiStage.ENHANCING_AI,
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
        onUpdate(
            VoiceAiProgress(
                stage = VoiceAiStage.MASTERING,
                progress = 0.85f,
                detail = "Aplicando acabamento de estúdio...",
                model = model,
                clipId = clipId
            )
        )

        saveFloatArray(dryCacheFile(context, clipId, model), dry48k)
        saveFloatArray(wetCacheFile(context, clipId, model), wet48k)

        cleanupOldWavForClip(context, clipId)
        val outWav = enhancedWavFile(context, clipId, System.currentTimeMillis())
        val mastered = CalyNativeEngine.applyBroadcastVoiceChain(
            dryPcm = dry48k,
            wetPcm = wet48k,
            sampleRate = TARGET_OUTPUT_SR,
            presetOrdinal = preset.ordinal,
            strength = strength
        )
        writeWav16BitMono(outWav, mastered, TARGET_OUTPUT_SR)

        onUpdate(
            VoiceAiProgress(
                stage = VoiceAiStage.COMPLETED,
                progress = 1f,
                detail = "Voz tratada pronta!",
                model = model,
                clipId = clipId
            )
        )
        outWav.absolutePath
    }

    suspend fun remasterFromCache(
        context: Context,
        clipId: String,
        model: VoiceEnhanceModel,
        preset: VoiceEnhancePreset,
        strength: Float
    ): String? = withContext(Dispatchers.Default) {
        if (!hasCachedStems(context, clipId, model)) return@withContext null
        val dry = readFloatArray(dryCacheFile(context, clipId, model)) ?: return@withContext null
        val wet = readFloatArray(wetCacheFile(context, clipId, model)) ?: return@withContext null
        val mastered = CalyNativeEngine.applyBroadcastVoiceChain(
            dryPcm = dry,
            wetPcm = wet,
            sampleRate = TARGET_OUTPUT_SR,
            presetOrdinal = preset.ordinal,
            strength = strength
        )
        cleanupOldWavForClip(context, clipId)
        val outWav = enhancedWavFile(context, clipId, System.currentTimeMillis())
        writeWav16BitMono(outWav, mastered, TARGET_OUTPUT_SR)
        outWav.absolutePath
    }

    private suspend fun runGtcrnInference(
        modelPath: String,
        audio16k: FloatArray,
        onProgress: (Float) -> Unit
    ): FloatArray {
        val env = OrtEnvironment.getEnvironment()
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 4))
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

            var convCache = FloatArray(2 * 1 * 16 * 16 * 33)
            var traCache = FloatArray(2 * 3 * 1 * 1 * 16)
            var interCache = FloatArray(2 * 1 * 33 * 16)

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
                    result = session.run(
                        mapOf(
                            specName to tSpec,
                            convName to tConv,
                            traName to tTra,
                            interName to tInter
                        )
                    )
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
            setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 4))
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
                if (copyLen > 0) {
                    System.arraycopy(audio48k, startIdx, chunkBuf, 0, copyLen)
                }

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

    private data class DecodedAudio(
        val samples: FloatArray,
        val sampleRate: Int
    )

    private suspend fun decodeMonoFloatAudio(
        context: Context,
        mediaUri: String,
        onProgress: (Float) -> Unit
    ): DecodedAudio = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, Uri.parse(mediaUri), null)
            var audioTrackIdx = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIdx < 0 || audioFormat == null) {
                throw IllegalStateException("Este clipe não possui faixa de áudio")
            }
            extractor.selectTrack(audioTrackIdx)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME)!!
            var sampleRate = audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channelCount = audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            val durationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
            } else {
                1L
            }

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(audioFormat, null, null, 0)
                start()
            }

            val chunks = ArrayList<FloatArray>(256)
            var totalSamples = 0
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var lastEmitNs = 0L

            while (!outputDone) {
                currentCoroutineContext().ensureActive()
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val read = extractor.readSampleData(inBuf, 0)
                        if (read < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val pts = extractor.sampleTime
                            codec.queueInputBuffer(inIdx, 0, read, pts, 0)
                            extractor.advance()
                            val now = System.nanoTime()
                            if (now - lastEmitNs >= 80_000_000L && durationUs > 1L) {
                                lastEmitNs = now
                                onProgress((pts.toFloat() / durationUs.toFloat()).coerceIn(0f, 0.98f))
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                if (outIdx >= 0) {
                    if (info.size > 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)!!
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortCount = info.size / 2
                        val frameCount = shortCount / channelCount
                        if (frameCount > 0) {
                            val mono = FloatArray(frameCount)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val invCh = 1f / (channelCount * 32768f)
                            for (f in 0 until frameCount) {
                                var sum = 0f
                                for (ch in 0 until channelCount) {
                                    sum += shortBuf.get()
                                }
                                mono[f] = sum * invCh
                            }
                            chunks += mono
                            totalSamples += frameCount
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val newFmt = codec.outputFormat
                    if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channelCount = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                    }
                }
            }

            val merged = FloatArray(totalSamples)
            var cursor = 0
            for (arr in chunks) {
                System.arraycopy(arr, 0, merged, cursor, arr.size)
                cursor += arr.size
            }
            onProgress(1f)
            DecodedAudio(merged, sampleRate)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun resampleLinear(input: FloatArray, fromSr: Int, toSr: Int): FloatArray {
        if (fromSr == toSr || input.isEmpty()) return input
        val outLen = ((input.size.toLong() * toSr) / fromSr).toInt().coerceAtLeast(1)
        return resampleLinearToLength(input, outLen)
    }

    private fun resampleLinearToLength(input: FloatArray, outLen: Int): FloatArray {
        if (input.size == outLen || input.isEmpty()) return input
        val out = FloatArray(outLen)
        val ratio = (input.size - 1).toDouble() / (outLen - 1).coerceAtLeast(1).toDouble()
        for (i in 0 until outLen) {
            val pos = i * ratio
            val idx = pos.toInt().coerceIn(0, input.lastIndex)
            val next = (idx + 1).coerceAtMost(input.lastIndex)
            val frac = (pos - idx).toFloat()
            out[i] = input[idx] * (1f - frac) + input[next] * frac
        }
        return out
    }

    private fun saveFloatArray(file: File, data: FloatArray) {
        val bytes = ByteArray(data.size * 4)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().put(data)
        BufferedOutputStream(FileOutputStream(file), 64 * 1024).use { it.write(bytes) }
    }

    private fun readFloatArray(file: File): FloatArray? {
        if (!file.exists() || file.length() < 4L) return null
        val bytes = file.readBytes()
        val count = bytes.size / 4
        val out = FloatArray(count)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(out)
        return out
    }

    private fun cleanupOldWavForClip(context: Context, clipId: String) {
        cacheDir(context).listFiles()?.forEach { file ->
            if (file.name.startsWith("${clipId}_enhanced_") && file.name.endsWith(".wav")) {
                runCatching { file.delete() }
            }
        }
    }

    private fun writeWav16BitMono(file: File, samples: ShortArray, sampleRate: Int) {
        val dataSize = samples.size * 2
        val byteRate = sampleRate * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        val pcmBytes = ByteArray(dataSize)
        ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples)
        BufferedOutputStream(FileOutputStream(file), 64 * 1024).use { out ->
            out.write(header.array())
            out.write(pcmBytes)
            out.flush()
        }
    }
}
