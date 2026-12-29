package sh.warner.sol

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

const val WORKSPACE_COLUMNS = 4
const val WORKSPACE_ROWS = 4
const val WORKSPACE_PAGE_SIZE = WORKSPACE_COLUMNS * WORKSPACE_ROWS

data class AppEntry(
    val key: String,
    val packageName: String,
    val className: String,
    val label: String,
    val defaultLabel: String,
    val icon: ImageBitmap?,
    val isSystem: Boolean,
    val customIconKey: String? = null,
)

class AppRepository(private val context: Context) {
    private val packageManager = context.packageManager
    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()

    suspend fun loadApps(): List<AppEntry> = withContext(Dispatchers.IO) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }

        resolveInfos.mapNotNull { info ->
            val activityInfo = info.activityInfo ?: return@mapNotNull null
            if (activityInfo.packageName == context.packageName) return@mapNotNull null

            val key = ComponentName(activityInfo.packageName, activityInfo.name).flattenToString()
            val label = info.loadLabel(packageManager).toString().takeIf { it.isNotBlank() }
                ?: activityInfo.packageName
            val icon = iconCache[key] ?: runCatching {
                val drawable = info.loadIcon(packageManager)
                drawable.toBitmap(128, 128, Bitmap.Config.ARGB_8888).asImageBitmap()
            }.getOrNull()?.also { iconCache[key] = it }
            val isSystem = (activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

            AppEntry(
                key = key,
                packageName = activityInfo.packageName,
                className = activityInfo.name,
                label = label,
                defaultLabel = label,
                icon = icon,
                isSystem = isSystem,
            )
        }
            .distinctBy { it.key }
            .sortedWith { a, b -> a.label.compareTo(b.label, ignoreCase = true) }
    }
}
