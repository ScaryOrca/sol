package sh.warner.sol

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

const val DRAWER_CELL_MIN_SIZE_DP = 78f
const val DRAWER_HORIZONTAL_SPACING_DP = 4f

val LAUNCHER_SURFACE_COLOR = Color(0xF218181B)
val DRAWER_ROW_SPACING: Dp = 24.dp
val DRAWER_DIVIDER_GAP_BEFORE: Dp = 18.dp
val DRAWER_DIVIDER_GAP_AFTER: Dp = 18.dp
val DRAWER_TOP_PADDING: Dp = 12.dp
val DRAWER_BOTTOM_PADDING: Dp = 8.dp
val DRAWER_CLOSED_HEIGHT_TRIM: Dp = 12.dp
val DRAWER_DIVIDER_HEIGHT: Dp = 1.dp
val DRAWER_LABELED_CELL_HEIGHT: Dp = 104.dp
val DRAWER_UNLABELED_CELL_HEIGHT: Dp = 72.dp

fun drawerColumnsForWidth(widthDp: Float): Int {
    val available = (widthDp - 24f).coerceAtLeast(1f)
    return max(1, ((available + DRAWER_HORIZONTAL_SPACING_DP) /
        (DRAWER_CELL_MIN_SIZE_DP + DRAWER_HORIZONTAL_SPACING_DP)).toInt())
}
