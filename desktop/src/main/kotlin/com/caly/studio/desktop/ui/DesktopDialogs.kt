package com.caly.studio.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.caly.studio.core.model.ExportCodec
import com.caly.studio.core.model.ExportResolution
import com.caly.studio.core.model.SurfaceThemeMode
import com.caly.studio.desktop.state.DesktopStudioController
import com.caly.studio.desktop.state.DesktopStudioState
import com.caly.studio.desktop.theme.DesktopColorGenerator
import com.caly.studio.engine.nativecore.CalyNativeEngine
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
    val estMb = settings.estimateSizeMb(project.totalDurationMs.coerceAtLeast(1000L), hasAudio = true, aspectRatio = project.aspectRatio)
    val encoderLabel = when (settings.codec) {
        ExportCodec.H264 -> if (settings.preferHardware) state.hardware.h264EncoderLabel else "CPU x264"
        ExportCodec.HEVC -> if (settings.preferHardware) state.hardware.hevcEncoderLabel else "CPU x265"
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
            Column(modifier = Modifier.width(460.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (prog.isRunning) {
                    Text(prog.stageLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    LinearProgressIndicator(
                        progress = { prog.progress.coerceIn(0.02f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${(prog.progress * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text("Encoder: ${prog.encoderLabel}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    return@Column
                }

                if (prog.outputFile != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                Text("Vídeo exportado com sucesso!", fontWeight = FontWeight.Bold)
                            }
                            Text(prog.outputFile.absolutePath, style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = { DesktopFilePicker.revealInExplorer(prog.outputFile) }) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Abrir na Pasta")
                            }
                        }
                    }
                }

                if (prog.error != null) {
                    Text(prog.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportResolution.entries.forEach { res ->
                            FilterChip(
                                selected = settings.resolution == res,
                                onClick = {
                                    controller.setExportSettings(settings.withAdaptedBitrate(resolution = res, aspectRatio = project.aspectRatio))
                                },
                                label = { Text(res.label) }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Taxa de Quadros", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(24, 30, 60).forEach { fps ->
                            FilterChip(
                                selected = settings.frameRate == fps,
                                onClick = {
                                    controller.setExportSettings(settings.withAdaptedBitrate(frameRate = fps, aspectRatio = project.aspectRatio))
                                },
                                label = { Text("$fps fps") }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Codec de Vídeo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportCodec.entries.forEach { codec ->
                            FilterChip(
                                selected = settings.codec == codec,
                                onClick = {
                                    controller.setExportSettings(settings.withAdaptedBitrate(codec = codec, aspectRatio = project.aspectRatio))
                                },
                                label = { Text(codec.label) }
                            )
                        }
                    }
                }

                val range = settings.sliderRange(project.aspectRatio)
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Taxa de Bits (Bitrate)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text("${settings.bitrateMbps} Mbps", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = settings.bitrateMbps.toFloat().coerceIn(range.start, range.endInclusive),
                        onValueChange = { controller.setExportSettings(settings.copy(bitrateMbps = it.roundToInt())) },
                        valueRange = range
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
            Column(modifier = Modifier.width(460.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Superfície e Tema", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val modeLabels = listOf(
                            SurfaceThemeMode.AMOLED_BLACK to "AMOLED",
                            SurfaceThemeMode.DARK to "Escuro",
                            SurfaceThemeMode.LIGHT to "Claro",
                            SurfaceThemeMode.SYSTEM to "Sistema"
                        )
                        modeLabels.forEach { (mode, label) ->
                            FilterChip(
                                selected = prefs.surfaceMode == mode,
                                onClick = { controller.updatePreferences { it.copy(surfaceMode = mode) } },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Cor de Destaque", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DesktopColorGenerator.presets.forEach { preset ->
                            val swatch = Color(preset.argb)
                            val selected = prefs.seedColorArgb == preset.argb
                            Surface(
                                shape = CircleShape,
                                color = swatch,
                                border = if (selected) BorderStroke(2.5.dp, Color.White) else null,
                                modifier = Modifier.size(30.dp).clip(CircleShape).clickable {
                                    controller.updatePreferences { it.copy(seedColorArgb = preset.argb, useDynamicColor = false) }
                                }
                            ) {}
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val currentHue = DesktopColorGenerator.extractHue(Color(prefs.seedColorArgb))
                    Text("Matiz Personalizado", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = currentHue,
                        onValueChange = { hue ->
                            controller.updatePreferences {
                                it.copy(seedColorArgb = DesktopColorGenerator.colorFromHue(hue), useDynamicColor = false)
                            }
                        },
                        valueRange = 0f..360f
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
