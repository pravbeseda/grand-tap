package dev.kalugaman.grandtap.speech;

import android.media.AudioFormat;
import android.os.Process;
import android.os.SystemClock;
import android.speech.tts.SynthesisCallback;
import android.speech.tts.SynthesisRequest;
import android.speech.tts.TextToSpeech;
import android.speech.tts.TextToSpeechService;
import android.speech.tts.Voice;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A speech engine without sound that writes what it says to the file "said", one phrase on a line. It has a voice for each language
 * of the app, or only offers it for download while there is a file "download-" with the name of the language; a file
 * "unknown-" takes the language away. A British voice is
 * always there, but it never takes that one by itself. A phrase that ends with "die" ends it without a trace, and one that
 * ends with "throw" or "signal" crashes it, as an exception or an error in native code does; told to say "refuse", it breaks the
 * next connection. In Java, because its process has no Kotlin library: the build leaves out of the test package everything that the
 * app already brings.
 */
public class FakeEngine extends TextToSpeechService {
    private static final Set<String> TO_DOWNLOAD = Collections.singleton(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED);

    private static volatile boolean refuses;

    /** The first question of every new connection. */
    @Override
    protected int onIsLanguageAvailable(String language, String country, String variant) {
        if (refuses) {
            refuses = false;
            throw new IllegalStateException("A broken engine");
        }
        return "eng rus".contains(language) && !hasFile("unknown-" + language) ? TextToSpeech.LANG_AVAILABLE : TextToSpeech.LANG_NOT_SUPPORTED;
    }

    @Override
    protected String[] onGetLanguage() {
        return new String[] {"eng", "", ""};
    }

    @Override
    protected int onLoadLanguage(String language, String country, String variant) {
        return onIsLanguageAvailable(language, country, variant);
    }

    @Override
    public String onGetDefaultVoiceNameFor(String language, String country, String variant) {
        return language;
    }

    @Override
    public List<Voice> onGetVoices() {
        Voice british = new Voice("british", Locale.UK, Voice.QUALITY_NORMAL, Voice.LATENCY_NORMAL, false, Collections.emptySet());
        return Arrays.asList(voice("eng"), voice("rus"), british);
    }

    private Voice voice(String language) {
        Set<String> features = hasFile("download-" + language) ? TO_DOWNLOAD : Collections.emptySet();
        return new Voice(language, Locale.forLanguageTag(language), Voice.QUALITY_NORMAL, Voice.LATENCY_NORMAL, false, features);
    }

    private boolean hasFile(String name) {
        return getFileStreamPath(name).exists();
    }

    @Override
    public int onIsValidVoiceName(String name) {
        return TextToSpeech.SUCCESS;
    }

    @Override
    public int onLoadVoice(String name) {
        return TextToSpeech.SUCCESS;
    }

    @Override
    protected void onStop() {}

    @Override
    protected void onSynthesizeText(SynthesisRequest request, SynthesisCallback callback) {
        String phrase = request.getCharSequenceText().toString();
        if (phrase.endsWith("die")) Process.killProcess(Process.myPid());
        if (phrase.endsWith("throw")) throw new IllegalStateException("A broken engine");
        if (phrase.endsWith("signal")) signal();
        refuses = phrase.equals("refuse");
        write(phrase);
        callback.start(16_000, AudioFormat.ENCODING_PCM_16BIT, 1);
        callback.done();
    }

    /** The thread that speaks gets no further, as when the error is its own. */
    private static void signal() {
        try {
            Os.kill(Process.myPid(), OsConstants.SIGSEGV);
            SystemClock.sleep(10_000);
        } catch (ErrnoException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private void write(String phrase) {
        try (FileOutputStream said = openFileOutput("said", MODE_APPEND)) {
            said.write((phrase + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
