package dev.kalugaman.grandtap.home

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.kalugaman.grandtap.shell
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceStatusTest {
    private val status = DeviceStatus(ApplicationProvider.getApplicationContext())
    private val otherClock = "${InstrumentationRegistry.getInstrumentation().context.packageName}/${OtherClock::class.java.name}"

    @After
    fun takeTheAlarmAway() = tellTheOtherClock("")

    @Test
    fun followsTheNextAlarmThatAnotherAppSets() {
        // So soon that no alarm of the phone itself comes first.
        val soon = System.currentTimeMillis() / 1_000 * 1_000 + 300_000

        for (at in listOf(soon, soon - 60_000)) {
            tellTheOtherClock("--el at $at")
            waitForAlarm { it == at }
        }
        takeTheAlarmAway()
        waitForAlarm { it != soon - 60_000 }
    }

    /** While the flow is watched, and not only when somebody asks again. */
    @Test
    fun hearsOfAnAlarmThatIsSetWhileItWatches() {
        val at = System.currentTimeMillis() / 1_000 * 1_000 + 300_000
        var isFirst = true

        waitForAlarm {
            if (isFirst) tellTheOtherClock("--el at $at")
            isFirst = false
            it == at
        }
    }

    private fun waitForAlarm(condition: (Long?) -> Boolean) {
        runBlocking { withTimeout(10_000) { status.nextAlarm.first { condition(it) } } }
    }

    private fun tellTheOtherClock(extra: String) {
        shell("am broadcast --include-stopped-packages -n $otherClock $extra")
    }
}
