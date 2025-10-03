package com.app.impairment.utils;

import android.content.Context;
import android.os.Build;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.util.HashMap;
import java.util.Locale;

public class TTSManager implements TextToSpeech.OnInitListener {

    private Context context;
    private TextToSpeech textToSpeech;
    private TextToSpeechListener listener;
    private boolean isInitialized = false;
    private static final String UTTERANCE_ID = "ImpairmentAppTTS";

    public interface TextToSpeechListener {
        void onTTSInitialized(boolean success);
        void onSpeechStart();
        void onSpeechComplete();
        void onSpeechError(String error);
    }

    public TTSManager(Context context, TextToSpeechListener listener) {
        this.context = context;
        this.listener = listener;
        initializeTextToSpeech();
    }

    private void initializeTextToSpeech() {
        textToSpeech = new TextToSpeech(context, this);
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            int result = textToSpeech.setLanguage(Locale.getDefault());
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                result = textToSpeech.setLanguage(Locale.ENGLISH);
            }

            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                if (listener != null) {
                    listener.onTTSInitialized(false);
                }
            } else {
                isInitialized = true;
                setupUtteranceProgressListener();
                if (listener != null) {
                    listener.onTTSInitialized(true);
                }
            }
        } else {
            if (listener != null) {
                listener.onTTSInitialized(false);
            }
        }
    }

    private void setupUtteranceProgressListener() {
        textToSpeech.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String utteranceId) {
                if (listener != null) {
                    listener.onSpeechStart();
                }
            }

            @Override
            public void onDone(String utteranceId) {
                if (listener != null) {
                    listener.onSpeechComplete();
                }
            }

            @Override
            public void onError(String utteranceId) {
                if (listener != null) {
                    listener.onSpeechError("Speech synthesis error");
                }
            }

            @Override
            public void onError(String utteranceId, int errorCode) {
                String errorMessage = getErrorMessage(errorCode);
                if (listener != null) {
                    listener.onSpeechError(errorMessage);
                }
            }
        });
    }

    public void speak(String text) {
        if (isInitialized && textToSpeech != null && text != null && !text.trim().isEmpty()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                textToSpeech.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID);
            } else {
                HashMap<String, String> params = new HashMap<>();
                params.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, UTTERANCE_ID);
                textToSpeech.speak(text, TextToSpeech.QUEUE_FLUSH, params);
            }
        }
    }

    public void pause() {
        if (textToSpeech != null && textToSpeech.isSpeaking()) {
            textToSpeech.stop();
        }
    }

    public void stop() {
        if (textToSpeech != null && textToSpeech.isSpeaking()) {
            textToSpeech.stop();
        }
    }

    public void setSpeechRate(float rate) {
        if (isInitialized && textToSpeech != null) {
            rate = Math.max(0.1f, Math.min(2.0f, rate));
            textToSpeech.setSpeechRate(rate);
        }
    }

    public void setPitch(float pitch) {
        if (isInitialized && textToSpeech != null) {
            pitch = Math.max(0.5f, Math.min(2.0f, pitch));
            textToSpeech.setPitch(pitch);
        }
    }

    public void setLanguage(Locale locale) {
        if (isInitialized && textToSpeech != null) {
            int result = textToSpeech.setLanguage(locale);
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                if (listener != null) {
                    listener.onSpeechError("Language not supported: " + locale.getDisplayName());
                }
            }
        }
    }

    public boolean isSpeaking() {
        return textToSpeech != null && textToSpeech.isSpeaking();
    }

    public boolean isInitialized() {
        return isInitialized;
    }

    public void shutdown() {
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
            textToSpeech = null;
            isInitialized = false;
        }
    }

    private String getErrorMessage(int errorCode) {
        switch (errorCode) {
            case TextToSpeech.ERROR_INVALID_REQUEST:
                return "Invalid TTS request";
            case TextToSpeech.ERROR_NETWORK:
                return "Network error for TTS";
            case TextToSpeech.ERROR_NETWORK_TIMEOUT:
                return "Network timeout for TTS";
            case TextToSpeech.ERROR_NOT_INSTALLED_YET:
                return "TTS engine not installed";
            case TextToSpeech.ERROR_OUTPUT:
                return "TTS output error";
            case TextToSpeech.ERROR_SERVICE:
                return "TTS service error";
            case TextToSpeech.ERROR_SYNTHESIS:
                return "TTS synthesis error";
            default:
                return "Unknown TTS error: " + errorCode;
        }
    }
}
