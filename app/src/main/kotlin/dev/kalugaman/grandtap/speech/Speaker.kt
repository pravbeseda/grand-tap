package dev.kalugaman.grandtap.speech

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.view.accessibility.AccessibilityManager
import dev.kalugaman.grandtap.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.retry
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

private const val ENGINE_START_MILLIS = 10_000L

/** With TalkBack on, TalkBack does the talking, and the app itself is silent. */
fun Context.isExploredByTouch() = getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled

/** [engine] is null when none is there, none is chosen, or the chosen one does not start or does not know the language. */
data class SpeechState(
    val engine: String?,
    val hasVoice: Boolean,
)

/**
 * Says short phrases with the speech engine of the phone; silent when there is none, or no voice on the phone itself for the
 * language of the texts. It works off the main thread, because every call to an engine waits for it, and an engine can hang.
 */
class Speaker(
    private val context: Context,
    private val watch: EngineWatch,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val isEnabled: suspend () -> Boolean,
) {
    /** Of the texts. */
    private val textLanguage get() = Locale.forLanguageTag(context.getString(R.string.speech_language))

    /** Only the latest phrase is worth saying, also when the engine is still starting. */
    private val phrases = Channel<String>(Channel.CONFLATED)
    private var engine: TextToSpeech? = null

    init {
        // The exceptions of an engine are thrown here as well. They cost the phrase, never the home screen.
        phrases
            .receiveAsFlow()
            .onEach(::speak)
            .retry()
            .launchIn(CoroutineScope(io))
    }

    /** Replaces the phrase that is being said. */
    fun say(phrase: String) {
        phrases.trySend(phrase)
    }

    /** Silence, with the engine started, so that the next phrase is heard at once. */
    fun hush() = say("")

    /** Whether the phone can speak to the user at all. Asks the engine, which takes a second or two, and always lets go of it. */
    suspend fun state(): SpeechState =
        withContext(NonCancellable + io) {
            val (probe, status) = connect()
            try {
                val isUseful = status == TextToSpeech.SUCCESS && probe.isLanguageAvailable(textLanguage) != TextToSpeech.LANG_NOT_SUPPORTED
                val hasVoice = isUseful && probe.hasVoice()
                if (hasVoice) watch.onRecovery()
                if (status == null) watch.onCrash()
                SpeechState(engine = probe.defaultEngine.takeIf { isUseful }, hasVoice)
            } catch (ignored: RuntimeException) {
                // Whatever a broken engine throws.
                SpeechState(engine = null, hasVoice = false)
            } finally {
                probe.shutdown()
            }
        }

    /**
     * Connects anew for every phrase: a connection does not survive an update or a crash of the engine, and does not follow the
     * choice of another one.
     */
    private suspend fun speak(phrase: String) {
        if (watch.needsRest || !isWanted()) return keep(null)
        val (fresh, status) = connect()
        keep(fresh)
        when (status) {
            TextToSpeech.SUCCESS -> {
                fresh.sayOnce(phrases.tryReceive().getOrNull() ?: phrase)
            }

            null -> {
                // It hangs, or crashes at its start; Android would start it again and again for as long as it is wanted.
                keep(null)
                watch.onCrash()
            }
        }
    }

    private suspend fun TextToSpeech.sayOnce(phrase: String) {
        if (phrase.isEmpty()) return
        watch.start(this)
        if (!hasVoice()) return watch.finish()
        setAudioAttributes(AUDIBLE)
        speak(phrase, TextToSpeech.QUEUE_FLUSH, null, PHRASE)
    }

    /** The answer of the engine, or null when it gave none in time. */
    private suspend fun connect(): Pair<TextToSpeech, Int?> {
        val started = CompletableDeferred<Int>()
        val fresh = TextToSpeech(context) { started.complete(it) }
        return fresh to withTimeoutOrNull(ENGINE_START_MILLIS) { started.await() }
    }

    private suspend fun isWanted() = isEnabled() && !context.isExploredByTouch()

    /** The last connection keeps the engine running until the next phrase. Closing it ends the phrase that is being said. */
    private fun keep(next: TextToSpeech?) {
        val last = engine
        engine = next
        watch.stop()
        last?.shutdown()
    }

    /** The engine may prefer a voice that is not on the phone, such as the American one where only the British one is. */
    private fun TextToSpeech.hasVoice(): Boolean {
        if (setLanguage(textLanguage) < TextToSpeech.LANG_AVAILABLE) return false
        return voice?.isOnPhone() == true ||
            voices.orEmpty().any {
                it.isOnPhone() && it.locale.isO3Language == textLanguage.isO3Language && setVoice(it) == TextToSpeech.SUCCESS
            }
    }

    /** Google's engine claims a language whose voice is not on the phone, and then sends the phrase to its server. */
    private fun Voice.isOnPhone() =
        !isNetworkConnectionRequired && features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true

    private companion object {
        /** An engine reports the end only of a phrase that has a name. */
        const val PHRASE = "phrase"

        /** As loud as media, but not muted by "do not disturb". */
        val AUDIBLE: AudioAttributes =
            AudioAttributes
                .Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
    }
}
