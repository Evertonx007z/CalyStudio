package com.caly.studio.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.caly.studio.core.model.ExportCodec
import com.caly.studio.core.model.ExportResolution
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.MotionPreference
import com.caly.studio.core.model.SurfaceThemeMode
import com.caly.studio.core.model.TrackType
import com.caly.studio.desktop.state.DesktopStudioController
import com.caly.studio.desktop.state.DesktopStudioState
import com.caly.studio.desktop.theme.DesktopColorGenerator
import com.caly.studio.engine.nativecore.CalyNativeEngine
import java.awt.Desktop
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DesktopExportDialog(
    state: DesktopStudioState,
    controller: DesktopStudioController,
    onDismiss: () -> Unit
) {
    val project = state.activeProject ?: return
    val settings = project.exportSettings
    val prog = state.exportProgress
    val (outW, outH) = project.aspectRatio.resolveDimensions(settings.resolution.shortEdgePx)
    val hasActiveAudio = project.tracks.any { track ->
        !track.isMuted &&
            track.type != TrackType.TEXT &&
            track.type != TrackType.ADJUSTMENT &&
            track.clips.any { !it.isMuted && (it.kind == MediaKind.VIDEO || it.kind == MediaKind.AUDIO) }
    }
    val estMb = settings.estimateSizeMb(project.totalDurationMs.coerceAtLeast(1000L), hasAudio = hasActiveAudio, aspectRatio = project.aspectRatio)
    val encoderLabel = when (settings.codec) {
        ExportCodec.H264 -> if (settings.preferHardware) state.hardware.h264EncoderLabel else "CPU x264"
        ExportCodec.HEVC -> if (settings.preferHardware) state.hardware.hevcEncoderLabel else "CPU x265"
    }
    var exportStartEpochMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(prog.isRunning) {
        if (prog.isRunning && exportStartEpochMs == 0L) {
            exportStartEpochMs = System.currentTimeMillis()
        } else if (!prog.isRunning) {
            exportStartEpochMs = 0L
        }
    }

    AlertDialog(
        onDismissRequest = { if (!prog.isRunning) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.MovieCreation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Exportar Vídeo", fontWeight = FontWeight.ExtraBold)
            }
        },
        text = {
            Column(
                modifier = Modifier.width(480.dp).heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (prog.isRunning) {
                    val elapsedSec = ((System.currentTimeMillis() - exportStartEpochMs).coerceAtLeast(0L) / 1000L).toInt()
                    val etaSec = if (prog.progress > 0.06f) ((elapsedSec / prog.progress) * (1f - prog.progress)).roundToInt().coerceAtLeast(0) else -1
                    Text(prog.stageLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    LinearProgressIndicator(
                        progress = { prog.progress.coerceIn(0.02f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(999.dp))
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${(prog.progress * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = if (etaSec >= 0) "Decorrido: ${elapsedSec}s - Restante: ~${etaSec}s" else "Decorrido: ${elapsedSec}s",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("Encoder: ${prog.encoderLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    return@Column
                }

                if (prog.outputFile != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                Text("Vídeo exportado com sucesso!", fontWeight = FontWeight.Bold)
                            }
                            Text(prog.outputFile.absolutePath, style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { runCatching { Desktop.getDesktop().open(prog.outputFile) } },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Assistir Vídeo")
                                }
                                OutlinedButton(
                                    onClick = { DesktopFilePicker.revealInExplorer(prog.outputFile) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Abrir na Pasta")
                                }
                            }
                        }
                    }
                }

                if (prog.error != null) {
                    Text(prog.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    val quickPresets = listOf(
                        Triple("Social", ExportResolution.FHD_1080P, 30),
                        Triple("Fluido", ExportResolution.FHD_1080P, 60),
                        Triple("Cinema 4K", ExportResolution.UHD_4K, 24)
                    )
                    quickPresets.forEach { (lbl, res, fps) ->
                        DesktopStudioChoiceChip(
                            label = lbl,
                            selected = settings.resolution == res && settings.frameRate == fps,
                            onClick = {
                                controller.setExportSettings(
                                    settings.withAdaptedBitrate(resolution = res, frameRate = fps, aspectRatio = project.aspectRatio)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${outW}x${outH} - ${settings.frameRate} fps", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Encoder ativo: $encoderLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            text = String.format(Locale.US, "~%.1f MB", estMb),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Resolução", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    DesktopSegmentedSelector(
                        options = ExportResolution.entries,
                        selected = settings.resolution,
                        labelOf = { it.label },
                        onSelect = { res ->
                            controller.setExportSettings(settings.withAdaptedBitrate(resolution = res, aspectRatio = project.aspectRatio))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Taxa de Quadros", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    DesktopSegmentedSelector(
                        options = listOf(24, 30, 60),
                        selected = settings.frameRate,
                        labelOf = { "$it fps" },
                        onSelect = { fps ->
                            controller.setExportSettings(settings.withAdaptedBitrate(frameRate = fps, aspectRatio = project.aspectRatio))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Codec de Vídeo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    DesktopSegmentedSelector(
                        options = ExportCodec.entries,
                        selected = settings.codec,
                        labelOf = { it.label },
                        onSelect = { codec ->
                            controller.setExportSettings(settings.withAdaptedBitrate(codec = codec, aspectRatio = project.aspectRatio))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                val range = settings.sliderRange(project.aspectRatio)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Taxa de Bits (Bitrate)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text("${settings.bitrateMbps} Mbps", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    DesktopStudioSlider(
                        value = settings.bitrateMbps.toFloat().coerceIn(range.start, range.endInclusive),
                        onValueChange = { controller.setExportSettings(settings.copy(bitrateMbps = it.roundToInt())) },
                        valueRange = range,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Aceleração por GPU (Hardware)", style = MaterialTheme.typography.labelLarge)
                    Switch(
                        checked = settings.preferHardware,
                        onCheckedChange = { controller.setExportSettings(settings.copy(preferHardware = it)) }
                    )
                }
            }
        },
        confirmButton = {
            if (prog.isRunning) {
                TextButton(onClick = { controller.cancelExport() }) {
                    Text("Cancelar Exportação", color = MaterialTheme.colorScheme.error)
                }
            } else {
                Button(
                    onClick = {
                        val dest = DesktopFilePicker.pickExportMp4Destination(project.name)
                        if (dest != null) {
                            controller.clearExportResult()
                            controller.startExport(dest)
                        }
                    },
                    enabled = project.clipCount > 0 && state.hardware.hasFfmpeg
                ) {
                    Text("Escolher Pasta e Exportar", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (!prog.isRunning) {
                TextButton(onClick = { controller.clearExportResult(); onDismiss() }) {
                    Text("Fechar")
                }
            }
        }
    )
}

@Composable
fun DesktopSettingsDialog(
    state: DesktopStudioState,
    controller: DesktopStudioController,
    onDismiss: () -> Unit
) {
    val prefs = state.preferences
    val hw = state.hardware

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configurações do Estúdio", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.width(480.dp).heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Superfície e Tema", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    DesktopSegmentedSelector(
                        options = SurfaceThemeMode.entries,
                        selected = prefs.surfaceMode,
                        labelOf = {
                            when (it) {
                                SurfaceThemeMode.AMOLED_BLACK -> "AMOLED"
                                SurfaceThemeMode.DARK -> "Escuro"
                                SurfaceThemeMode.LIGHT -> "Claro"
                                SurfaceThemeMode.SYSTEM -> "Sistema"
                            }
                        },
                        onSelect = { mode -> controller.updatePreferences { it.copy(surfaceMode = mode) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cor de Destaque", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DesktopColorGenerator.presets.forEach { preset ->
                            val isObsidian = preset.argb == DesktopColorGenerator.OBSIDIAN_MONOCHROME_ARGB
                            val isSelected = if (isObsidian) {
                                DesktopColorGenerator.isMonochromeSeed(prefs.seedColorArgb, prefs.useDynamicColor)
                            } else {
                                !prefs.useDynamicColor && prefs.seedColorArgb == preset.argb
                            }
                            DesktopColorSwatch(
                                color = Color(preset.argb),
                                selected = isSelected,
                                onClick = {
                                    controller.updatePreferences {
                                        it.copy(
                                            seedColorArgb = preset.argb,
                                            useDynamicColor = isObsidian
                                        )
                                    }
                                }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val currentHue = DesktopColorGenerator.extractHue(Color(prefs.seedColorArgb)).coerceIn(0f, 359f)
                    Text("Matiz Personalizado (${currentHue.roundToInt()}°)", style = MaterialTheme.typography.labelMedium)
                    DesktopStudioSlider(
                        value = currentHue,
                        onValueChange = { hue ->
                            controller.updatePreferences {
                                it.copy(seedColorArgb = DesktopColorGenerator.colorFromHue(hue.coerceIn(0f, 359f)), useDynamicColor = false)
                            }
                        },
                        valueRange = 0f..359f,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Animações e Física (Motion)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    DesktopSegmentedSelector(
                        options = MotionPreference.entries,
                        selected = prefs.motionPreference,
                        labelOf = {
                            when (it) {
                                MotionPreference.EXPRESSIVE -> "Expressivo"
                                MotionPreference.STANDARD -> "Padrão"
                                MotionPreference.REDUCED -> "Reduzido"
                            }
                        },
                        onSelect = { motion -> controller.updatePreferences { it.copy(motionPreference = motion) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Altura das Faixas na Timeline", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text("${prefs.timelineTrackHeightDp} dp", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    DesktopStudioSlider(
                        value = prefs.timelineTrackHeightDp.toFloat().coerceIn(44f, 84f),
                        onValueChange = { h ->
                            controller.updatePreferences { it.copy(timelineTrackHeightDp = h.roundToInt().coerceIn(44, 84)) }
                        },
                        valueRange = 44f..84f,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Exibir Guias Seguras por padrão", style = MaterialTheme.typography.labelLarge)
                    Switch(
                        checked = prefs.showSafeGuides,
                        onCheckedChange = { show ->
                            if (state.showSafeGuides != show) controller.toggleSafeGuides()
                            else controller.updatePreferences { it.copy(showSafeGuides = show) }
                        }
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text("Diagnóstico de Hardware", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        Text("Sistema: ${hw.profile.deviceModel}", style = MaterialTheme.typography.bodySmall)
                        Text("CPU: ${hw.cpuCores} threads - RAM: ${hw.profile.totalRamMb} MB", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "Motor Nativo C++20: ${if (CalyNativeEngine.isLoaded) "Ativo (caly_native.dll)" else "Fallback JVM"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (CalyNativeEngine.isLoaded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        Text("Encoder H.264: ${hw.h264EncoderLabel} | HEVC: ${hw.hevcEncoderLabel}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "FFmpeg: ${hw.ffmpegPath ?: "Não encontrado no PATH"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Concluir") }
        }
    )
}
