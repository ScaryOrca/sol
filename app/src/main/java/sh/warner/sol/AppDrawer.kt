package sh.warner.sol

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

@Composable
fun AppDrawer(
    topRowApps: List<AppEntry>,
    restApps: List<AppEntry>,
    isLoading: Boolean,
    showLabels: Boolean,
    topRowLabelAlpha: () -> Float,
    columns: Int,
    cellHeight: Dp,
    topPadding: Dp,
    bottomPadding: Dp,
    navBarInset: Dp,
    visibleContentHeightPx: () -> Float,
    dividerProgress: () -> Float,
    onAppClick: (AppEntry) -> Unit,
    onAppLongClick: (AppEntry) -> Unit,
    onMoveTopRowItem: (String, Int) -> Unit,
    onDismissDragStart: () -> Unit,
    onDismissDrag: (Float) -> Unit,
    onDismissDragEnd: (Float) -> Unit,
) {
    val gridState = rememberLazyGridState()
    val drawerInteractionSource = remember { MutableInteractionSource() }
    var gridWidthPx by remember { mutableFloatStateOf(1f) }
    val spacingPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        DRAWER_HORIZONTAL_SPACING_DP.dp.toPx()
    }
    val currentOnDragStart = rememberUpdatedState(onDismissDragStart)
    val currentOnDrag = rememberUpdatedState(onDismissDrag)
    val currentOnDragEnd = rememberUpdatedState(onDismissDragEnd)

    // Pull-to-dismiss: when the grid is at the top, downward drags are left over by the grid
    // as unconsumed nested-scroll delta; consume them and move the sheet instead. Upward drags
    // while backtracking are consumed in pre-scroll so the grid can't steal them.
    val dismissScrollConnection = remember {
        object : NestedScrollConnection {
            private var dragging = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && dragging && available.y < 0f) {
                    currentOnDrag.value(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    if (!dragging) {
                        dragging = true
                        currentOnDragStart.value()
                    }
                    currentOnDrag.value(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragging) {
                    dragging = false
                    currentOnDragEnd.value(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity,
            ): Velocity {
                if (dragging) {
                    dragging = false
                    currentOnDragEnd.value(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = drawerInteractionSource,
                indication = null,
                onClick = {},
            ),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = LAUNCHER_SURFACE_COLOR,
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = navBarInset)
                .padding(horizontal = 12.dp)
                .drawWithContent {
                    val clipBottom = visibleContentHeightPx().coerceIn(0f, size.height)
                    clipRect(right = size.width, bottom = clipBottom) {
                        this@drawWithContent.drawContent()
                    }
                },
        ) {
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }

                topRowApps.isEmpty() && restApps.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No apps found",
                            color = Color.White.copy(alpha = 0.7f),
                        )
                    }
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        state = gridState,
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { gridWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                            .nestedScroll(dismissScrollConnection),
                        contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding),
                        horizontalArrangement = Arrangement.spacedBy(
                            DRAWER_HORIZONTAL_SPACING_DP.dp,
                        ),
                        verticalArrangement = Arrangement.Top,
                    ) {
                        items(topRowApps, key = { "top:${it.key}" }) { app ->
                            TopRowGridItem(
                                app = app,
                                cellHeight = cellHeight,
                                bottomGap = if (restApps.isNotEmpty()) {
                                    DRAWER_DIVIDER_GAP_BEFORE
                                } else {
                                    0.dp
                                },
                                reserveLabel = showLabels,
                                labelAlpha = topRowLabelAlpha,
                                columns = columns,
                                gridWidthPx = gridWidthPx,
                                spacingPx = spacingPx,
                                topRowApps = topRowApps,
                                onAppClick = onAppClick,
                                onAppLongClick = onAppLongClick,
                                onMoveTopRowItem = onMoveTopRowItem,
                            )
                        }
                        if (restApps.isNotEmpty()) {
                            item(
                                key = "top_row_divider",
                                span = { GridItemSpan(maxLineSpan) },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(DRAWER_DIVIDER_HEIGHT + DRAWER_DIVIDER_GAP_AFTER),
                                    contentAlignment = Alignment.TopCenter,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(DRAWER_DIVIDER_HEIGHT)
                                            .drawBehind {
                                                val alpha = dividerProgress().coerceIn(0f, 1f)
                                                if (alpha > 0f) {
                                                    drawRect(Color.White.copy(alpha = 0.10f * alpha))
                                                }
                                            },
                                    )
                                }
                            }
                        }
                        items(restApps, key = { "app:${it.key}" }) { app ->
                            DrawerAppItem(
                                app = app,
                                showLabels = showLabels,
                                cellHeight = cellHeight,
                                onClick = { onAppClick(app) },
                                onLongClick = { onAppLongClick(app) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopRowGridItem(
    app: AppEntry,
    cellHeight: Dp,
    bottomGap: Dp,
    reserveLabel: Boolean,
    labelAlpha: () -> Float,
    columns: Int,
    gridWidthPx: Float,
    spacingPx: Float,
    topRowApps: List<AppEntry>,
    onAppClick: (AppEntry) -> Unit,
    onAppLongClick: (AppEntry) -> Unit,
    onMoveTopRowItem: (String, Int) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val currentApps = rememberUpdatedState(topRowApps)
    val currentOnAppClick = rememberUpdatedState(onAppClick)
    val currentOnAppLongClick = rememberUpdatedState(onAppLongClick)
    val currentOnMove = rememberUpdatedState(onMoveTopRowItem)
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(cellHeight + bottomGap),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(cellHeight)
                .zIndex(if (dragging) 1f else 0f)
                .clip(RoundedCornerShape(16.dp))
                .graphicsLayer {
                    translationX = if (dragging) dragOffsetX else 0f
                    val scale = if (dragging) 1.12f else 1f
                    scaleX = scale
                    scaleY = scale
                }
                .longPressDragGesture(
                    onTap = { currentOnAppClick.value(app) },
                    onLongPressStart = {
                        dragging = true
                        dragOffsetX = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDrag = { deltaX ->
                        if (dragging) {
                            dragOffsetX += deltaX
                        }
                    },
                    onDragEnd = { moved ->
                        if (dragging) {
                            val list = currentApps.value
                            val fromIndex = list.indexOfFirst { it.key == app.key }
                            if (moved && fromIndex >= 0 && list.size > 1) {
                                val cellWidth =
                                    ((gridWidthPx - spacingPx * (columns - 1)) / columns)
                                        .coerceAtLeast(1f)
                                val centerX =
                                    fromIndex * (cellWidth + spacingPx) + cellWidth / 2f
                                val visualCenter = centerX + dragOffsetX
                                val target = ((visualCenter - cellWidth / 2f) /
                                    (cellWidth + spacingPx))
                                    .roundToInt()
                                    .coerceIn(0, list.size - 1)
                                if (target != fromIndex) {
                                    currentOnMove.value(app.key, target)
                                }
                            } else if (!moved) {
                                currentOnAppLongClick.value(app)
                            }
                            dragging = false
                            dragOffsetX = 0f
                        }
                    },
                )
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            DrawerAppItemContent(
                app = app,
                reserveLabel = reserveLabel,
                labelAlpha = labelAlpha,
                iconSize = 60.dp,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerAppItem(
    app: AppEntry,
    showLabels: Boolean,
    cellHeight: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(cellHeight + DRAWER_ROW_SPACING),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(cellHeight)
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 2.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            DrawerAppItemContent(
                app = app,
                reserveLabel = showLabels,
                labelAlpha = { if (showLabels) 1f else 0f },
                iconSize = 60.dp,
            )
        }
    }
}

@Composable
private fun DrawerAppItemContent(
    app: AppEntry,
    reserveLabel: Boolean,
    labelAlpha: () -> Float,
    iconSize: Dp,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppIcon(app = app, size = iconSize)
        if (reserveLabel) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = app.label,
                modifier = Modifier.graphicsLayer {
                    alpha = labelAlpha().coerceIn(0f, 1f)
                },
                color = Color.White,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
