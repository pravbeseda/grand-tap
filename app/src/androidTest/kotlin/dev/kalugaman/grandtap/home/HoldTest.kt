package dev.kalugaman.grandtap.home

import android.os.Build
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import dev.kalugaman.grandtap.ui.BigText
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HoldTest {
    @get:Rule
    val compose = createComposeRule()

    private val clock get() = compose.onNodeWithText("20:58")
    private var minute by mutableIntStateOf(0)
    private lateinit var view: View
    private val held = mutableListOf<Int>()
    private var taps = 0

    @Before
    fun showTheClock() {
        compose.setContent {
            view = LocalView.current
            val now = minute
            BigText("20:58", Color.Black, Modifier.fillMaxSize().holdable("Settings", onTap = { taps++ }) { held += now })
        }
    }

    @Test
    fun countsOnlyAHoldOfFiveSeconds() {
        press(100)
        press(4_900)
        assertEquals(emptyList<Int>(), held)
        assertEquals(2, taps)

        press(5_100)
        assertEquals(listOf(0), held)
        assertEquals(2, taps)
    }

    @Test
    fun aFingerThatSlidesAwayDoesNothing() {
        clock.performTouchInput {
            down(center)
            moveTo(Offset(-50f, -50f))
            up()
        }

        compose.runOnIdle { assertEquals(0, taps) }
    }

    @Test
    fun goesOnWhenTheMinuteChangesDuringTheHold() {
        clock.performTouchInput {
            down(center)
            advanceEventTime(2_000)
            move()
        }
        minute = 1
        compose.waitForIdle()
        clock.performTouchInput {
            advanceEventTime(3_100)
            up()
        }

        compose.runOnIdle { assertEquals(listOf(1), held) }
    }

    @Test
    fun offersTheHoldToScreenReaders() {
        clock.performSemanticsAction(SemanticsActions.OnLongClick)

        compose.runOnIdle { assertEquals(listOf(0), held) }
    }

    /** A finger pressed hard is reported as a deep press, which ends the stock long press at once. */
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    @Test
    fun doesNotTakeAFirmPressForAHold() {
        val start = SystemClock.uptimeMillis()

        compose.runOnUiThread {
            touch(start, start, MotionEvent.ACTION_DOWN, MotionEvent.CLASSIFICATION_NONE)
            touch(start, start + 120, MotionEvent.ACTION_MOVE, MotionEvent.CLASSIFICATION_DEEP_PRESS)
        }
        compose.waitForIdle()
        val firm = held.toList()
        compose.runOnUiThread { touch(start, start + 200, MotionEvent.ACTION_UP, MotionEvent.CLASSIFICATION_NONE) }

        assertEquals(emptyList<Int>(), firm)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun touch(
        start: Long,
        at: Long,
        action: Int,
        classification: Int,
    ) {
        val finger = MotionEvent.PointerProperties().apply { toolType = MotionEvent.TOOL_TYPE_FINGER }
        val place =
            MotionEvent.PointerCoords().apply {
                x = 300f
                y = 300f
                pressure = 1f
                size = 1f
            }
        val event =
            MotionEvent.obtain(
                start,
                at,
                action,
                1,
                arrayOf(finger),
                arrayOf(place),
                0,
                0,
                1f,
                1f,
                0,
                0,
                InputDevice.SOURCE_TOUCHSCREEN,
                0,
                0,
                classification,
            )
        view.dispatchTouchEvent(requireNotNull(event) { "no event" })
    }

    private fun press(millis: Long) {
        clock.performTouchInput {
            down(center)
            advanceEventTime(millis)
            up()
        }
        compose.waitForIdle()
    }
}
