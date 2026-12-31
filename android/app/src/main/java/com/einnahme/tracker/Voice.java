package com.einnahme.tracker;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Reads text aloud with the phone's text-to-speech engine (used in the easy view and the full-screen reminder). */
final class Voice implements TextToSpeech.OnInitListener {
    private final TextToSpeech tts;
    private boolean ready;
    private boolean failed;
    private final List<Runnable> pending = new ArrayList<>();
    private final Map<String, Runnable> done = new HashMap<>();
    private int counter;

    Voice(Context c) {
        tts = new TextToSpeech(c.getApplicationContext(), this);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String id) {
            }

            @Override
            public void onDone(String id) {
                finish(id);
            }

            @Override
            @SuppressWarnings("deprecation")
            public void onError(String id) {
                finish(id);
            }

            @Override
            public void onStop(String id, boolean interrupted) {
                finish(id);
            }
        });
    }

    private void finish(String id) {
        Runnable r;
        synchronized (done) {
            r = done.remove(id);
        }
        if (r != null) r.run();
    }

    @Override
    public void onInit(int status) {
        List<Runnable> run;
        synchronized (pending) {
            ready = status == TextToSpeech.SUCCESS;
            failed = !ready;
            run = new ArrayList<>(pending);
            pending.clear();
        }
        for (Runnable r : run) r.run();
    }

    /** Speaks text in the given language (BCP 47, e.g. "de"); whenDone runs afterwards, also if speaking is not possible. */
    void speak(final String text, final String lang, final Runnable whenDone) {
        synchronized (pending) {
            if (!ready && !failed) {
                pending.add(new Runnable() {
                    @Override
                    public void run() {
                        speak(text, lang, whenDone);
                    }
                });
                return;
            }
        }
        if (failed || text == null || text.trim().isEmpty()) {
            if (whenDone != null) whenDone.run();
            return;
        }
        try {
            if (lang != null && !lang.isEmpty()) {
                int r = tts.setLanguage(Locale.forLanguageTag(lang));
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) tts.setLanguage(Locale.getDefault());
            }
            tts.setSpeechRate(0.9f);   // a little slower: easier to follow
            String id = "u" + (++counter);
            if (whenDone != null) {
                synchronized (done) {
                    done.put(id, whenDone);
                }
            }
            if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) finish(id);
        } catch (Throwable e) {
            if (whenDone != null) whenDone.run();
        }
    }

    void stop() {
        try {
            tts.stop();
        } catch (Throwable ignored) {
        }
    }

    void shutdown() {
        try {
            tts.stop();
            tts.shutdown();
        } catch (Throwable ignored) {
        }
    }
}
