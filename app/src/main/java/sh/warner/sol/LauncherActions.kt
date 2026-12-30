package sh.warner.sol

import android.app.Activity
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast

fun launchApp(context: Context, app: AppEntry) {
    val intent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
        component = ComponentName(app.packageName, app.className)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
    }
    startSafely(context, intent, "Unable to open ${app.label}")
}

fun openAppInfo(context: Context, app: AppEntry) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", app.packageName, null),
    )
    startSafely(context, intent, "Unable to open app info")
}

fun uninstallApp(context: Context, app: AppEntry) {
    val packageUri = Uri.fromParts("package", app.packageName, null)
    val uninstallIntent = Intent(Intent.ACTION_UNINSTALL_PACKAGE, packageUri).apply {
        putExtra(Intent.EXTRA_RETURN_RESULT, false)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val launched = runCatching {
        context.startActivity(uninstallIntent)
        true
    }.getOrDefault(false)
    if (!launched) {
        val deleteIntent = Intent(Intent.ACTION_DELETE, packageUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startSafely(context, deleteIntent, "Unable to uninstall ${app.label}")
    }
}

fun changeWallpaper(context: Context) {
    val intent = Intent(Intent.ACTION_SET_WALLPAPER)
    val chooser = Intent.createChooser(intent, "Choose wallpaper")
    if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }.onFailure {
        startSafely(
            context,
            Intent(Settings.ACTION_DISPLAY_SETTINGS),
            "Unable to open wallpaper settings",
        )
    }
}

fun expandNotificationPanel(context: Context): Boolean {
    return runCatching {
        val statusBarManager = context.getSystemService("statusbar") ?: return false
        val method = statusBarManager.javaClass.getMethod("expandNotificationsPanel")
        method.invoke(statusBarManager)
        true
    }.getOrDefault(false)
}

fun isDefaultLauncher(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val roleManager = context.getSystemService(RoleManager::class.java)
        return roleManager?.isRoleHeld(RoleManager.ROLE_HOME) == true
    }
    val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val resolveInfo = context.packageManager.resolveActivity(
        homeIntent,
        PackageManager.MATCH_DEFAULT_ONLY,
    )
    return resolveInfo?.activityInfo?.packageName == context.packageName
}

fun requestDefaultLauncher(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val roleManager = context.getSystemService(RoleManager::class.java)
        if (roleManager != null && !roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
            val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }.onFailure {
                openHomeSettings(context)
            }
            return
        }
    }
    openHomeSettings(context)
}

private fun openHomeSettings(context: Context) {
    startSafely(
        context,
        Intent(Settings.ACTION_HOME_SETTINGS),
        "Unable to open home settings",
    )
}

private fun startSafely(context: Context, intent: Intent, errorMessage: String) {
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show()
    }
}
