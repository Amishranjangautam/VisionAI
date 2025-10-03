package com.app.impairment.utils;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;
import java.util.Locale;

public class STTManager implements RecognitionListener {

    private Context context;
    private SpeechRecognizer speechRecognizer;
    private Intent recognizerIntent;
    private SpeechToTextListener listener;
    private boolean isListening = false;

    public interface SpeechToTextListener {
        void onSpeechResult(String result);
        void onSpeechError(String error);
        void onSpeechReady();
        void onSpeechBeginning();
    }

    public STTManager(Context context, SpeechToTextListener listener) {
        this.context = context;
        this.listener = listener;
        initializeSpeechRecognizer();
    }

    private void initializeSpeechRecognizer() {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context);
        speechRecognizer.setRecognitionListener(this);

        recognizerIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
    }

    public void startListening() {
        if (!isListening && speechRecognizer != null) {
            speechRecognizer.startListening(recognizerIntent);
            isListening = true;
        }
    }

    public void stopListening() {
        if (isListening && speechRecognizer != null) {
            speechRecognizer.stopListening();
            isListening = false;
        }
    }

    public void destroy() {
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
            speechRecognizer = null;
            isListening = false;
        }
    }

    public boolean isListening() {
        return isListening;
    }

    // RecognitionListener implementation
    @Override
    public void onReadyForSpeech(Bundle params) {
        if (listener != null) {
            listener.onSpeechReady();
        }
    }

    @Override
    public void onBeginningOfSpeech() {
        if (listener != null) {
            listener.onSpeechBeginning();
        }
    }

    @Override
    public void onRmsChanged(float rmsdB) {
        // Volume level changed - can be used for visual feedback
    }

    @Override
    public void onBufferReceived(byte[] buffer) {
        // Audio buffer received - not needed for basic functionality
    }

    @Override
    public void onEndOfSpeech() {
        isListening = false;
    }

    @Override
    public void onError(int error) {
        isListening = false;
        String errorMessage = getErrorText(error);
        if (listener != null) {
            listener.onSpeechError(errorMessage);
        }
    }

    @Override
    public void onResults(Bundle results) {
        isListening = false;
        ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (matches != null && !matches.isEmpty()) {
            String result = matches.get(0);
            if (listener != null) {
                listener.onSpeechResult(result);
            }
        }
    }

    @Override
    public void onPartialResults(Bundle partialResults) {
        // No longer needed
    }

    @Override
    public void onEvent(int eventType, Bundle params) {
        // Additional events - not needed for basic functionality
    }

    private String getErrorText(int errorCode) {
        switch (errorCode) {
            case SpeechRecognizer.ERROR_AUDIO:
                return "Audio recording error";
            case SpeechRecognizer.ERROR_CLIENT:
                return "Client side error";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                return "Insufficient permissions";
            case SpeechRecognizer.ERROR_NETWORK:
                return "Network error";
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                return "Network timeout";
            case SpeechRecognizer.ERROR_NO_MATCH:
                return "No speech match found";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                return "Recognition service busy";
            case SpeechRecognizer.ERROR_SERVER:
                return "Server error";
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return "No speech input detected";
            default:
                return "Unknown error occurred";
        }
    }

    // Additional utility methods
    public void setLanguage(Locale locale) {
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale);
    }

    public void setMaxResults(int maxResults) {
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, maxResults);
    }

    public void setPartialResults(boolean partialResults) {
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, partialResults);
    }
}
