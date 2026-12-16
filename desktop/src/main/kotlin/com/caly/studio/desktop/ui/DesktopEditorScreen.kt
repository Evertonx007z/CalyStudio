package com.caly.studio.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DesktopMediaBrowser(
                    state = state,
                    controller = controller,
                    modifier = Modifier.width(292.dp).fillMaxHeight()
                )

                DesktopPreviewMonitor(
                    state = state,
                    controller = controller,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )

                DesktopInspectorPanel(
                    state = state,
                    controller = controller,
                    modifier = Modifier.width(346.dp).fillMaxHeight()
                )
            }

            DesktopTimelinePanel(
                state = state,
                controller = controller,
                modifier = Modifier.fillMaxWidth().height(292.dp)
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
