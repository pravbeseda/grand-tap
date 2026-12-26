package dev.kalugaman.grandtap.settings

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.telecom.PhoneAccount
import android.telecom.TelecomManager

/** The last two are one question to the helper. */
val AskedPermissions =
    arrayOf(
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.READ_PHONE_STATE,
    )

/** What the helper settles outside the app. */
class PhoneState(
    val isAllowed: Boolean,
    /** At every call Android then wants to know which SIM card to take, and the user cannot read the question. */
    val asksForSim: Boolean,
    val isHome: Boolean,
)

fun Context.phoneState() =
    PhoneState(
        isAllowed = AskedPermissions.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED },
        asksForSim = asksForSim(),
        isHome = isHome(),
    )

/** Before Android 10 there are no roles, and the phone is asked which home screen opens. */
private fun Context.isHome(): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
    } else {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == packageName
    }

/** False also without the permission to know; the open point about the permissions comes first then. */
private fun Context.asksForSim(): Boolean =
    try {
        val calls = getSystemService(TelecomManager::class.java)
        calls.callCapablePhoneAccounts.size > 1 && calls.getDefaultOutgoingPhoneAccount(PhoneAccount.SCHEME_TEL) == null
    } catch (ignored: SecurityException) {
        false
    }

fun homePages() = listOf(Intent(Settings.ACTION_HOME_SETTINGS))

fun androidPages() = listOf(Intent(Settings.ACTION_SETTINGS))

fun simPages() = listOf(Intent(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS))

/** The voices that [engine] offers, then the choice of an engine. That page has no public name, but Android has had it all along. */
fun voicePages(engine: String?) =
    listOfNotNull(
        engine?.let { Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).setPackage(it) },
        Intent("com.android.settings.TTS_SETTINGS"),
    )

/** The only way left once the phone no longer asks. */
fun Context.permissionPage() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
