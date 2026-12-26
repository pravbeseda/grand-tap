package dev.kalugaman.grandtap.home

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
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
            query(launcherIntent())
                .filter { it.activityInfo.packageName != context.packageName }
                .map { Tile.App(it.loadLabel(packages).toString(), it.activityInfo.packageName, it.activityInfo.name) }
                .sortedByLabel()
        }

    /** Null when the phone has no such app, or one without an icon. */
    suspend fun find(purpose: Purpose): Tile.App? =
        withContext(io) {
            // The helper knows the apps that came with the phone.
            val answers = answersTo(purpose).sortedByDescending { it.isSystem }.map { it.activityInfo }
            answers.firstNotNullOfOrNull { answer ->
                val icons = query(launcherIntent().setPackage(answer.packageName)).map { it.activityInfo }
                // Some phones keep the calls and the contacts in one package, with an icon for each.
                val icon =
                    icons.find { icon -> answers.any { it.packageName == icon.packageName && it.name == icon.name } } ?: icons.firstOrNull()
                icon?.let { Tile.App(context.getString(purpose.label), it.packageName, it.name) }
            }
        }

    private fun answersTo(purpose: Purpose): List<ResolveInfo> =
        when (purpose) {
            Purpose.CALLS -> {
                val chosen = context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
                query(Intent(Intent.ACTION_DIAL).setPackage(chosen))
            }

            Purpose.MESSAGES -> {
                val chosen = Telephony.Sms.getDefaultSmsPackage(context)
                query(Intent(Intent.ACTION_SENDTO, "smsto:".toUri()).setPackage(chosen))
            }

            Purpose.CAMERA -> {
                query(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            }

            // Android has no name for such an app, but the makers of phones use the same word in the names of their packages.
            Purpose.MAGNIFIER -> {
                query(launcherIntent()).filter { "magnif" in it.activityInfo.packageName }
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

    /** The next one gets a try when the phone does not let others open the first. */
    fun openStockLauncher(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return query(home)
            .map { HomeApp(it.activityInfo.packageName, it.activityInfo.name, it.isSystem, it.priority) }
            .stockFirst(context.packageName)
            .any { context.tryToStart(Intent(home).setClassName(it.packageName, it.activityName)) }
    }

    private fun query(intent: Intent): List<ResolveInfo> = context.packageManager.queryIntentActivities(intent, 0)

    private val ResolveInfo.isSystem get() = activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0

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
