package com.caly.studio.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.caly.studio.core.timeline.TimelineEngine
import com.caly.studio.desktop.state.DesktopStudioController
import com.caly.studio.desktop.state.DesktopStudioState

@Composable
fun DesktopEditorScreen(
    state: DesktopStudioState,
    controller: DesktopStudioController
) {
    val project = state.activeProject ?: return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconButton(onClick = { controller.closeProjectToHome() }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Projetos", modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${project.aspectRatio.label} - ${project.frameRate} fps - Atalhos: Espaço, Ctrl+B, Ctrl+Z, Del",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = {
                                DesktopFilePicker.pickCalyProjectToSave(project.name)?.let {
                                    controller.exportCalyFile(project, it)
                                }
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Rounded.SaveAlt, contentDescription = "Salvar .caly", modifier = Modifier.size(20.dp))
                        }

                        IconButton(
                            onClick = { controller.setShowSettingsDialog(true) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Configurações", modifier = Modifier.size(20.dp))
                        }

                        Button(
                            onClick = { controller.setShowExportDialog(true) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Exportar", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DesktopMediaBrowser(
                    state = state,
                    controller = controller,
                    modifier = Modifier.width(285.dp).fillMaxHeight()
                )

                DesktopPreviewMonitor(
                    state = state,
                    controller = controller,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )

                DesktopInspectorPanel(
                    state = state,
                    controller = controller,
                    modifier = Modifier.width(340.dp).fillMaxHeight()
                )
            }

            DesktopTimelinePanel(
                state = state,
                controller = controller,
                modifier = Modifier.fillMaxWidth().height(290.dp)
            )
        }

        val compareClip = state.imageCompareClipId?.let { TimelineEngine.findClip(project, it) }
        if (compareClip != null) {
            DesktopImageCompareDialog(
                clip = compareClip,
                controller = controller,
                onDismiss = { controller.openImageCompareDialog(null) }
            )
        }

        if (state.showExportDialog) {
            DesktopExportDialog(
                state = state,
                controller = controller,
                onDismiss = { controller.setShowExportDialog(false) }
            )
        }
    }
}
