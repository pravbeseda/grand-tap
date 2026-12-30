package dev.kalugaman.grandtap.home

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Telephony
import android.telecom.TelecomManager
import androidx.core.net.toUri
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

    /** Null when the phone has no such app, or one without an icon. */
    suspend fun find(purpose: Purpose): Tile.App? =
        withContext(io) {
            val answers = answersTo(purpose)
            // Not all the icons of the phone: a new one shows nothing until the first tiles are found.
            val icons = answers.map { it.packageName }.distinct().flatMap { query(launcherIntent().setPackage(it)) }
            answers.iconAmong(icons)?.let { Tile.App(context.getString(purpose.label), it.packageName, it.activityName) }
        }

    /** Null for every app but those that [find] picks: a second camera keeps its own icon, by which the two can be told apart. */
    suspend fun purposeOf(app: Tile.App): Purpose? = Purpose.entries.firstOrNull { find(it)?.copy(label = app.label) == app }

    /** Calls and messages only go to the app that the phone uses for them: many a messenger offers to send an SMS too. */
    private fun answersTo(purpose: Purpose): List<Offer> =
        when (purpose) {
            Purpose.CALLS -> {
                val chosen = context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
                chosen?.let { query(Intent(Intent.ACTION_DIAL).setPackage(it)) }.orEmpty()
            }

            Purpose.MESSAGES -> {
                val chosen = Telephony.Sms.getDefaultSmsPackage(context)
                chosen?.let { query(Intent(Intent.ACTION_SENDTO, "smsto:".toUri()).setPackage(it)) }.orEmpty()
            }

            Purpose.CAMERA -> {
                query(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            }

            // Android has no name for such an app, but the makers of phones use the same word in the names of their packages.
            Purpose.MAGNIFIER -> {
                query(launcherIntent()).filter { "magnif" in it.packageName }
            }

            Purpose.GALLERY -> {
                query(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_GALLERY))
            }
        }

    /** An update may rename the activity that the tile remembers. The app is still there then, so it gets a second try. */
    fun open(app: Tile.App): Boolean =
        context.tryToStart(
            launcherIntent()
                .setComponent(ComponentName(app.packageName, app.activityName))
                .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        ) || context.packageManager.getLaunchIntentForPackage(app.packageName)?.let(context::tryToStart) == true

    fun openStockLauncher(): Boolean = openStock(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))

    /** The list of alarms in the clock app. */
    fun openAlarms(): Boolean = openStock(Intent(AlarmClock.ACTION_SHOW_ALARMS))

    /** The next one gets a try when the phone does not let others open the first. */
    private fun openStock(intent: Intent): Boolean =
        query(intent)
            .stockFirst(context.packageName)
            .any { context.tryToStart(Intent(intent).setClassName(it.packageName, it.activityName)) }

    private fun query(intent: Intent): List<Offer> =
        context.packageManager.queryIntentActivities(intent, 0).map { found ->
            val isSystem = found.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0
            Offer(found.activityInfo.packageName, found.activityInfo.name, isSystem, found.priority)
        }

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
