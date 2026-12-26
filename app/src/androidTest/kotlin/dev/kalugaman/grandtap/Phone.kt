package dev.kalugaman.grandtap

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Intent
import android.os.ParcelFileDescriptor
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.platform.app.InstrumentationRegistry
import dev.kalugaman.grandtap.config.LauncherConfig
import kotlinx.coroutines.runBlocking

/** Runs a command as the shell, which sees and does more than the app is allowed to. */
fun shell(command: String): String {
    val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
    return ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes().decodeToString() }
}

/** Everything the phone can open, whatever this app is allowed to see. */
fun installedApps(): List<ComponentName> = activities("-a ${Intent.ACTION_MAIN} -c ${Intent.CATEGORY_LAUNCHER}")

fun activities(intent: String): List<ComponentName> =
    shell("cmd package query-activities --brief $intent")
        .lines()
        .mapNotNull { ComponentName.unflattenFromString(it.trim()) }

fun SemanticsNode.textLayout(): TextLayoutResult {
    val results = mutableListOf<TextLayoutResult>()
    config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
    return results.single()
}

fun ComposeTestRule.isShown(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

/** The first second of a screen ignores taps, and a turned phone shows the screen twice. */
fun ComposeTestRule.tapUntil(
    target: SemanticsMatcher,
    condition: () -> Boolean,
) = waitInRealTime {
    if (isShown(target)) onNode(target).performClick()
    waitForIdle()
    condition()
}

/** The `waitUntil` of Compose would run a countdown down. */
fun waitInRealTime(condition: () -> Boolean) {
    repeat(100) {
        if (condition()) return
        Thread.sleep(50)
    }
    error("Waited in vain")
}

fun GrandTapApp.save(config: LauncherConfig) {
    runBlocking { configStore.update { config } }
}

/** Does [action] while the phone behaves as it does with a screen reader. */
fun exploringByTouch(action: () -> Unit) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val accessibility = instrumentation.targetContext.getSystemService(AccessibilityManager::class.java)

    fun explore(on: Boolean) {
        val flag = AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE
        instrumentation.uiAutomation.run {
            serviceInfo = serviceInfo.apply { flags = if (on) flags or flag else flags and flag.inv() }
        }
        repeat(100) { if (accessibility.isTouchExplorationEnabled != on) Thread.sleep(50) }
        check(accessibility.isTouchExplorationEnabled == on) { "Exploring by touch cannot be turned to $on" }
    }
    explore(true)
    try {
        action()
    } finally {
        explore(false)
    }
}
