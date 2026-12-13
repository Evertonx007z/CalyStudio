package com.caly.studio.core.timeline

import com.caly.studio.core.model.CalyProject

class TimelineHistory(
    initial: CalyProject,
    private val maxDepth: Int = 80
) {
    private val undoStack = ArrayDeque<CalyProject>()
    private val redoStack = ArrayDeque<CalyProject>()

    var current: CalyProject = initial
        private set

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun commit(next: CalyProject): CalyProject {
        if (next == current) return current
        undoStack.addLast(current)
        if (undoStack.size > maxDepth) {
            undoStack.removeFirst()
        }
        redoStack.clear()
        current = next
        return current
    }

    fun replaceCurrent(next: CalyProject): CalyProject {
        current = next
        return current
    }

    fun undo(): CalyProject {
        if (undoStack.isEmpty()) return current
        redoStack.addLast(current)
        current = undoStack.removeLast()
        return current
    }

    fun redo(): CalyProject {
        if (redoStack.isEmpty()) return current
        undoStack.addLast(current)
        current = redoStack.removeLast()
        return current
    }
}
