package dev.kalugaman.grandtap.call

import android.app.Activity
import android.app.Instrumentation.ActivityMonitor
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource
import java.util.concurrent.CopyOnWriteArrayList

/** Keeps the tests from calling anybody, and remembers whom they would have called. */
class Calls : ExternalResource() {
    /** The intents, whether they were refused or not. */
    val placed = CopyOnWriteArrayList<Intent>()

    /** The actions that the phone refuses, as it does without the permission or without an app for them. */
    var refused = emptySet<String>()

    private val monitor =
        object : ActivityMonitor() {
            override fun onStartActivity(intent: Intent): ActivityResult? {
                if (intent.action != Intent.ACTION_CALL && intent.action != Intent.ACTION_DIAL) return null
                placed += intent
                if (intent.action in refused) throw SecurityException("Refused by the test")
                return ActivityResult(Activity.RESULT_CANCELED, null)
            }
        }

    override fun before() = InstrumentationRegistry.getInstrumentation().addMonitor(monitor)

    override fun after() = InstrumentationRegistry.getInstrumentation().removeMonitor(monitor)
}
