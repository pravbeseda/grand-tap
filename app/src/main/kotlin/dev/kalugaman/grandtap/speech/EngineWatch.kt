package dev.kalugaman.grandtap.speech

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Longer than the two minutes in which a second crash of the same app brings up a dialog of Android. */
private const val REST_MILLIS = 3 * 60 * 1_000L

/** A day. An engine that crashes every time would otherwise cost a call every few minutes. */
private const val LONGER_REST = 24 * 20
private const val CONNECT_MILLIS = 1_000L

/** The dialog comes about a tenth of a second after the crash. */
private const val DIALOG_MILLIS = 1_000L

/** The constant is deprecated, because Android 12 and newer refuse it; it is sent only on Android 8. */
private const val CLOSE_SYSTEM_DIALOGS = "android.intent.action.CLOSE_SYSTEM_DIALOGS"

/**
 * Notices a speech engine that crashes before the end of a phrase, which Android does not tell the app. Its dialog about the crash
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
    @Volatile private var isBusy = false

    @Volatile private var crashedAt: Long? = null

    @Volatile private var crashedEngine: String? = null

    /** Null while nobody has chosen one, and Android takes its own. */
    private val chosenEngine: String?
        get() = Settings.Secure.getString(context.contentResolver, Settings.Secure.TTS_DEFAULT_SYNTH)

    /** In a row, without a phrase that was said in between. */
    @Volatile private var crashes = 0

    @Volatile private var isDialogDue = false

    private val connection =
        object : ServiceConnection {
            override fun onServiceConnected(
                name: ComponentName,
                binder: IBinder,
            ) {
                service.compareAndSet(null, binder)
            }

            override fun onServiceDisconnected(name: ComponentName) {
                if (!isBusy) return
                onCrash()
                isDialogDue = true
            }
        }

    private val phraseEnd =
        object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) = Unit

            override fun onDone(utteranceId: String) {
                finish()
                onRecovery()
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String) = finish()
        }

    val needsRest: Boolean
        get() {
            val rest = if (crashes > 1) restMillis * LONGER_REST else restMillis
            return crashedAt?.let { SystemClock.elapsedRealtime() - it < rest } == true && crashedEngine == chosenEngine
        }

    /** Comes before the first question to the engine. A crash that is faster than the connection would go unnoticed, so it waits. */
    suspend fun start(engine: TextToSpeech) {
        val name = engine.defaultEngine ?: return
        engine.setOnUtteranceProgressListener(phraseEnd)
        isBusy = true
        isBound = true
        context.bindService(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE).setPackage(name), connection, 0)
        withTimeoutOrNull(CONNECT_MILLIS) { service.first { it != null } }
    }

    /** Whatever happens to the engine from now on does not matter to the user. */
    fun finish() {
        isBusy = false
    }

    fun stop() {
        finish()
        service.value = null
        if (!isBound) return
        isBound = false
        context.unbindService(connection)
    }

    /** Also when the engine does not even start. */
    fun onCrash() {
        finish()
        val engine = chosenEngine
        crashes = if (engine == crashedEngine) crashes + 1 else 1
        crashedEngine = engine
        crashedAt = SystemClock.elapsedRealtime()
    }

    /** It works again. */
    fun onRecovery() {
        crashes = 0
        crashedAt = null
    }

    /**
     * Android 8 shows the dialog at the first crash already, and it takes every touch for five minutes. True when that is what
     * has just covered the screen; the dialog is then on its way out.
     */
    fun closeCrashDialog(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P || !hasJustCrashed()) return false
        if (isBusy) onCrash()
        // Whatever covers the screen next is something else.
        isDialogDue = false
        context.sendBroadcast(Intent(CLOSE_SYSTEM_DIALOGS))
        return true
    }

    /** After an exception the engine lives on until the dialog is closed; after any other crash it is dead, and the news may be late. */
    private fun hasJustCrashed(): Boolean {
        val failures = context.getSystemService(ActivityManager::class.java).processesInErrorState.orEmpty()
        val sinceCrash = SystemClock.elapsedRealtime() - (crashedAt ?: 0)
        return failures.any { it.condition == ActivityManager.ProcessErrorStateInfo.CRASHED } ||
            (isBusy && service.value?.pingBinder() == false) ||
            (isDialogDue && sinceCrash < DIALOG_MILLIS)
    }
}
