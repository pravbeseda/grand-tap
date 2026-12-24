package io.github.pravbeseda.grandtap.settings

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.pravbeseda.grandtap.GrandTapApp
import io.github.pravbeseda.grandtap.R
import io.github.pravbeseda.grandtap.config.Tile
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TilePageTest {
    @get:Rule
    val compose = createComposeRule()

    private val number = "content://contacts/data/1".toUri()

    @Test
    fun choosesANumberWhenAccessToContactsIsAllowed() {
        assertEquals(listOf(number), choose(allowed = true) { ActivityResult(Activity.RESULT_OK, Intent().setData(number)) })
    }

    @Test
    fun choosesANumberWhenAccessToContactsIsDenied() {
        assertEquals(listOf(number), choose(allowed = false) { ActivityResult(Activity.RESULT_OK, Intent().setData(number)) })
    }

    @Test
    fun choosesNothingWhenTheHelperGoesBack() {
        assertEquals(emptyList<Uri?>(), choose(allowed = true) { ActivityResult(Activity.RESULT_CANCELED, null) })
    }

    @Test
    fun saysThatThereIsNoContactsApp() {
        assertEquals(listOf<Uri?>(null), choose(allowed = true) { throw ActivityNotFoundException() })
    }

    private fun choose(
        allowed: Boolean,
        answer: () -> ActivityResult,
    ): List<Uri?> {
        val chosen = mutableListOf<Uri?>()
        val phone =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry =
                    object : ActivityResultRegistry() {
                        override fun <I, O> onLaunch(
                            requestCode: Int,
                            contract: ActivityResultContract<I, O>,
                            input: I,
                            options: ActivityOptionsCompat?,
                        ) {
                            dispatchResult(requestCode, if (contract is StartActivityForResult) answer() else allowed)
                        }
                    }
            }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides phone) {
                TilePage(Tile.Empty, preview = {}, onPerson = { chosen += it }, onChooseApp = {}, onChange = {})
            }
        }
        compose.onNodeWithText(ApplicationProvider.getApplicationContext<GrandTapApp>().getString(R.string.choose_person)).performClick()
        compose.waitForIdle()
        return chosen
    }
}
