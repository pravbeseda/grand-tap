package dev.kalugaman.grandtap

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import dev.kalugaman.grandtap.config.Tile
import kotlinx.coroutines.flow.MutableStateFlow

class TestRunner : AndroidJUnitRunner() {
    override fun newApplication(
        loader: ClassLoader,
        name: String,
        context: Context,
    ): Application = super.newApplication(loader, TestApp::class.java.name, context)
}

/** Never looks into the call log of the phone: a test says who was missed. */
class TestApp : GrandTapApp() {
    override val missedPerson = MutableStateFlow<Tile.Person?>(null)
}
