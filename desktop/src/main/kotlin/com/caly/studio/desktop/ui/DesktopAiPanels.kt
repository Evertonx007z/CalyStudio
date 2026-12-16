package com.caly.studio.desktop.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ImageEnhanceModel
import com.caly.studio.core.model.ImageEnhancePreset
import com.caly.studio.core.model.ImageScaleFactor
import com.caly.studio.core.model.VoiceEnhanceModel
import com.caly.studio.core.model.VoiceEnhancePreset
import com.caly.studio.desktop.engine.DesktopImageAiEngine
import com.caly.studio.desktop.engine.DesktopImageAiStage
import com.caly.studio.desktop.engine.DesktopVoiceAiEngine
import com.caly.studio.desktop.engine.DesktopVoiceAiStage
import com.caly.studio.desktop.state.DesktopStudioController
import com.caly.studio.desktop.state.DesktopStudioState
import com.caly.studio.desktop.theme.DesktopCalyIcons
import kotlin.math.roundToInt

@Composable
fun DesktopVoiceAiPanel(
    clip: Clip,
    state: DesktopStudioState,
    controller: DesktopStudioController
) {
    val cfg = clip.audioConfig
    val prog = state.voiceAiProgress
    val isBusy = prog.clipId == clip.id && prog.stage in setOf(
        DesktopVoiceAiStage.DOWNLOADING_MODEL,
        DesktopVoiceAiStage.DECODING_AUDIO,
        DesktopVoiceAiStage.ENHANCING_AI,
        DesktopVoiceAiStage.MASTERING
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AiHeaderCard(
            icon = DesktopCalyIcons.VoiceAi,
            title = "Voz IA",
            subtitle = "Limpa ruídos e deixa sua fala com som de microfone profissional.",
            activeBadge = if (cfg.voiceEnhanceEnabled) {
                if (cfg.voiceEnhanceBypassCompare) "Ouvindo Original" else "Voz IA Ativa"
            } else null
        )

        if (isBusy) {
            ExpressiveLoadingPortal(
                icon = DesktopCalyIcons.VoiceAi,
                title = when (prog.stage) {
                    DesktopVoiceAiStage.DOWNLOADING_MODEL -> "Baixando ${prog.model.label}..."
                    DesktopVoiceAiStage.DECODING_AUDIO -> "Lendo faixa de áudio..."
                    DesktopVoiceAiStage.ENHANCING_AI -> "Limpando sua voz com IA..."
                    else -> "Finalizando acabamento..."
                },
                detail = prog.detail,
                progress = prog.progress,
                isImageMode = false,
                onCancel = { controller.cancelVoiceAi() }
            )
            return
        }

        if (state.voiceAiCelebrationClipId == clip.id && cfg.voiceEnhanceEnabled) {
            AiSuccessBanner("Voz tratada pronta! Use o botão Original vs IA para comparar.")
        }

        if (prog.clipId == clip.id && prog.stage == DesktopVoiceAiStage.FAILED) {
            Text(prog.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        Text("Escolha o modo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        VoiceEnhanceModel.entries.forEach { model ->
            val downloaded = remember(state.modelCacheVersion, model) { DesktopVoiceAiEngine.isModelDownloaded(model) }
            val desc = when (model) {
                VoiceEnhanceModel.STUDIO_FAST -> "Limpa barulhos do dia a dia bem rápido. Ideal para vlogs, vídeos curtos e gravações simples."
                VoiceEnhanceModel.ULTRA_48K -> "Qualidade máxima de microfone profissional. Isola sua voz até em lugares bem barulhentos."
            }
            AiModeOptionCard(
                title = model.label,
                description = desc,
                badge = if (downloaded) "Pronto" else "${model.sizeMb} MB",
                selected = cfg.voiceEnhanceModel == model,
                showDelete = downloaded,
                onDelete = { controller.deleteVoiceAiModel(model) },
                onClick = { controller.selectVoiceAiModel(model) }
            )
        }

        Text("Estilo da voz", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VoiceEnhancePreset.entries.take(2).forEach { preset ->
                FilterChip(
                    selected = cfg.voiceEnhancePreset == preset,
                    onClick = { controller.selectVoiceAiPreset(preset) },
                    label = { Text(preset.label) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VoiceEnhancePreset.entries.drop(2).forEach { preset ->
                FilterChip(
                    selected = cfg.voiceEnhancePreset == preset,
                    onClick = { controller.selectVoiceAiPreset(preset) },
                    label = { Text(preset.label) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Intensidade", style = MaterialTheme.typography.labelLarge)
                Text("${(cfg.voiceEnhanceStrength * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            DesktopStudioSlider(
                value = cfg.voiceEnhanceStrength,
                onValueChange = { controller.updateVoiceAiStrength(it) },
                valueRange = 0f..1f,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Button(
            onClick = { controller.runVoiceAiEnhancement() },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            Icon(DesktopCalyIcons.VoiceAi, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (cfg.voiceEnhanceEnabled) "Reprocessar Voz IA" else "Melhorar Voz Agora",
                fontWeight = FontWeight.Bold
            )
        }

        if (cfg.voiceEnhanceEnabled) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { controller.toggleVoiceAiBypass() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (cfg.voiceEnhanceBypassCompare) "Usar Voz IA" else "Ouvir Original")
                }
                TextButton(
                    onClick = { controller.disableVoiceAi() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Desativar")
                }
            }
        }
    }
}

@Composable
fun DesktopImageAiPanel(
    clip: Clip,
    state: DesktopStudioState,
    controller: DesktopStudioController
) {
    val cfg = clip.imageConfig
    val prog = state.imageAiProgress
    val isBusy = prog.clipId == clip.id && prog.stage in setOf(
        DesktopImageAiStage.DOWNLOADING_MODEL,
        DesktopImageAiStage.PREPARING_IMAGE,
        DesktopImageAiStage.ENHANCING_AI,
        DesktopImageAiStage.FINISHING
    )
    val (previewOutW, previewOutH) = DesktopImageAiEngine.computeTargetDimensions(
        srcW = clip.width.coerceAtLeast(2),
        srcH = clip.height.coerceAtLeast(2),
        scaleFactor = cfg.scaleFactor,
        profile = state.hardware.profile
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AiHeaderCard(
            icon = DesktopCalyIcons.ImageUpscaleAi,
            title = "Melhorar Foto IA",
            subtitle = "Aumenta nitidez e resolução sem borrar, mantendo transparência PNG.",
            activeBadge = if (cfg.enhanceEnabled && cfg.outputWidth > 0) {
                "${cfg.sourceWidth}x${cfg.sourceHeight} -> ${cfg.outputWidth}x${cfg.outputHeight}"
            } else {
                "Alvo: ${previewOutW}x${previewOutH}"
            }
        )

        if (isBusy) {
            ExpressiveLoadingPortal(
                icon = DesktopCalyIcons.ImageUpscaleAi,
                title = when (prog.stage) {
                    DesktopImageAiStage.DOWNLOADING_MODEL -> "Baixando ${prog.model.label}..."
                    DesktopImageAiStage.PREPARING_IMAGE -> "Preparando imagem..."
                    DesktopImageAiStage.ENHANCING_AI -> "Recriando detalhes com IA..."
                    else -> "Aplicando acabamento..."
                },
                detail = prog.detail,
                progress = prog.progress,
                isImageMode = true,
                onCancel = { controller.cancelImageAi() }
            )
            return
        }

        if (state.imageAiCelebrationClipId == clip.id && cfg.enhanceEnabled) {
            AiSuccessBanner("Foto melhorada pronta! Abra o comparador para ver cada detalhe.")
        }

        if (prog.clipId == clip.id && prog.stage == DesktopImageAiStage.FAILED) {
            Text(prog.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        if (cfg.enhanceEnabled && !cfg.enhancedImagePath.isNullOrBlank()) {
            Button(
                onClick = { controller.openImageCompareDialog(clip.id) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary
                ),
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 11.dp)
            ) {
                Icon(Icons.Rounded.Compare, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Comparar Antes e Depois", fontWeight = FontWeight.Bold)
            }
        }

        Text("Escolha o modo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        ImageEnhanceModel.entries.forEach { model ->
            val downloaded = remember(state.modelCacheVersion, model) { DesktopImageAiEngine.isModelDownloaded(model) }
            val desc = when (model) {
                ImageEnhanceModel.FAST_V3 -> "Melhora fotos e imagens em poucos segundos. Deixa mais nítido e tira serrilhados."
                ImageEnhanceModel.ULTRA_PLKSR -> "Reconstrói texturas, rostos e detalhes finos. Melhor opção para fotos desfocadas."
                ImageEnhanceModel.ANIME_ART_6B -> "Deixa traços, textos e contornos super limpos. Perfeito para logos, figurinhas e desenhos."
            }
            AiModeOptionCard(
                title = model.label,
                description = desc,
                badge = if (downloaded) "Pronto" else "${model.sizeMb} MB",
                selected = cfg.enhanceModel == model,
                showDelete = downloaded,
                onDelete = { controller.deleteImageAiModel(model) },
                onClick = { controller.selectImageAiModel(model) }
            )
        }

        Text("Aumento de resolução", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ImageScaleFactor.entries.forEach { scale ->
                FilterChip(
                    selected = cfg.scaleFactor == scale,
                    onClick = { controller.selectImageAiScale(scale) },
                    label = { Text("${scale.label} (${if (scale == ImageScaleFactor.X2) "Rápido" else "Máximo"})") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Text("Acabamento", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            ImageEnhancePreset.entries.take(2).forEach { preset ->
                FilterChip(
                    selected = cfg.enhancePreset == preset,
                    onClick = { controller.selectImageAiPreset(preset) },
                    label = { Text(preset.label) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            ImageEnhancePreset.entries.drop(2).forEach { preset ->
                FilterChip(
                    selected = cfg.enhancePreset == preset,
                    onClick = { controller.selectImageAiPreset(preset) },
                    label = { Text(preset.label) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Intensidade", style = MaterialTheme.typography.labelLarge)
                Text("${(cfg.enhanceStrength * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            DesktopStudioSlider(
                value = cfg.enhanceStrength,
                onValueChange = { controller.updateImageAiStrength(it) },
                valueRange = 0f..1f,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Button(
            onClick = { controller.runImageAiEnhancement() },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            Icon(DesktopCalyIcons.ImageUpscaleAi, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (cfg.enhanceEnabled) "Reprocessar Foto IA" else "Melhorar Qualidade Agora",
                fontWeight = FontWeight.Bold
            )
        }

        if (cfg.enhanceEnabled) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { controller.toggleImageAiBypass() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (cfg.bypassCompare) "Mostrar Melhorada" else "Ver Original")
                }
                TextButton(
                    onClick = { controller.disableImageAi() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Desativar")
                }
            }
        }
    }
}

@Composable
private fun AiHeaderCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    activeBadge: String?
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    if (activeBadge != null) {
                        Text(activeBadge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AiModeOptionCard(
    title: String,
    description: String,
    badge: String,
    selected: Boolean,
    showDelete: Boolean = false,
    onDelete: () -> Unit = {},
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (showDelete) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Remover modelo baixado",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ExpressiveLoadingPortal(
    icon: ImageVector,
    title: String,
    detail: String,
    progress: Float,
    isImageMode: Boolean = false,
    onCancel: () -> Unit
) {
    val transition = rememberInfiniteTransition()
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing))
    )
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse)
    )
    val scanPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse)
    )
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(104.dp)) {
                    val r = size.minDimension * 0.42f * pulse
                    drawCircle(color = primary.copy(alpha = 0.14f), radius = r)
                    drawArc(
                        brush = Brush.sweepGradient(listOf(primary, tertiary, primary)),
                        startAngle = angle,
                        sweepAngle = 220f,
                        useCenter = false,
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                    if (isImageMode) {
                        val gridStep = size.width / 5f
                        for (i in 1..4) {
                            drawLine(primary.copy(alpha = 0.15f), Offset(gridStep * i, 14f), Offset(gridStep * i, size.height - 14f), 1f)
                            drawLine(primary.copy(alpha = 0.15f), Offset(14f, gridStep * i), Offset(size.width - 14f, gridStep * i), 1f)
                        }
                        val beamY = 14f + (size.height - 28f) * scanPhase
                        drawLine(
                            brush = Brush.horizontalGradient(listOf(Color.Transparent, tertiary, primary, Color.Transparent)),
                            start = Offset(14f, beamY),
                            end = Offset(size.width - 14f, beamY),
                            strokeWidth = 3f,
                            cap = StrokeCap.Round
                        )
                    } else {
                        val barCount = 12
                        val baseR = size.minDimension * 0.34f
                        for (i in 0 until barCount) {
                            val theta = Math.toRadians((i * (360.0 / barCount)) + angle * 0.5)
                            val wave = 0.45f + 0.55f * kotlin.math.abs(kotlin.math.sin(scanPhase * kotlin.math.PI * 2 + i * 0.7)).toFloat()
                            val inner = baseR
                            val outer = baseR + 10f * wave
                            val sx = center.x + (kotlin.math.cos(theta) * inner).toFloat()
                            val sy = center.y + (kotlin.math.sin(theta) * inner).toFloat()
                            val ex = center.x + (kotlin.math.cos(theta) * outer).toFloat()
                            val ey = center.y + (kotlin.math.sin(theta) * outer).toFloat()
                            drawLine(
                                color = if (i % 2 == 0) primary else tertiary,
                                start = Offset(sx, sy),
                                end = Offset(ex, ey),
                                strokeWidth = 3f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(24.dp))
                }
            }

            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            LinearProgressIndicator(
                progress = { progress.coerceIn(0.02f, 1f) },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp))
            )

            TextButton(onClick = onCancel) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Cancelar")
            }
        }
    }
}

@Composable
private fun AiSuccessBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(18.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
    }
}
