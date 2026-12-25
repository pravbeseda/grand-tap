package dev.kalugaman.grandtap.settings

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.shell
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** A phone that grants everything but [refused]. Taking a real permission away would end the process of the test. */
private class Phone(
    base: Context,
    private val refused: String?,
) : ContextWrapper(base) {
    override fun checkSelfPermission(permission: String) =
        if (permission == refused) PackageManager.PERMISSION_DENIED else PackageManager.PERMISSION_GRANTED
}

@RunWith(AndroidJUnit4::class)
class PhoneStateTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun everyPermissionCounts() {
        val permissions =
            listOf(
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_PHONE_STATE,
            )

        assertEquals(true, Phone(context, refused = null).phoneState().isAllowed)
        for (permission in permissions) assertEquals(permission, false, Phone(context, permission).phoneState().isAllowed)
    }

    @Test
    fun knowsWhetherItIsTheHomeScreenOfThePhone() {
        val home = shell("cmd package resolve-activity --brief -a ${Intent.ACTION_MAIN} -c ${Intent.CATEGORY_HOME}")

        assertEquals("${context.packageName}/" in home, context.phoneState().isHome)
    }

    /** One SIM card, or none: there is nothing to ask. */
    @Test
    fun findsNoQuestionAboutTheSimCardOnAnEmulator() {
        shell("pm grant ${context.packageName} ${Manifest.permission.READ_PHONE_STATE}")

        assertEquals(false, context.phoneState().asksForSim)
    }

    @Test
    fun androidHasThePagesOfTheChecklist() {
        for (page in listOf(
            Settings.ACTION_HOME_SETTINGS,
            TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS,
        )) {
            assertEquals(page, true, exists(page))
        }
    }

    /** It has no public name, so only a real phone tells whether the name is right. */
    @Test
    fun theSettingsOfAndroidHaveThePageOfTheSpeechEngines() {
        assumeTrue("The slim image of CI has no settings", exists(Settings.ACTION_SETTINGS))

        assertEquals(true, exists("com.android.settings.TTS_SETTINGS"))
    }

    /** The shell sees more than the app may. */
    private fun exists(page: String) = "No activity" !in shell("cmd package resolve-activity --brief -a $page")
}
