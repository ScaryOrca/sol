package sh.warner.sol

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class DrawerRelease(val velocityPxPerSec: Float)

// Approximates the Launcher3 interpolators used for All Apps transitions.
private val OpenEasing: Easing = CubicBezierEasing(0f, 0f, 0.2f, 1f)      // DECELERATE_1_7
private val CloseEasing: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)     // ACCELERATE
private val DragReleaseEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private const val WORKSPACE_CONTENT_SCALE = 0.97f
private const val SCRIM_VISIBLE_THRESHOLD = 0.1f
private const val SCRIM_FULL_THRESHOLD = 0.5f
private const val SCRIM_MAX_ALPHA = 0.55f
private const val OPEN_DURATION_MS = 600
private const val CLOSE_DURATION_MS = 300
private const val FRAME_MS = 16f

private fun calculateSwipeDurationMs(velocityPxPerMs: Float, progressNeeded: Float): Int {
    val velocityDivisor = maxOf(2f, abs(0.5f * velocityPxPerMs))
    val travelDistance = maxOf(0.2f, progressNeeded)
    return maxOf(100, (1200f / velocityDivisor * travelDistance).toInt())
}

@Composable
fun LauncherApp(viewModel: LauncherViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val flingThresholdPxPerSec = remember(density) { with(density) { 250.dp.toPx() } }

    var selectedApp by remember { mutableStateOf<AppEntry?>(null) }
    var renameApp by remember { mutableStateOf<AppEntry?>(null) }
    var iconApp by remember { mutableStateOf<AppEntry?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var drawerProgress by remember { mutableFloatStateOf(0f) }
    var drawerAnimationJob by remember { mutableStateOf<Job?>(null) }
    var pendingDrawerRelease by remember { mutableStateOf<DrawerRelease?>(null) }
    val drawerTravelPxState = remember { mutableFloatStateOf(0f) }
    val sheetTopPxState = remember { mutableFloatStateOf(0f) }
    val scrimInteractionSource = remember { MutableInteractionSource() }

    fun cancelDrawerAnimation() {
        drawerAnimationJob?.cancel()
        drawerAnimationJob = null
    }

    fun animateDrawerTo(target: Float, release: DrawerRelease? = null) {
        cancelDrawerAnimation()
        val start = drawerProgress
        if (abs(target - start) < 0.0005f) {
            drawerProgress = target
            return
        }

        val durationMs: Int
        val easing: Easing
        if (release != null) {
            val velocityPxPerMs = abs(release.velocityPxPerSec) / 1000f
            durationMs = calculateSwipeDurationMs(velocityPxPerMs, abs(target - start))
            easing = DragReleaseEasing
        } else if (target > 0.5f) {
            durationMs = OPEN_DURATION_MS
            easing = OpenEasing
        } else {
            durationMs = CLOSE_DURATION_MS
            easing = CloseEasing
        }

        drawerAnimationJob = scope.launch {
            animate(
                initialValue = start,
                targetValue = target,
                animationSpec = tween(durationMillis = durationMs, easing = easing),
            ) { value, _ ->
                drawerProgress = value
            }
        }
    }

    fun dragDrawer(deltaY: Float) {
        val travel = drawerTravelPxState.floatValue
        if (travel > 0.5f) {
            drawerProgress = (drawerProgress - deltaY / travel).coerceIn(0f, 1f)
        }
    }

    fun settleDrawerFromDrag(velocityY: Float, openThreshold: Float) {
        val travel = drawerTravelPxState.floatValue
        if (travel <= 0.5f) {
            drawerProgress = 0f
            return
        }
        val progressVelocity = -velocityY / travel
        val isFling = abs(velocityY) >= flingThresholdPxPerSec
        val targetOpen = if (isFling) {
            progressVelocity > 0f
        } else {
            drawerProgress > openThreshold
        }
        val projected = (drawerProgress + progressVelocity * FRAME_MS / 1000f)
            .coerceIn(0f, 1f)
        drawerProgress = projected
        val release = DrawerRelease(velocityY)

        if (targetOpen) {
            if (!state.drawerOpen) {
                pendingDrawerRelease = release
                viewModel.openDrawer()
            } else {
                animateDrawerTo(1f, release)
            }
        } else {
            if (state.drawerOpen) {
                pendingDrawerRelease = release
                viewModel.closeDrawer()
            } else {
                animateDrawerTo(0f, release)
            }
        }
    }

    LaunchedEffect(state.drawerOpen) {
        val release = pendingDrawerRelease
        pendingDrawerRelease = null
        animateDrawerTo(if (state.drawerOpen) 1f else 0f, release)
    }

    BackHandler(enabled = state.drawerOpen) {
        viewModel.closeDrawer()
    }

    val displayApps = remember(state.allApps, state.customLabels, state.customIcons) {
        state.allApps
            .map { app ->
                app.copy(
                    label = state.customLabels[app.key] ?: app.defaultLabel,
                    customIconKey = state.customIcons[app.key],
                )
            }
            .sortedWith { a, b -> a.label.compareTo(b.label, ignoreCase = true) }
    }
    val visibleApps = remember(displayApps, state.hiddenApps) {
        displayApps.filter { it.key !in state.hiddenApps }
    }
    val appByKey = remember(visibleApps) { visibleApps.associateBy { it.key } }
    val favoriteApps = remember(state.favorites, appByKey) {
        state.favorites.mapNotNull { appByKey[it] }
    }
    val hiddenAppEntries = remember(displayApps, state.hiddenApps) {
        displayApps.filter { it.key in state.hiddenApps }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .rootDrawerGesture(
                drawerProgress = { drawerProgress },
                sheetTopPx = { sheetTopPxState.floatValue },
                onDragStart = ::cancelDrawerAnimation,
                onDrag = ::dragDrawer,
                onDragEnd = { velocityY, startedOpen ->
                    settleDrawerFromDrag(
                        velocityY,
                        openThreshold = if (startedOpen) 0.75f else 0.5f,
                    )
                },
                onSwipeDown = {
                    if (!expandNotificationPanel(context)) {
                        Toast.makeText(
                            context,
                            "Unable to open notification panel",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            ),
    ) {
        val screenWidthDp = maxWidth
        val screenHeightDp = maxHeight
        val navInsetDp = with(density) {
            WindowInsets.navigationBars.getBottom(density).toDp()
        }
        val statusInsetDp = with(density) {
            WindowInsets.statusBars.getTop(density).toDp()
        }
        val columns = remember(screenWidthDp) {
            drawerColumnsForWidth(screenWidthDp.value)
        }
        val pinnedKeys = remember(state.pinnedTopRow, visibleApps, columns) {
            val valid = state.pinnedTopRow.filter { key ->
                key in appByKey
            }
            if (valid.isNotEmpty()) {
                valid.take(columns)
            } else {
                visibleApps.take(columns).map { it.key }
            }
        }
        val topRowApps = remember(pinnedKeys, appByKey) {
            pinnedKeys.mapNotNull { appByKey[it] }
        }
        val topRowKeys = remember(topRowApps) { topRowApps.mapTo(HashSet()) { it.key } }
        val restApps = remember(visibleApps, topRowKeys) {
            visibleApps.filter { it.key !in topRowKeys }
        }
        val topRowFull = topRowApps.size >= columns
        val cellHeight = if (state.showLabels) {
            DRAWER_LABELED_CELL_HEIGHT
        } else {
            DRAWER_UNLABELED_CELL_HEIGHT
        }
        val restRowCount = if (restApps.isEmpty()) {
            0
        } else {
            (restApps.size + columns - 1) / columns
        }
        val gridBottomPadding = if (restRowCount == 0) DRAWER_BOTTOM_PADDING else 0.dp
        val baseContentHeight = if (restRowCount == 0) {
            DRAWER_TOP_PADDING + cellHeight + DRAWER_BOTTOM_PADDING
        } else {
            DRAWER_TOP_PADDING +
                cellHeight +
                DRAWER_DIVIDER_GAP_BEFORE +
                DRAWER_DIVIDER_HEIGHT +
                DRAWER_DIVIDER_GAP_AFTER +
                (cellHeight + DRAWER_ROW_SPACING) * restRowCount
        }
        val maxSheetHeight = (screenHeightDp - navInsetDp)
            .coerceAtLeast(DRAWER_LABELED_CELL_HEIGHT)
        val fullHeight = baseContentHeight >= maxSheetHeight
        val gridTopPadding = if (fullHeight) {
            maxOf(DRAWER_TOP_PADDING, statusInsetDp)
        } else {
            DRAWER_TOP_PADDING
        }
        val contentHeight = if (restRowCount == 0) {
            gridTopPadding + cellHeight + DRAWER_BOTTOM_PADDING
        } else {
            gridTopPadding +
                cellHeight +
                DRAWER_DIVIDER_GAP_BEFORE +
                DRAWER_DIVIDER_HEIGHT +
                DRAWER_DIVIDER_GAP_AFTER +
                (cellHeight + DRAWER_ROW_SPACING) * restRowCount
        }
        val openSheetHeight = if (fullHeight) maxSheetHeight else contentHeight
        val closedSheetHeight = gridTopPadding + cellHeight + DRAWER_BOTTOM_PADDING -
            if (state.showLabels) DRAWER_CLOSED_HEIGHT_TRIM else 0.dp
        val openSheetHeightPx = with(density) { openSheetHeight.toPx() }
        val closedSheetHeightPx = with(density) { closedSheetHeight.toPx() }
        val navInsetPx = with(density) { navInsetDp.toPx() }
        val screenHeightPx = with(density) { screenHeightDp.toPx() }
        val drawerTravelPx = (openSheetHeightPx - closedSheetHeightPx).coerceAtLeast(0f)
        SideEffect {
            drawerTravelPxState.floatValue = drawerTravelPx
            sheetTopPxState.floatValue =
                (screenHeightPx - navInsetPx - openSheetHeightPx).coerceAtLeast(0f)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = 1f - (1f - WORKSPACE_CONTENT_SCALE) * drawerProgress
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin.Center
                },
        ) {
            HomeScreen(
                isLoading = state.isLoading,
                favoriteApps = favoriteApps,
                showLabels = state.showLabels,
                bottomInset = closedSheetHeight,
                onAppClick = { app -> launchApp(context, app) },
                onAppLongClick = { app -> selectedApp = app },
                onLongPressHome = { showSettings = true },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val scrimProgress = ((drawerProgress - SCRIM_VISIBLE_THRESHOLD) /
                        (SCRIM_FULL_THRESHOLD - SCRIM_VISIBLE_THRESHOLD)).coerceIn(0f, 1f)
                    if (scrimProgress > 0f) {
                        drawRect(Color.Black.copy(alpha = scrimProgress * SCRIM_MAX_ALPHA))
                    }
                }
                .then(
                    if (state.drawerOpen) {
                        Modifier.clickable(
                            interactionSource = scrimInteractionSource,
                            indication = null,
                            onClick = { viewModel.closeDrawer() },
                        )
                    } else {
                        Modifier
                    }
                ),
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(openSheetHeight + navInsetDp)
                .graphicsLayer {
                    translationY = (1f - drawerProgress) * drawerTravelPx
                },
        ) {
            AppDrawer(
                topRowApps = topRowApps,
                restApps = restApps,
                isLoading = state.isLoading,
                showLabels = state.showLabels,
                topRowLabelAlpha = {
                    if (state.showLabels) drawerProgress.coerceIn(0f, 1f) else 0f
                },
                columns = columns,
                cellHeight = cellHeight,
                topPadding = gridTopPadding,
                bottomPadding = gridBottomPadding,
                navBarInset = navInsetDp,
                visibleContentHeightPx = {
                    closedSheetHeightPx + drawerProgress * drawerTravelPx
                },
                dividerProgress = { drawerProgress },
                onAppClick = { app ->
                    viewModel.closeDrawer()
                    launchApp(context, app)
                },
                onAppLongClick = { app -> selectedApp = app },
                onMoveTopRowItem = { key, targetIndex ->
                    val keys = topRowApps.map { it.key }.toMutableList()
                    val from = keys.indexOf(key)
                    if (from >= 0) {
                        keys.removeAt(from)
                        keys.add(targetIndex.coerceIn(0, keys.size), key)
                        viewModel.setPinnedTopRow(keys)
                    }
                },
                onDismissDragStart = ::cancelDrawerAnimation,
                onDismissDrag = ::dragDrawer,
                onDismissDragEnd = { velocityY ->
                    settleDrawerFromDrag(velocityY, openThreshold = 0.75f)
                },
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(statusInsetDp + 24.dp)
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.36f),
                                Color.Transparent,
                            ),
                            startY = 0f,
                            endY = size.height,
                        ),
                    )
                },
        )

        selectedApp?.let { app ->
            val inTopRow = app.key in topRowKeys
            AppActionsDialog(
                app = app,
                isFavorite = app.key in state.favorites,
                isInTopRow = inTopRow,
                topRowFull = topRowFull,
                onDismiss = { selectedApp = null },
                onAddToHome = {
                    viewModel.addFavorite(app)
                    selectedApp = null
                },
                onRemoveFromHome = {
                    viewModel.removeFavorite(app.key)
                    selectedApp = null
                },
                onPinToTopRow = {
                    if (!topRowFull) {
                        val newOrder = topRowApps.map { it.key } + app.key
                        viewModel.setPinnedTopRow(newOrder.distinct().take(columns))
                    }
                    selectedApp = null
                },
                onUnpinFromTopRow = {
                    val newOrder = topRowApps.map { it.key }.filter { it != app.key }
                    viewModel.setPinnedTopRow(newOrder)
                    selectedApp = null
                },
                onRename = {
                    selectedApp = null
                    renameApp = app
                },
                onChangeIcon = {
                    selectedApp = null
                    iconApp = app
                },
                onHide = {
                    viewModel.hideApp(app)
                    selectedApp = null
                    Toast.makeText(context, "${app.label} hidden", Toast.LENGTH_SHORT).show()
                },
                onAppInfo = {
                    selectedApp = null
                    openAppInfo(context, app)
                },
                onUninstall = {
                    selectedApp = null
                    uninstallApp(context, app)
                },
            )
        }

        renameApp?.let { app ->
            RenameAppDialog(
                app = app,
                hasCustomLabel = app.key in state.customLabels,
                onSave = { newLabel ->
                    viewModel.renameApp(app, newLabel)
                    renameApp = null
                },
                onReset = {
                    viewModel.resetAppLabel(app.key)
                    renameApp = null
                },
                onDismiss = { renameApp = null },
            )
        }

        iconApp?.let { app ->
            ChangeIconDialog(
                app = app,
                selectedKey = state.customIcons[app.key],
                onSelect = { iconKey ->
                    viewModel.setAppIcon(app.key, iconKey)
                    iconApp = null
                },
                onDismiss = { iconApp = null },
            )
        }

        if (showSettings) {
            SettingsDialog(
                showLabels = state.showLabels,
                hiddenApps = hiddenAppEntries,
                onToggleLabels = viewModel::setShowLabels,
                onUnhideApp = { app -> viewModel.unhideApp(app.key) },
                onUnhideAll = viewModel::unhideAllApps,
                onResetHome = viewModel::resetHomeLayout,
                onDismiss = { showSettings = false },
            )
        }
    }
}
