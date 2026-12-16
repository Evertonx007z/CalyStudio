package com.caly.studio.desktop.engine

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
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
import java.awt.image.BufferedImage
import java.io.File
import java.nio.FloatBuffer
import javax.imageio.ImageIO
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class DesktopImageAiStage {
    IDLE,
    DOWNLOADING_MODEL,
    PREPARING_IMAGE,
    ENHANCING_AI,
    FINISHING,
    COMPLETED,
    FAILED
}

data class DesktopImageAiProgress(
    val stage: DesktopImageAiStage = DesktopImageAiStage.IDLE,
    val progress: Float = 0f,
    val detail: String = "",
    val model: ImageEnhanceModel = ImageEnhanceModel.FAST_V3,
    val clipId: String? = null,
    val currentTile: Int = 0,
    val totalTiles: Int = 0
)

data class DesktopImageEnhanceResult(
    val outputPath: String,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val outputWidth: Int,
    val outputHeight: Int
)

object DesktopImageAiEngine {
    private const val TILE_OVERLAP = 16
    private const val MODEL_NATIVE_SCALE = 4

    private const val FAST_V3_URL =
        "https://huggingface.co/CoderViking/realesr-general-x4v3-onnx/resolve/main/realesr-general-x4v3.onnx"
    private const val ULTRA_PLKSR_URL =
        "https://huggingface.co/darktable-org/upscale-realplksr-onnx/resolve/main/onnx/model_x4.onnx"
    private const val ANIME_6B_URL =
        "https://huggingface.co/deepghs/imgutils-models/resolve/main/real_esrgan/RealESRGAN_x4plus_anime_6B.onnx"

    fun modelFile(model: ImageEnhanceModel): File = when (model) {
        ImageEnhanceModel.FAST_V3 -> File(DesktopPaths.imageModelsDir, "realesr_general_x4v3.onnx")
        ImageEnhanceModel.ULTRA_PLKSR -> File(DesktopPaths.imageModelsDir, "realplksr_x4.onnx")
        ImageEnhanceModel.ANIME_ART_6B -> File(DesktopPaths.imageModelsDir, "realesrgan_x4plus_anime_6b.onnx")
    }

    fun isModelDownloaded(model: ImageEnhanceModel): Boolean {
        val file = modelFile(model)
        if (!file.exists()) return false
        return when (model) {
            ImageEnhanceModel.FAST_V3 -> file.length() >= 3_500_000L
            ImageEnhanceModel.ULTRA_PLKSR -> file.length() >= 20_000_000L
            ImageEnhanceModel.ANIME_ART_6B -> file.length() >= 12_000_000L
        }
    }

    fun deleteModel(model: ImageEnhanceModel) {
        runCatching { modelFile(model).delete() }
    }

    private fun origStemFile(clipId: String, model: ImageEnhanceModel, scaleFactor: ImageScaleFactor): File =
        File(DesktopPaths.imageCacheDir, "${clipId}_${model.name}_${scaleFactor.name}_orig.png")

    private fun aiStemFile(clipId: String, model: ImageEnhanceModel, scaleFactor: ImageScaleFactor): File =
        File(DesktopPaths.imageCacheDir, "${clipId}_${model.name}_${scaleFactor.name}_ai.png")

    fun enhancedPngFile(clipId: String, nonce: Long): File =
        File(DesktopPaths.imageCacheDir, "${clipId}_enhanced_${nonce}.png")

    fun hasCachedStems(clipId: String, model: ImageEnhanceModel, scaleFactor: ImageScaleFactor): Boolean {
        val orig = origStemFile(clipId, model, scaleFactor)
        val ai = aiStemFile(clipId, model, scaleFactor)
        return orig.exists() && ai.exists() && orig.length() > 128L && ai.length() > 128L
    }

    fun maxOutputEdgeForHardware(profile: HardwareProfile?): Int = when (profile?.tier) {
        HardwareTier.FLAGSHIP -> 4096
        HardwareTier.MID_RANGE -> 3072
        HardwareTier.ENTRY -> 2160
        null -> 3840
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
        model: ImageEnhanceModel,
        onProgress: (Float, String) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val dest = modelFile(model)
        if (isModelDownloaded(model)) {
            onProgress(1f, "Modelo pronto")
            return@withContext dest
        }
        val (url, fallbackBytes) = when (model) {
            ImageEnhanceModel.FAST_V3 -> FAST_V3_URL to 4_866_417L
            ImageEnhanceModel.ULTRA_PLKSR -> ULTRA_PLKSR_URL to 29_711_010L
            ImageEnhanceModel.ANIME_ART_6B -> ANIME_6B_URL to 17_906_556L
        }
        DesktopVoiceAiEngine.downloadFileAtomic(url, dest, fallbackBytes, onProgress)
        onProgress(1f, "Pronto")
        dest
    }

    suspend fun enhanceClipImage(
        clipId: String,
        mediaUri: String,
        model: ImageEnhanceModel,
        preset: ImageEnhancePreset,
        scaleFactor: ImageScaleFactor,
        strength: Float,
        hardwareProfile: HardwareProfile?,
        onUpdate: (DesktopImageAiProgress) -> Unit
    ): DesktopImageEnhanceResult = withContext(Dispatchers.Default) {
        if (!isModelDownloaded(model)) {
            onUpdate(DesktopImageAiProgress(DesktopImageAiStage.DOWNLOADING_MODEL, 0f, "Conectando...", model, clipId))
            downloadModel(model) { frac, detail ->
                onUpdate(DesktopImageAiProgress(DesktopImageAiStage.DOWNLOADING_MODEL, frac, detail, model, clipId))
            }
        }

        currentCoroutineContext().ensureActive()
        onUpdate(DesktopImageAiProgress(DesktopImageAiStage.PREPARING_IMAGE, 0.25f, "Analisando resolução e nitidez...", model, clipId))

        val file = DesktopMediaProbe.resolveLocalFile(mediaUri)
        val rawImg = withContext(Dispatchers.IO) { ImageIO.read(file) }
            ?: throw IllegalStateException("Não foi possível abrir esta imagem")
        val srcW = rawImg.width.coerceAtLeast(2)
        val srcH = rawImg.height.coerceAtLeast(2)
        val srcPixelsFull = IntArray(srcW * srcH)
        rawImg.getRGB(0, 0, srcW, srcH, srcPixelsFull, 0, srcW)

        val (targetW, targetH) = computeTargetDimensions(srcW, srcH, scaleFactor, hardwareProfile)
        val use2xDownsample = scaleFactor == ImageScaleFactor.X2
        val accumScale = if (use2xDownsample) 2 else MODEL_NATIVE_SCALE

        val maxWorkW = (targetW / accumScale).coerceAtLeast(16)
        val maxWorkH = (targetH / accumScale).coerceAtLeast(16)
        val workW: Int
        val workH: Int
        val workPixels: IntArray
        if (srcW > maxWorkW || srcH > maxWorkH) {
            val scale = min(maxWorkW.toFloat() / srcW.toFloat(), maxWorkH.toFloat() / srcH.toFloat())
            workW = (srcW * scale).roundToInt().coerceAtLeast(16)
            workH = (srcH * scale).roundToInt().coerceAtLeast(16)
            workPixels = CalyNativeEngine.resizeArgbLanczos3(srcPixelsFull, srcW, srcH, workW, workH)
        } else {
            workW = srcW
            workH = srcH
            workPixels = srcPixelsFull
        }

        currentCoroutineContext().ensureActive()
        onUpdate(DesktopImageAiProgress(DesktopImageAiStage.ENHANCING_AI, 0.02f, "Iniciando ${model.label}...", model, clipId))

        val modelPath = modelFile(model).absolutePath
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
                    DesktopImageAiProgress(
                        stage = DesktopImageAiStage.ENHANCING_AI,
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
        onUpdate(DesktopImageAiProgress(DesktopImageAiStage.FINISHING, 0.35f, "Preservando nitidez e transparência...", model, clipId))

        val aiScaledArgb = if (aiAccumW == targetW && aiAccumH == targetH) {
            aiAccumArgb
        } else {
            CalyNativeEngine.resizeArgbLanczos3(aiAccumArgb, aiAccumW, aiAccumH, targetW, targetH)
        }
        val origScaledArgb = CalyNativeEngine.resizeArgbLanczos3(srcPixelsFull, srcW, srcH, targetW, targetH)

        onUpdate(DesktopImageAiProgress(DesktopImageAiStage.FINISHING, 0.72f, "Aplicando acabamento ${preset.label}...", model, clipId))

        withContext(Dispatchers.IO) {
            saveArgbPng(origStemFile(clipId, model, scaleFactor), origScaledArgb, targetW, targetH)
            saveArgbPng(aiStemFile(clipId, model, scaleFactor), aiScaledArgb, targetW, targetH)
        }

        val finishedArgb = CalyNativeEngine.finishEnhancedImage(
            origScaledArgb = origScaledArgb,
            aiScaledArgb = aiScaledArgb,
            width = targetW,
            height = targetH,
            presetOrdinal = preset.ordinal,
            strength = strength
        )

        cleanupOldEnhancedForClip(clipId)
        val outFile = enhancedPngFile(clipId, System.currentTimeMillis())
        withContext(Dispatchers.IO) {
            saveArgbPng(outFile, finishedArgb, targetW, targetH)
        }

        onUpdate(
            DesktopImageAiProgress(
                stage = DesktopImageAiStage.COMPLETED,
                progress = 1f,
                detail = "${srcW}x${srcH} -> ${targetW}x${targetH}",
                model = model,
                clipId = clipId
            )
        )

        DesktopImageEnhanceResult(
            outputPath = outFile.absolutePath,
            sourceWidth = srcW,
            sourceHeight = srcH,
            outputWidth = targetW,
            outputHeight = targetH
        )
    }

    suspend fun remasterFromCache(
        clipId: String,
        model: ImageEnhanceModel,
        scaleFactor: ImageScaleFactor,
        preset: ImageEnhancePreset,
        strength: Float
    ): String? = withContext(Dispatchers.Default) {
        if (!hasCachedStems(clipId, model, scaleFactor)) return@withContext null
        val origImg = withContext(Dispatchers.IO) { ImageIO.read(origStemFile(clipId, model, scaleFactor)) }
            ?: return@withContext null
        val aiImg = withContext(Dispatchers.IO) { ImageIO.read(aiStemFile(clipId, model, scaleFactor)) }
            ?: return@withContext null
        val w = min(origImg.width, aiImg.width)
        val h = min(origImg.height, aiImg.height)
        if (w <= 0 || h <= 0) return@withContext null
        val origPx = IntArray(w * h)
        val aiPx = IntArray(w * h)
        origImg.getRGB(0, 0, w, h, origPx, 0, w)
        aiImg.getRGB(0, 0, w, h, aiPx, 0, w)
        val finished = CalyNativeEngine.finishEnhancedImage(
            origScaledArgb = origPx,
            aiScaledArgb = aiPx,
            width = w,
            height = h,
            presetOrdinal = preset.ordinal,
            strength = strength
        )
        cleanupOldEnhancedForClip(clipId)
        val outFile = enhancedPngFile(clipId, System.currentTimeMillis())
        withContext(Dispatchers.IO) {
            saveArgbPng(outFile, finished, w, h)
        }
        outFile.absolutePath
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
            setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 8))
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
                HardwareTier.MID_RANGE -> 224
                HardwareTier.ENTRY -> 160
                null -> 256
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
                val rowPixels = CalyNativeEngine.finalizeAccumRgbToArgb(stripRgb, stripWeight, outW, safeFlush)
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
                if (dstRowY > stripTopY) flushStripRows(dstRowY - stripTopY)

                for ((colIdx, tx) in xs.withIndex()) {
                    currentCoroutineContext().ensureActive()
                    CalyNativeEngine.extractRgbTileNchw(workPixels, workW, workH, tx, ty, tileW, tileH, tileInputNchw)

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
                        if (tileOutputNchw.size < needed) tileOutputNchw = FloatArray(needed)
                        val fb = outTensor.floatBuffer
                        fb.get(tileOutputNchw, 0, min(needed, fb.remaining()))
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

            if (stripTopY < outH) flushStripRows(outH - stripTopY)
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
        if (positions.isEmpty() || positions.last() != last) positions += last
        return positions
    }

    private fun align16(v: Int): Int = ((v + 15) / 16) * 16

    private fun saveArgbPng(file: File, pixels: IntArray, width: Int, height: Int) {
        val img = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        img.setRGB(0, 0, width, height, pixels, 0, width)
        ImageIO.write(img, "png", file)
    }

    private fun cleanupOldEnhancedForClip(clipId: String) {
        DesktopPaths.imageCacheDir.listFiles { f ->
            f.name.startsWith("${clipId}_enhanced_") && f.name.endsWith(".png")
        }?.forEach { runCatching { it.delete() } }
    }
}
