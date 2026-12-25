package io.github.pravbeseda.grandtap.home

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import io.github.pravbeseda.grandtap.config.Tile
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

    fun open(app: Tile.App): Boolean =
        start(
            launcherIntent()
                .setComponent(ComponentName(app.packageName, app.activityName))
                .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        )

    fun openAndroidSettings(): Boolean = start(Intent(Settings.ACTION_SETTINGS))

    private fun launcherIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

    /** False when there is nothing to open: the app was removed, or it does not let others in. */
    private fun start(intent: Intent): Boolean =
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (ignored: ActivityNotFoundException) {
            false
        } catch (ignored: SecurityException) {
            false
        }
}

/** As a dictionary does in the language of the phone: a plain sort would put "apple" after "Zoom". */
fun List<Tile.App>.sortedByLabel(): List<Tile.App> = sortedWith(compareBy(Collator.getInstance()) { it.label })
