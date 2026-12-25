package dev.kalugaman.grandtap.speech;

import android.media.AudioFormat;
import android.os.Process;
import android.speech.tts.SynthesisCallback;
import android.speech.tts.SynthesisRequest;
import android.speech.tts.TextToSpeech;
import android.speech.tts.TextToSpeechService;
import android.speech.tts.Voice;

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
 * of the app, or only offers it for download while there is a file "download-" with the name of the language. Told to say "die",
 * it crashes; told to say "refuse", it breaks the next connection. In Java, because its process has no Kotlin library: the build
 * leaves out of the test package everything that the app already brings.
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
        return "eng rus".contains(language) ? TextToSpeech.LANG_AVAILABLE : TextToSpeech.LANG_NOT_SUPPORTED;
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
        return Arrays.asList(voice("eng"), voice("rus"));
    }

    private Voice voice(String language) {
        Set<String> features = getFileStreamPath("download-" + language).exists() ? TO_DOWNLOAD : Collections.emptySet();
        return new Voice(language, Locale.forLanguageTag(language), Voice.QUALITY_NORMAL, Voice.LATENCY_NORMAL, false, features);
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
        if (phrase.equals("die")) Process.killProcess(Process.myPid());
        refuses = phrase.equals("refuse");
        write(phrase);
        callback.start(16_000, AudioFormat.ENCODING_PCM_16BIT, 1);
        callback.done();
    }

    private void write(String phrase) {
        try (FileOutputStream said = openFileOutput("said", MODE_APPEND)) {
            said.write((phrase + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
