package dev.kalugaman.grandtap.home

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Places are shares of the width: 0 is in front of the user, 1 is just behind the right edge. */
class SlideTest {
    private val slide = Slide()

    @Test
    fun `both screens go with the finger, and the next one comes from the other side`() =
        onPhone {
            slide.pull(HomePage.MAIN, HomePage.RIGHT, shift = -0.3f)
            frames(30)
            assertEquals(listOf(-0.3f, 0.7f), places(HomePage.MAIN, HomePage.RIGHT))

            slide.pull(HomePage.MAIN, HomePage.LEFT, shift = 0.2f)
            frames(30)
            assertEquals(listOf(0.2f, -0.8f), places(HomePage.MAIN, HomePage.LEFT))
        }

    /** A real finger never rests: it is somewhere else in every frame. */
    @Test
    fun `the screens go with a finger that keeps moving`() =
        onPhone {
            for (step in 1..20) {
                slide.pull(HomePage.MAIN, HomePage.RIGHT, shift = -0.02f * step)
                frames(1)
                assertEquals(-0.02f * step, place(HomePage.MAIN))
            }
        }

    @Test
    fun `after a turn the next screen slides to its place, within the 300 ms of the plan`() =
        onPhone {
            turnFromMainToRight()
            frames(5)
            assertTrue("Still on its way", place(HomePage.RIGHT) in 0.01f..0.69f)

            frames(17)
            assertNull(slide.neighbours)
        }

    @Test
    fun `after a weak swipe the screen slides back`() =
        onPhone {
            slide.pull(HomePage.MAIN, HomePage.RIGHT, shift = -0.15f)
            frames(30)
            slide.release(turnedTo = null)
            frames(5)
            assertTrue("Still on its way", place(HomePage.MAIN) in -0.14f..-0.001f)

            frames(17)
            assertNull(slide.neighbours)
        }

    /** The movement back to the old screen begins before the page changes, and without animations it would be over at once. */
    @Test
    fun `where the animations are switched off, a turn does not show the old screen again`() =
        onPhone(animations = 0f) {
            slide.pull(HomePage.MAIN, HomePage.RIGHT, shift = -0.3f)
            frames(5)
            slide.release(turnedTo = HomePage.RIGHT)
            frames(1)
            assertEquals(-0.3f, place(HomePage.MAIN))

            open(HomePage.RIGHT)
            frames(3)
            assertNull(slide.neighbours)
        }

    @Test
    fun `nothing moves where there is no screen`() =
        onPhone {
            slide.pull(HomePage.MAIN, next = null, shift = 0.5f)
            frames(5)

            assertNull(slide.neighbours)
        }

    /** A trembling finger swipes twice, and there is nothing beside the screen that has just come in. */
    @Test
    fun `a finger that pulls at nothing does not bring back the screen that is on its way out`() =
        onPhone {
            turnFromMainToRight()
            frames(5)
            val before = place(HomePage.RIGHT)

            slide.pull(HomePage.RIGHT, next = null, shift = -0.2f)
            frames(5)
            assertTrue("On to its place", place(HomePage.RIGHT) < before)

            frames(17)
            assertNull(slide.neighbours)
        }

    @Test
    fun `Back does not wait for a turn to end`() =
        onPhone {
            turnFromMainToRight()
            frames(5)

            open(HomePage.MAIN)
            frames(1)

            assertNull(slide.neighbours)
        }

    @Test
    fun `Back does not wait for a weak swipe to slide back`() =
        onPhone(HomePage.RIGHT) {
            slide.pull(HomePage.RIGHT, HomePage.MAIN, shift = 0.15f)
            frames(30)
            slide.release(turnedTo = null)
            frames(5)

            open(HomePage.MAIN)
            frames(1)

            assertNull(slide.neighbours)
        }

    private suspend fun Phone.turnFromMainToRight() {
        slide.pull(HomePage.MAIN, HomePage.RIGHT, shift = -0.3f)
        frames(30)
        slide.release(turnedTo = HomePage.RIGHT)
        open(HomePage.RIGHT)
    }

    private fun place(page: HomePage) = requireNotNull(slide.neighbours) { "Nothing moves" }.placeOf(page)

    private fun places(vararg pages: HomePage) = pages.map(::place)

    private fun onPhone(
        page: HomePage = HomePage.MAIN,
        animations: Float = 1f,
        test: suspend Phone.() -> Unit,
    ) {
        val clock = BroadcastFrameClock()
        val scale =
            object : MotionDurationScale {
                override val scaleFactor = animations
            }
        runBlocking(clock + scale) {
            val phone = Phone(this, clock)
            phone.open(page)
            phone.test()
            phone.close()
        }
    }

    /** Stands in for Compose: it starts the movement anew with every page, and draws 60 frames a second. */
    private inner class Phone(
        private val scope: CoroutineScope,
        private val clock: BroadcastFrameClock,
    ) {
        private var moving: Job? = null
        private var nanos = 0L

        suspend fun open(page: HomePage) {
            close()
            moving = scope.launch { slide.move(page) }
            settle()
        }

        suspend fun close() {
            moving?.cancelAndJoin()
        }

        suspend fun frames(count: Int) =
            repeat(count) {
                Snapshot.sendApplyNotifications()
                settle()
                nanos += 16_666_667
                clock.sendFrame(nanos)
                settle()
            }

        private suspend fun settle() = repeat(5) { yield() }
    }
}
