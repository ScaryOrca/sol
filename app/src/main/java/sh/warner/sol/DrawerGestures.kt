package sh.warner.sol

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlin.math.abs

/**
 * Root gesture for the unified workspace/drawer sheet:
 * - When the sheet is not fully open, vertical drags drive the sheet directly:
 *   swipe up to open it, swipe down to close it / backtrack.
 * - When the sheet is closed, a downward swipe on the home screen opens the notification shade.
 * - When the sheet is already fully open, this gesture does nothing and lets the grid scroll,
 *   while the grid's nested-scroll connection handles pull-to-dismiss.
 */
@Composable
fun Modifier.rootDrawerGesture(
    drawerProgress: () -> Float,
    sheetTopPx: () -> Float,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: (velocityY: Float, startedOpen: Boolean) -> Unit,
    onSwipeDown: () -> Unit,
): Modifier {
    val currentDrawerProgress = rememberUpdatedState(drawerProgress)
    val currentSheetTopPx = rememberUpdatedState(sheetTopPx)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnSwipeDown by rememberUpdatedState(onSwipeDown)

    return this.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial,
            )
            val startedOpen = currentDrawerProgress.value() >= 0.999f
            // When the sheet is fully open, drags starting on the sheet belong to the grid
            // (scroll / pull-to-dismiss). Drags starting on the exposed home/scrim area still
            // control the sheet with the same direct-manipulation gesture.
            if (startedOpen && down.position.y >= currentSheetTopPx.value()) {
                return@awaitEachGesture
            }

            val velocityTracker = VelocityTracker()
            velocityTracker.addPosition(down.uptimeMillis, down.position)
            var total = Offset.Zero
            var mode = 0 // 0 = undecided, 1 = dragging sheet, 2 = swipe-down handled
            val touchSlop = viewConfiguration.touchSlop

            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                velocityTracker.addPosition(change.uptimeMillis, change.position)
                if (!change.pressed) break

                val delta = change.positionChange()
                total += delta
                when (mode) {
                    2 -> change.consume()
                    1 -> {
                        change.consume()
                        currentOnDrag(delta.y)
                    }
                    else -> {
                        if (abs(total.y) > touchSlop && abs(total.y) > abs(total.x)) {
                            if (total.y < 0f) {
                                mode = 1
                                change.consume()
                                currentOnDragStart()
                                currentOnDrag(total.y + touchSlop)
                            } else if (currentDrawerProgress.value() > 0.001f) {
                                mode = 1
                                change.consume()
                                currentOnDragStart()
                                currentOnDrag(total.y - touchSlop)
                            } else {
                                mode = 2
                                change.consume()
                                currentOnSwipeDown()
                            }
                        } else if (abs(total.x) > touchSlop) {
                            break
                        }
                    }
                }
            }

            if (mode == 1) {
                val velocity = velocityTracker.calculateVelocity()
                currentOnDragEnd(velocity.y, startedOpen)
            }
        }
    }
}

/**
 * Long-press horizontal drag gesture for top-row items. Long-press without movement reports a
 * long click; dragging reports horizontal deltas while held.
 */
@Composable
fun Modifier.longPressDragGesture(
    onTap: () -> Unit,
    onLongPressStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: (moved: Boolean) -> Unit,
): Modifier {
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPressStart by rememberUpdatedState(onLongPressStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    return this.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            val longPress = awaitLongPressOrCancellation(down.id)
            if (longPress == null) {
                val up = currentEvent.changes.firstOrNull { it.id == down.id }
                if (up != null && up.changedToUpIgnoreConsumed()) {
                    up.consume()
                    currentOnTap()
                }
                return@awaitEachGesture
            }

            currentOnLongPressStart()
            var totalDrag = 0f
            val movedThreshold = viewConfiguration.touchSlop
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == longPress.id } ?: break
                if (!change.pressed) break
                val delta = change.positionChange()
                change.consume()
                totalDrag += abs(delta.x) + abs(delta.y)
                currentOnDrag(delta.x)
            }
            currentOnDragEnd(totalDrag > movedThreshold)
        }
    }
}
