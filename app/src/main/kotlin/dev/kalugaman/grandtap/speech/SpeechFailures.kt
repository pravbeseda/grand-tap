package dev.kalugaman.grandtap.speech

/**
 * Android connects to the speech engine on a thread of its own, where an exception of a broken engine would end the app, and
 * again at every start of the home screen. Such a thread is allowed to die; everything else goes on to [next].
 */
class SpeechFailures(
    private val mainThread: Thread,
    private val next: Thread.UncaughtExceptionHandler?,
) : Thread.UncaughtExceptionHandler {
    override fun uncaughtException(
        thread: Thread,
        failure: Throwable,
    ) {
        if (thread == mainThread || !isFromSpeech(failure)) next?.uncaughtException(thread, failure)
    }

    private fun isFromSpeech(failure: Throwable) =
        generateSequence(failure) { it.cause }.any { cause -> cause.stackTrace.any { it.className.startsWith("android.speech.tts.") } }
}
