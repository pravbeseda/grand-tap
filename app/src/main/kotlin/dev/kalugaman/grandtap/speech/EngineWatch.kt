package dev.kalugaman.grandtap.speech

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Longer than the two minutes in which a second crash of the same app brings up a dialog of Android. */
private const val REST_MILLIS = 3 * 60 * 1_000L
private const val CONNECT_MILLIS = 1_000L

/** The constant is deprecated, because Android 12 and newer refuse it; it is sent only on Android 8. */
private const val CLOSE_SYSTEM_DIALOGS = "android.intent.action.CLOSE_SYSTEM_DIALOGS"

/**
 * Notices a speech engine that crashes in the middle of a phrase, which Android does not tell the app. Its dialog about the crash
 * covers the home screen and would take back the call that is being announced, so the engine must not crash a second time.
 */
class EngineWatch(
    private val context: Context,
    private val restMillis: Long = REST_MILLIS,
) {
    /** The engine of the current phrase; the one that Android starts after a crash does not take its place. */
    private val service = MutableStateFlow<IBinder?>(null)
    private var isBound = false

    /** An idle engine may also be stopped for an update, which is no crash. */
    @Volatile private var isSpeaking = false

    @Volatile private var crashedAt: Long? = null

    private val connection =
        object : ServiceConnection {
            override fun onServiceConnected(
                name: ComponentName,
                binder: IBinder,
            ) {
                service.compareAndSet(null, binder)
            }

            override fun onServiceDisconnected(name: ComponentName) {
                if (isSpeaking) crashedAt = SystemClock.elapsedRealtime()
            }
        }

    private val phraseEnd =
        object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) = Unit

            override fun onDone(utteranceId: String) {
                isSpeaking = false
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String) = onDone(utteranceId)
        }

    val needsRest: Boolean
        get() = crashedAt?.let { SystemClock.elapsedRealtime() - it < restMillis } == true

    /** Comes right before a phrase. A crash that is faster than the connection would go unnoticed, so it waits for that. */
    suspend fun start(engine: TextToSpeech) {
        val name = engine.defaultEngine ?: return
        engine.setOnUtteranceProgressListener(phraseEnd)
        isBound = true
        context.bindService(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE).setPackage(name), connection, 0)
        withTimeoutOrNull(CONNECT_MILLIS) { service.first { it != null } }
        isSpeaking = true
    }

    fun stop() {
        isSpeaking = false
        service.value = null
        if (!isBound) return
        isBound = false
        context.unbindService(connection)
    }

    /**
     * Android 8 shows the dialog at the first crash already, and it takes every touch for five minutes. True when that is what
     * has just covered the screen; the dialog is then on its way out.
     */
    fun closeCrashDialog(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P || !hasCrashed()) return false
        // Whatever covers the screen next is something else.
        service.value = null
        context.sendBroadcast(Intent(CLOSE_SYSTEM_DIALOGS))
        return true
    }

    /** After an exception the engine lives on until the dialog is closed; after any other crash it is dead. */
    private fun hasCrashed(): Boolean {
        val failures = context.getSystemService(ActivityManager::class.java).processesInErrorState.orEmpty()
        return failures.any { it.condition == ActivityManager.ProcessErrorStateInfo.CRASHED } || service.value?.pingBinder() == false
    }
}
