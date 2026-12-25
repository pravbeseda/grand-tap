package io.github.pravbeseda.grandtap

import android.content.ComponentName
import android.content.Intent
import android.os.ParcelFileDescriptor
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.platform.app.InstrumentationRegistry

/** Runs a command as the shell, which sees and does more than the app is allowed to. */
fun shell(command: String): String {
    val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
    return ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes().decodeToString() }
}

/** Everything the phone can open, whatever this app is allowed to see. */
fun installedApps(): List<ComponentName> =
    shell("cmd package query-activities --brief -a ${Intent.ACTION_MAIN} -c ${Intent.CATEGORY_LAUNCHER}")
        .lines()
        .mapNotNull { ComponentName.unflattenFromString(it.trim()) }

fun SemanticsNode.textLayout(): TextLayoutResult {
    val results = mutableListOf<TextLayoutResult>()
    config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
    return results.single()
}
