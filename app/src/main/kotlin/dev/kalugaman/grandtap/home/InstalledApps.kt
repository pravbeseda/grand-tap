package dev.kalugaman.grandtap.home

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.provider.Settings
import dev.kalugaman.grandtap.config.Tile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator

/** The apps on the phone and the way to open them. */
class InstalledApps(
    private val context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun list(): List<Tile.App> =
        withContext(io) {
            val packages = context.packageManager
            packages
                .queryIntentActivities(launcherIntent(), 0)
                .filter { it.activityInfo.packageName != context.packageName }
                .map { Tile.App(it.loadLabel(packages).toString(), it.activityInfo.packageName, it.activityInfo.name) }
                .sortedByLabel()
        }

    /** An update may rename the activity that the tile remembers. The app is still there then, so it gets a second try. */
    fun open(app: Tile.App): Boolean =
        context.tryToStart(
            launcherIntent()
                .setComponent(ComponentName(app.packageName, app.activityName))
                .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        ) || context.packageManager.getLaunchIntentForPackage(app.packageName)?.let(context::tryToStart) == true

    /** The next one gets a try when the phone does not let others open the first. */
    fun openStockLauncher(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager
            .queryIntentActivities(home, 0)
            .map { found ->
                val isSystem = found.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0
                HomeApp(found.activityInfo.packageName, found.activityInfo.name, isSystem, found.priority)
            }.stockFirst(context.packageName)
            .any { context.tryToStart(Intent(home).setClassName(it.packageName, it.activityName)) }
    }

    fun openAndroidSettings(): Boolean = context.tryToStart(Intent(Settings.ACTION_SETTINGS))

    private fun launcherIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
}

/** False when there is nothing to open: the app was removed, or it does not let others in. Back leads to the activity that asks. */
fun Context.tryToStart(intent: Intent): Boolean =
    try {
        startActivity(if (this is Activity) intent else intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (ignored: ActivityNotFoundException) {
        false
    } catch (ignored: SecurityException) {
        false
    }

/** As a dictionary does in the language of the phone: a plain sort would put "apple" after "Zoom". */
fun List<Tile.App>.sortedByLabel(): List<Tile.App> = sortedWith(compareBy(Collator.getInstance()) { it.label })
