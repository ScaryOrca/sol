package sh.warner.sol

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun AppIcon(
    app: AppEntry,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
) {
    val option = LauncherIconOption.fromKey(app.customIconKey)
    if (option != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(option.iconRes),
                contentDescription = app.label,
                tint = Color.Black,
                modifier = Modifier.size(size * 0.58f),
            )
        }
        return
    }

    val icon = app.icon
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = app.label,
            modifier = modifier.size(size),
            contentScale = ContentScale.Fit,
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.25f))
                .background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = app.label.take(1).uppercase(),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun AppActionsDialog(
    app: AppEntry,
    isFavorite: Boolean,
    isInTopRow: Boolean,
    topRowFull: Boolean,
    onDismiss: () -> Unit,
    onAddToHome: () -> Unit,
    onRemoveFromHome: () -> Unit,
    onPinToTopRow: () -> Unit,
    onUnpinFromTopRow: () -> Unit,
    onRename: () -> Unit,
    onChangeIcon: () -> Unit,
    onHide: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF24232A),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        icon = { AppIcon(app = app, size = 48.dp) },
        title = {
            Text(
                text = app.label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                DialogAction(
                    label = if (isFavorite) "Remove from home" else "Add to home",
                    onClick = if (isFavorite) onRemoveFromHome else onAddToHome,
                )
                DialogAction(
                    label = when {
                        isInTopRow -> "Remove from top row"
                        topRowFull -> "Top row is full"
                        else -> "Pin to top row"
                    },
                    onClick = if (isInTopRow) onUnpinFromTopRow else onPinToTopRow,
                    enabled = isInTopRow || !topRowFull,
                )
                DialogAction(label = "Rename app", onClick = onRename)
                DialogAction(label = "Change icon", onClick = onChangeIcon)
                DialogAction(label = "Hide app", onClick = onHide)
                DialogAction(label = "App info", onClick = onAppInfo)
                if (!app.isSystem) {
                    DialogAction(label = "Uninstall", onClick = onUninstall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.White)
            }
        },
    )
}

@Composable
fun SettingsDialog(
    showLabels: Boolean,
    hiddenApps: List<AppEntry>,
    onToggleLabels: (Boolean) -> Unit,
    onUnhideApp: (AppEntry) -> Unit,
    onUnhideAll: () -> Unit,
    onResetHome: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isDefaultHome by remember { mutableStateOf(isDefaultLauncher(context)) }
    var confirmReset by remember { mutableStateOf(false) }
    var showHiddenApps by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isDefaultHome = isDefaultLauncher(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF24232A),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text("Launcher settings") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                DialogAction(
                    label = if (isDefaultHome) {
                        "Default launcher (already set)"
                    } else {
                        "Set as default launcher"
                    },
                    enabled = !isDefaultHome,
                    onClick = {
                        requestDefaultLauncher(context)
                        isDefaultHome = isDefaultLauncher(context)
                    },
                )
                DialogAction(
                    label = "Change wallpaper",
                    onClick = {
                        changeWallpaper(context)
                        onDismiss()
                    },
                )
                DialogAction(
                    label = if (showLabels) "Hide app labels" else "Show app labels",
                    onClick = { onToggleLabels(!showLabels) },
                )
                DialogAction(
                    label = if (hiddenApps.isEmpty()) {
                        "Hidden apps (none)"
                    } else {
                        "Hidden apps (${hiddenApps.size})"
                    },
                    onClick = { showHiddenApps = true },
                )
                DialogAction(
                    label = "Reset home layout",
                    onClick = { confirmReset = true },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = Color.White)
            }
        },
    )

    if (showHiddenApps) {
        AlertDialog(
            onDismissRequest = { showHiddenApps = false },
            containerColor = Color(0xFF24232A),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Hidden apps") },
            text = {
                if (hiddenApps.isEmpty()) {
                    Text(
                        "No hidden apps. Long-press an app in the app drawer and choose " +
                            "\"Hide app\" to hide it.",
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(hiddenApps, key = { it.key }) { app ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIcon(app = app, size = 40.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = app.label,
                                    modifier = Modifier.weight(1f),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                TextButton(onClick = { onUnhideApp(app) }) {
                                    Text("Unhide")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHiddenApps = false }) {
                    Text("Close", color = Color.White)
                }
            },
            dismissButton = if (hiddenApps.size > 1) {
                {
                    TextButton(onClick = onUnhideAll) {
                        Text("Unhide all", color = Color.White)
                    }
                }
            } else {
                null
            },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = Color(0xFF24232A),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Reset home layout?") },
            text = {
                Text("This removes apps from your home screen.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetHome()
                        confirmReset = false
                        onDismiss()
                    },
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text("Cancel", color = Color.White)
                }
            },
        )
    }
}

@Composable
fun RenameAppDialog(
    app: AppEntry,
    hasCustomLabel: Boolean,
    onSave: (String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(app.key, app.label) { mutableStateOf(app.label) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF24232A),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text("Rename app") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("App name") },
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(text) },
                enabled = text.isNotBlank(),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (hasCustomLabel) {
                    TextButton(onClick = onReset) {
                        Text("Reset", color = Color.White)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = Color.White)
                }
            }
        },
    )
}

@Composable
fun ChangeIconDialog(
    app: AppEntry,
    selectedKey: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF24232A),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text("Change icon") },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.heightIn(max = 420.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "default") {
                    IconOptionCell(
                        label = "Default",
                        selected = selectedKey == null,
                        onClick = { onSelect(null) },
                    ) {
                        AppIcon(
                            app = app.copy(customIconKey = null),
                            size = 52.dp,
                        )
                    }
                }
                gridItems(LauncherIconOption.entries, key = { it.key }) { option ->
                    IconOptionCell(
                        label = option.label,
                        selected = selectedKey == option.key,
                        onClick = { onSelect(option.key) },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(option.iconRes),
                                contentDescription = option.label,
                                tint = Color.Black,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.White)
            }
        },
    )
}

@Composable
private fun IconOptionCell(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = if (selected) Color(0xFFA8C7FA) else Color.Transparent,
                shape = RoundedCornerShape(14.dp),
            )
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        Spacer(Modifier.size(4.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DialogAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Start,
            color = if (enabled) Color.White else Color.White.copy(alpha = 0.4f),
        )
    }
}
