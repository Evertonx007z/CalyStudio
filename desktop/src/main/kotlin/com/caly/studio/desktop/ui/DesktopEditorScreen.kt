package com.caly.studio.desktop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.caly.studio.core.timeline.TimelineEngine
import com.caly.studio.desktop.state.DesktopStudioController
import com.caly.studio.desktop.state.DesktopStudioState
import com.caly.studio.desktop.theme.DesktopMotion
import com.caly.studio.desktop.theme.LocalDesktopPreferences
import java.awt.Cursor

@Composable
fun DesktopEditorScreen(
    state: DesktopStudioState,
    controller: DesktopStudioController
) {
    val project = state.activeProject ?: return
    val density = LocalDensity.current
    var leftWidthDp by remember { mutableFloatStateOf(328f) }
    var rightWidthDp by remember { mutableFloatStateOf(352f) }
    var timelineHeightDp by remember { mutableFloatStateOf(296f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                DesktopMediaBrowser(
                    state = state,
                    controller = controller,
                    modifier = Modifier.width(leftWidthDp.dp).fillMaxHeight()
                )

                VerticalStudioSplitter(
                    onDragPx = { dx ->
                        val deltaDp = with(density) { dx.toDp().value }
                        leftWidthDp = (leftWidthDp + deltaDp).coerceIn(250f, 480f)
                    }
                )

                DesktopPreviewMonitor(
                    state = state,
                    controller = controller,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )

                VerticalStudioSplitter(
                    onDragPx = { dx ->
                        val deltaDp = with(density) { dx.toDp().value }
                        rightWidthDp = (rightWidthDp - deltaDp).coerceIn(290f, 500f)
                    }
                )

                DesktopInspectorPanel(
                    state = state,
                    controller = controller,
                    modifier = Modifier.width(rightWidthDp.dp).fillMaxHeight()
                )
            }

            HorizontalStudioSplitter(
                onDragPx = { dy ->
                    val deltaDp = with(density) { dy.toDp().value }
                    timelineHeightDp = (timelineHeightDp - deltaDp).coerceIn(204f, 480f)
                }
            )

            DesktopTimelinePanel(
                state = state,
                controller = controller,
                modifier = Modifier.fillMaxWidth().height(timelineHeightDp.dp)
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

@Composable
private fun VerticalStudioSplitter(onDragPx: (Float) -> Unit) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pillColor by animateColorAsState(
        targetValue = if (hovered) MaterialTheme.colorScheme.primary.copy(alpha = 0.72f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    Box(
        modifier = Modifier
            .width(10.dp)
            .fillMaxHeight()
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR)))
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    onDragPx(dragAmount)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(if (hovered) 3.dp else 2.dp)
                .height(if (hovered) 56.dp else 32.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(pillColor)
        )
    }
}

@Composable
private fun HorizontalStudioSplitter(onDragPx: (Float) -> Unit) {
    val prefs = LocalDesktopPreferences.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pillColor by animateColorAsState(
        targetValue = if (hovered) MaterialTheme.colorScheme.primary.copy(alpha = 0.72f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        animationSpec = DesktopMotion.effectsSpring(prefs.motionPreference)
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR)))
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, dragAmount ->
                    change.consume()
                    onDragPx(dragAmount)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(if (hovered) 72.dp else 44.dp)
                .height(if (hovered) 3.dp else 2.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(pillColor)
        )
    }
}
