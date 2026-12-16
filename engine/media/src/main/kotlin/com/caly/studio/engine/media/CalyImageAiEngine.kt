package com.caly.studio.engine.media

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.caly.studio.core.model.HardwareProfile
import com.caly.studio.core.model.HardwareTier
import com.caly.studio.core.model.ImageEnhanceModel
import com.caly.studio.core.model.ImageEnhancePreset
import com.caly.studio.core.model.ImageScaleFactor
import com.caly.studio.engine.nativecore.CalyNativeEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.FloatBuffer
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ImageAiStage {
    IDLE,
    DOWNLOADING_MODEL,
    PREPARING_IMAGE,
    ENHANCING_AI,
    FINISHING,
    COMPLETED,
    FAILED
}

data class ImageAiProgress(
    val stage: ImageAiStage = ImageAiStage.IDLE,
    val progress: Float = 0f,
    val detail: String = "",
    val model: ImageEnhanceModel = ImageEnhanceModel.FAST_V3,
    val clipId: String? = null,
    val currentTile: Int = 0,
    val totalTiles: Int = 0
)

data class ImageEnhanceResult(
    val outputPath: String,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val outputWidth: Int,
    val outputHeight: Int
)

object CalyImageAiEngine {
    private const val TILE_OVERLAP = 16
    private const val MODEL_NATIVE_SCALE = 4

    private const val FAST_V3_URL =
        "https://huggingface.co/CoderViking/realesr-general-x4v3-onnx/resolve/main/realesr-general-x4v3.onnx"
    private const val ULTRA_PLKSR_URL =
        "https://huggingface.co/darktable-org/upscale-realplksr-onnx/resolve/main/onnx/model_x4.onnx"
    private const val ANIME_6B_URL =
        "https://huggingface.co/deepghs/imgutils-models/resolve/main/real_esrgan/RealESRGAN_x4plus_anime_6B.onnx"

    fun modelFile(context: Context, model: ImageEnhanceModel): File {
        val dir = File(context.filesDir, "ai_image_models").apply { mkdirs() }
        return when (model) {
            ImageEnhanceModel.FAST_V3 -> File(dir, "realesr_general_x4v3.onnx")
            ImageEnhanceModel.ULTRA_PLKSR -> File(dir, "realplksr_x4.onnx")
            ImageEnhanceModel.ANIME_ART_6B -> File(dir, "realesrgan_x4plus_anime_6b.onnx")
        }
    }

    fun isModelDownloaded(context: Context, model: ImageEnhanceModel): Boolean {
        val file = modelFile(context, model)
        if (!file.exists()) return false
        return when (model) {
            ImageEnhanceModel.FAST_V3 -> file.length() >= 3_500_000L
            ImageEnhanceModel.ULTRA_PLKSR -> file.length() >= 20_000_000L
            ImageEnhanceModel.ANIME_ART_6B -> file.length() >= 12_000_000L
        }
    }

    fun deleteModel(context: Context, model: ImageEnhanceModel) {
        runCatching { modelFile(context, model).delete() }
    }

    private fun cacheDir(context: Context): File =
        File(context.filesDir, "image_ai_cache").apply { mkdirs() }

    private fun origStemFile(
        context: Context,
        clipId: String,
        model: ImageEnhanceModel,
        scaleFactor: ImageScaleFactor
    ): File = File(cacheDir(context), "${clipId}_${model.name}_${scaleFactor.name}_orig.png")

    private fun aiStemFile(
        context: Context,
        clipId: String,
        model: ImageEnhanceModel,
        scaleFactor: ImageScaleFactor
    ): File = File(cacheDir(context), "${clipId}_${model.name}_${scaleFactor.name}_ai.png")

    fun enhancedPngFile(context: Context, clipId: String, nonce: Long): File =
        File(cacheDir(context), "${clipId}_enhanced_${nonce}.png")

    fun hasCachedStems(
        context: Context,
        clipId: String,
        model: ImageEnhanceModel,
        scaleFactor: ImageScaleFactor
    ): Boolean {
        val orig = origStemFile(context, clipId, model, scaleFactor)
        val ai = aiStemFile(context, clipId, model, scaleFactor)
        return orig.exists() && ai.exists() && orig.length() > 128L && ai.length() > 128L
    }

    fun maxOutputEdgeForHardware(profile: HardwareProfile?): Int = when (profile?.tier) {
        HardwareTier.FLAGSHIP -> 3840
        HardwareTier.MID_RANGE -> 2880
        HardwareTier.ENTRY -> 2160
        null -> 2880
    }

    fun computeTargetDimensions(
        srcW: Int,
        srcH: Int,
        scaleFactor: ImageScaleFactor,
        profile: HardwareProfile?
    ): Pair<Int, Int> {
        val safeW = srcW.coerceAtLeast(2)
        val safeH = srcH.coerceAtLeast(2)
        val rawW = safeW * scaleFactor.multiplier
        val rawH = safeH * scaleFactor.multiplier
        val maxEdge = maxOutputEdgeForHardware(profile)
        val currentMax = max(rawW, rawH)
        val clamped = if (currentMax > maxEdge) {
            val ratio = maxEdge.toFloat() / currentMax.toFloat()
            val cw = (rawW * ratio).roundToInt().coerceAtLeast(safeW).coerceAtMost(maxEdge)
            val ch = (rawH * ratio).roundToInt().coerceAtLeast(safeH).coerceAtMost(maxEdge)
            cw to ch
        } else {
            rawW to rawH
        }
        return ((clamped.first / 2) * 2).coerceAtLeast(2) to ((clamped.second / 2) * 2).coerceAtLeast(2)
    }

    suspend fun downloadModel(
        context: Context,
        model: ImageEnhanceModel,
        onProgress: (Float, String) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val dest = modelFile(context, model)
        if (isModelDownloaded(context, model)) {
            onProgress(1f, "Modelo pronto")
            return@withContext dest
        }
        val (url, fallbackBytes) = when (model) {
            ImageEnhanceModel.FAST_V3 -> FAST_V3_URL to 4_866_417L
            ImageEnhanceModel.ULTRA_PLKSR -> ULTRA_PLKSR_URL to 29_711_010L
            ImageEnhanceModel.ANIME_ART_6B -> ANIME_6B_URL to 17_906_556L
        }
        downloadFileAtomic(url, dest, fallbackBytes, onProgress)
        onProgress(1f, "Modelo baixado")
        dest
    }

    suspend fun enhanceClipImage(
        context: Context,
        clipId: String,
        mediaUri: String,
        model: ImageEnhanceModel,
        preset: ImageEnhancePreset,
        scaleFactor: ImageScaleFactor,
        strength: Float,
        hardwareProfile: HardwareProfile?,
        onUpdate: (ImageAiProgress) -> Unit
    ): ImageEnhanceResult = withContext(Dispatchers.Default) {
        if (!isModelDownloaded(context, model)) {
            onUpdate(
                ImageAiProgress(
                    stage = ImageAiStage.DOWNLOADING_MODEL,
                    progress = 0f,
                    detail = "Conectando ao servidor...",
                    model = model,
                    clipId = clipId
                )
            )
            downloadModel(context, model) { frac, detail ->
                onUpdate(
                    ImageAiProgress(
                        stage = ImageAiStage.DOWNLOADING_MODEL,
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
            ImageAiProgress(
                stage = ImageAiStage.PREPARING_IMAGE,
                progress = 0.25f,
                detail = "Analisando resolução e nitidez...",
                model = model,
                clipId = clipId
            )
        )

        val decodedBitmap = decodeOrientedBitmap(context, mediaUri, maxInputEdge = 1600)
            ?: throw IllegalStateException("Não foi possível abrir esta imagem")
        val srcW = decodedBitmap.width.coerceAtLeast(2)
        val srcH = decodedBitmap.height.coerceAtLeast(2)

        val (targetW, targetH) = computeTargetDimensions(srcW, srcH, scaleFactor, hardwareProfile)
        val use2xDownsample = scaleFactor == ImageScaleFactor.X2
        val accumScale = if (use2xDownsample) 2 else MODEL_NATIVE_SCALE

        val maxWorkW = (targetW / accumScale).coerceAtLeast(16)
        val maxWorkH = (targetH / accumScale).coerceAtLeast(16)
        val workBitmap = if (srcW > maxWorkW || srcH > maxWorkH) {
            val scale = min(maxWorkW.toFloat() / srcW.toFloat(), maxWorkH.toFloat() / srcH.toFloat())
            val w = (srcW * scale).roundToInt().coerceAtLeast(16)
            val h = (srcH * scale).roundToInt().coerceAtLeast(16)
            val srcPixels = IntArray(srcW * srcH)
            decodedBitmap.getPixels(srcPixels, 0, srcW, 0, 0, srcW, srcH)
            val resized = CalyNativeEngine.resizeArgbLanczos3(srcPixels, srcW, srcH, w, h)
            Bitmap.createBitmap(resized, w, h, Bitmap.Config.ARGB_8888)
        } else {
            decodedBitmap
        }

        val workW = workBitmap.width
        val workH = workBitmap.height
        val workPixels = IntArray(workW * workH)
        workBitmap.getPixels(workPixels, 0, workW, 0, 0, workW, workH)

        val srcPixelsFull = if (workBitmap === decodedBitmap) {
            workPixels
        } else {
            IntArray(srcW * srcH).also {
                decodedBitmap.getPixels(it, 0, srcW, 0, 0, srcW, srcH)
            }
        }
        if (workBitmap !== decodedBitmap) {
            workBitmap.recycle()
        }
        decodedBitmap.recycle()

        currentCoroutineContext().ensureActive()
        onUpdate(
            ImageAiProgress(
                stage = ImageAiStage.ENHANCING_AI,
                progress = 0.02f,
                detail = "Iniciando ${model.label}...",
                model = model,
                clipId = clipId
            )
        )

        val modelPath = modelFile(context, model).absolutePath
        val aiAccumW = workW * accumScale
        val aiAccumH = workH * accumScale
        val aiAccumArgb = runTiledSuperResolution(
            modelPath = modelPath,
            workPixels = workPixels,
            workW = workW,
            workH = workH,
            use2xDownsample = use2xDownsample,
            hardwareProfile = hardwareProfile,
            onTileProgress = { doneTiles, totalTiles ->
                val frac = (doneTiles.toFloat() / totalTiles.coerceAtLeast(1).toFloat()).coerceIn(0f, 0.99f)
                onUpdate(
                    ImageAiProgress(
                        stage = ImageAiStage.ENHANCING_AI,
                        progress = frac,
                        detail = "Recriando detalhes - bloco $doneTiles de $totalTiles",
                        model = model,
                        clipId = clipId,
                        currentTile = doneTiles,
                        totalTiles = totalTiles
                    )
                )
            }
        )

        currentCoroutineContext().ensureActive()
        onUpdate(
            ImageAiProgress(
                stage = ImageAiStage.FINISHING,
                progress = 0.35f,
                detail = "Preservando nitidez e transparência...",
                model = model,
                clipId = clipId
            )
        )

        val aiScaledArgb = if (aiAccumW == targetW && aiAccumH == targetH) {
            aiAccumArgb
        } else {
            CalyNativeEngine.resizeArgbLanczos3(aiAccumArgb, aiAccumW, aiAccumH, targetW, targetH)
        }
        val origScaledArgb = CalyNativeEngine.resizeArgbLanczos3(srcPixelsFull, srcW, srcH, targetW, targetH)

        onUpdate(
            ImageAiProgress(
                stage = ImageAiStage.FINISHING,
                progress = 0.72f,
                detail = "Aplicando acabamento ${preset.label}...",
                model = model,
                clipId = clipId
            )
        )

        saveArgbPng(origStemFile(context, clipId, model, scaleFactor), origScaledArgb, targetW, targetH)
        saveArgbPng(aiStemFile(context, clipId, model, scaleFactor), aiScaledArgb, targetW, targetH)

        val finishedArgb = CalyNativeEngine.finishEnhancedImage(
            origScaledArgb = origScaledArgb,
            aiScaledArgb = aiScaledArgb,
            width = targetW,
            height = targetH,
            presetOrdinal = preset.ordinal,
            strength = strength
        )

        cleanupOldEnhancedForClip(context, clipId)
        val outFile = enhancedPngFile(context, clipId, System.currentTimeMillis())
        saveArgbPng(outFile, finishedArgb, targetW, targetH)

        onUpdate(
            ImageAiProgress(
                stage = ImageAiStage.COMPLETED,
                progress = 1f,
                detail = "${srcW}x${srcH} -> ${targetW}x${targetH}",
                model = model,
                clipId = clipId
            )
        )

        ImageEnhanceResult(
            outputPath = outFile.absolutePath,
            sourceWidth = srcW,
            sourceHeight = srcH,
            outputWidth = targetW,
            outputHeight = targetH
        )
    }

    suspend fun remasterFromCache(
        context: Context,
        clipId: String,
        model: ImageEnhanceModel,
        scaleFactor: ImageScaleFactor,
        preset: ImageEnhancePreset,
        strength: Float
    ): String? = withContext(Dispatchers.Default) {
        if (!hasCachedStems(context, clipId, model, scaleFactor)) return@withContext null
        val origBmp = BitmapFactory.decodeFile(origStemFile(context, clipId, model, scaleFactor).absolutePath)
            ?: return@withContext null
        val aiBmp = BitmapFactory.decodeFile(aiStemFile(context, clipId, model, scaleFactor).absolutePath)
            ?: run {
                origBmp.recycle()
                return@withContext null
            }
        try {
            val w = min(origBmp.width, aiBmp.width)
            val h = min(origBmp.height, aiBmp.height)
            if (w <= 0 || h <= 0) return@withContext null
            val origPx = IntArray(w * h)
            val aiPx = IntArray(w * h)
            origBmp.getPixels(origPx, 0, w, 0, 0, w, h)
            aiBmp.getPixels(aiPx, 0, w, 0, 0, w, h)
            val finished = CalyNativeEngine.finishEnhancedImage(
                origScaledArgb = origPx,
                aiScaledArgb = aiPx,
                width = w,
                height = h,
                presetOrdinal = preset.ordinal,
                strength = strength
            )
            cleanupOldEnhancedForClip(context, clipId)
            val outFile = enhancedPngFile(context, clipId, System.currentTimeMillis())
            saveArgbPng(outFile, finished, w, h)
            outFile.absolutePath
        } finally {
            origBmp.recycle()
            aiBmp.recycle()
        }
    }

    private suspend fun runTiledSuperResolution(
        modelPath: String,
        workPixels: IntArray,
        workW: Int,
        workH: Int,
        use2xDownsample: Boolean,
        hardwareProfile: HardwareProfile?,
        onTileProgress: (Int, Int) -> Unit
    ): IntArray {
        val env = OrtEnvironment.getEnvironment()
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 4))
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }
        val session = env.createSession(modelPath, opts)
        try {
            val inputName = session.inputNames.first()
            val inputInfo = session.inputInfo[inputName]?.info as? TensorInfo
            val declaredH = inputInfo?.shape?.getOrNull(2)?.toInt() ?: -1
            val declaredW = inputInfo?.shape?.getOrNull(3)?.toInt() ?: -1

            val preferredTile = when (hardwareProfile?.tier) {
                HardwareTier.FLAGSHIP -> 256
                HardwareTier.MID_RANGE -> 192
                HardwareTier.ENTRY -> 128
                null -> 192
            }
            val tileW = if (declaredW > 0) declaredW else min(preferredTile, max(64, align16(workW)))
            val tileH = if (declaredH > 0) declaredH else min(preferredTile, max(64, align16(workH)))
            val overlapX = if (workW <= tileW) 0 else min(TILE_OVERLAP, tileW / 4)
            val overlapY = if (workH <= tileH) 0 else min(TILE_OVERLAP, tileH / 4)

            val xs = buildTilePositions(workW, tileW, overlapX)
            val ys = buildTilePositions(workH, tileH, overlapY)
            val totalTiles = xs.size * ys.size

            val accumScale = if (use2xDownsample) 2 else MODEL_NATIVE_SCALE
            val outW = workW * accumScale
            val outH = workH * accumScale
            val tileEffW = tileW * accumScale
            val tileEffH = tileH * accumScale
            val overlapOutX = overlapX * accumScale
            val overlapOutY = overlapY * accumScale

            val stripH = min(outH, tileEffH + overlapOutY + 16)
            val stripRgb = FloatArray(outW * stripH * 3)
            val stripWeight = FloatArray(outW * stripH)
            val finalArgb = IntArray(outW * outH)

            val tileInputNchw = FloatArray(3 * tileW * tileH)
            val inputShape = longArrayOf(1L, 3L, tileH.toLong(), tileW.toLong())
            var tileOutputNchw = FloatArray(3 * tileW * MODEL_NATIVE_SCALE * tileH * MODEL_NATIVE_SCALE)

            var stripTopY = 0
            var completedTiles = 0

            fun flushStripRows(flushCount: Int) {
                val safeFlush = flushCount.coerceIn(0, (outH - stripTopY).coerceAtLeast(0))
                if (safeFlush <= 0) return
                val rowPixels = CalyNativeEngine.finalizeAccumRgbToArgb(
                    accumRgb = stripRgb,
                    accumWeight = stripWeight,
                    width = outW,
                    height = safeFlush
                )
                System.arraycopy(rowPixels, 0, finalArgb, stripTopY * outW, safeFlush * outW)

                val remainingRows = (stripH - safeFlush).coerceAtLeast(0)
                if (remainingRows > 0) {
                    System.arraycopy(stripRgb, safeFlush * outW * 3, stripRgb, 0, remainingRows * outW * 3)
                    System.arraycopy(stripWeight, safeFlush * outW, stripWeight, 0, remainingRows * outW)
                }
                stripRgb.fill(0f, remainingRows * outW * 3, stripRgb.size)
                stripWeight.fill(0f, remainingRows * outW, stripWeight.size)
                stripTopY += safeFlush
            }

            for ((rowIdx, ty) in ys.withIndex()) {
                val dstRowY = ty * accumScale
                if (dstRowY > stripTopY) {
                    flushStripRows(dstRowY - stripTopY)
                }

                for ((colIdx, tx) in xs.withIndex()) {
                    currentCoroutineContext().ensureActive()

                    CalyNativeEngine.extractRgbTileNchw(
                        argbPixels = workPixels,
                        imgW = workW,
                        imgH = workH,
                        tileX = tx,
                        tileY = ty,
                        tileW = tileW,
                        tileH = tileH,
                        outNchw = tileInputNchw
                    )

                    val inputTensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(tileInputNchw), inputShape)
                    var result: OrtSession.Result? = null
                    var rawOutW = tileW * MODEL_NATIVE_SCALE
                    var rawOutH = tileH * MODEL_NATIVE_SCALE
                    try {
                        result = session.run(mapOf(inputName to inputTensor))
                        val outTensor = result[0] as OnnxTensor
                        val outShape = outTensor.info.shape
                        if (outShape.size >= 4) {
                            rawOutH = outShape[2].toInt().coerceAtLeast(tileH)
                            rawOutW = outShape[3].toInt().coerceAtLeast(tileW)
                        }
                        val needed = 3 * rawOutW * rawOutH
                        if (tileOutputNchw.size < needed) {
                            tileOutputNchw = FloatArray(needed)
                        }
                        val fb = outTensor.floatBuffer
                        val count = min(needed, fb.remaining())
                        fb.get(tileOutputNchw, 0, count)
                    } finally {
                        result?.close()
                        inputTensor.close()
                    }

                    val featherL = if (colIdx > 0) overlapOutX else 0
                    val featherR = if (colIdx < xs.lastIndex) overlapOutX else 0
                    val featherT = if (rowIdx > 0) overlapOutY else 0
                    val featherB = if (rowIdx < ys.lastIndex) overlapOutY else 0

                    val actualDs2x = use2xDownsample && rawOutW >= tileEffW * 2 && rawOutH >= tileEffH * 2
                    CalyNativeEngine.accumulateRgbTile(
                        tileNchw = tileOutputNchw,
                        tileW = rawOutW,
                        tileH = rawOutH,
                        downsample2x = actualDs2x,
                        dstX = tx * accumScale,
                        dstY = dstRowY - stripTopY,
                        outW = outW,
                        outH = stripH,
                        featherLeft = featherL,
                        featherTop = featherT,
                        featherRight = featherR,
                        featherBottom = featherB,
                        accumRgb = stripRgb,
                        accumWeight = stripWeight
                    )

                    completedTiles++
                    onTileProgress(completedTiles, totalTiles)
                }
            }

            if (stripTopY < outH) {
                flushStripRows(outH - stripTopY)
            }
            return finalArgb
        } finally {
            session.close()
            opts.close()
        }
    }

    private fun buildTilePositions(totalLen: Int, tileSize: Int, overlap: Int): List<Int> {
        if (totalLen <= tileSize) return listOf(0)
        val stride = (tileSize - overlap).coerceAtLeast(16)
        val positions = mutableListOf<Int>()
        var pos = 0
        while (pos + tileSize < totalLen) {
            positions += pos
            pos += stride
        }
        val last = (totalLen - tileSize).coerceAtLeast(0)
        if (positions.isEmpty() || positions.last() != last) {
            positions += last
        }
        return positions
    }

    private fun align16(v: Int): Int = ((v + 15) / 16) * 16

    fun decodeOrientedBitmap(context: Context, uriString: String, maxInputEdge: Int = 2048): Bitmap? {
        return runCatching {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            while (maxDim / (sample * 2) >= maxInputEdge) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@runCatching null

            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.postRotate(90f)
                    matrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.postRotate(270f)
                    matrix.postScale(-1f, 1f)
                }
                else -> return@runCatching raw
            }
            val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            if (rotated !== raw) raw.recycle()
            rotated
        }.getOrNull()
    }

    private fun saveArgbPng(file: File, pixels: IntArray, width: Int, height: Int) {
        val bmp = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        try {
            BufferedOutputStream(FileOutputStream(file), 64 * 1024).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            }
        } finally {
            bmp.recycle()
        }
    }

    private fun cleanupOldEnhancedForClip(context: Context, clipId: String) {
        cacheDir(context).listFiles()?.forEach { file ->
            if (file.name.startsWith("${clipId}_enhanced_") && file.name.endsWith(".png")) {
                runCatching { file.delete() }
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
