package com.app.impairment.activities;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.app.impairment.R;
import com.app.impairment.utils.STTManager;

import java.util.ArrayList;
import java.util.Locale;

public class SpeechToTextActivity extends AppCompatActivity implements STTManager.SpeechToTextListener {

    private static final int REQUEST_RECORD_AUDIO_PERMISSION = 200;

    private TextView tvResult;
    private Button btnStartListening, btnStopListening, btnClearText, btnGoogleVoice;
    private STTManager sttManager;

    private final ActivityResultLauncher<Intent> googleVoiceLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    ArrayList<String> speechResults = result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                    if (speechResults != null && !speechResults.isEmpty()) {
                        tvResult.setText(speechResults.get(0));
                        announceForAccessibility("Recognized text: " + speechResults.get(0));
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_speech_to_text);

        initializeViews();
        setupAccessibility();
        checkPermissions();
        initializeSpeechToText();
        setupClickListeners();
    }

    private void initializeViews() {
        tvResult = findViewById(R.id.tv_result);
        btnStartListening = findViewById(R.id.btn_start_listening);
        btnStopListening = findViewById(R.id.btn_stop_listening);
        btnClearText = findViewById(R.id.btn_clear_text);
        btnGoogleVoice = findViewById(R.id.btn_google_voice);
    }

    private void setupAccessibility() {
        tvResult.setContentDescription("Speech recognition result text");
        btnStartListening.setContentDescription("Start listening for speech");
        btnStopListening.setContentDescription("Stop listening for speech");
        btnClearText.setContentDescription("Clear the recognized text");
        btnGoogleVoice.setContentDescription("Use Google Voice for speech recognition");

        tvResult.setFocusable(true);
        tvResult.setFocusableInTouchMode(true);
    }

    private void checkPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.RECORD_AUDIO},
                    REQUEST_RECORD_AUDIO_PERMISSION);
        }
    }

    private void initializeSpeechToText() {
        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            sttManager = new STTManager(this, this);
        } else {
            Toast.makeText(this, "Default speech recognition not available", Toast.LENGTH_SHORT).show();
            btnStartListening.setEnabled(false);
            btnStopListening.setEnabled(false);
        }
    }

    private void setupClickListeners() {
        btnStartListening.setOnClickListener(v -> {
            if (sttManager != null) {
                sttManager.startListening();
                btnStartListening.setEnabled(false);
                btnStopListening.setEnabled(true);
                tvResult.setText("Listening...");
                announceForAccessibility("Started listening for speech");
            }
        });

        btnStopListening.setOnClickListener(v -> {
            if (sttManager != null) {
                sttManager.stopListening();
                btnStartListening.setEnabled(true);
                btnStopListening.setEnabled(false);
                announceForAccessibility("Stopped listening");
            }
        });

        btnClearText.setOnClickListener(v -> {
            tvResult.setText("");
            announceForAccessibility("Text cleared");
        });

        btnGoogleVoice.setOnClickListener(v -> {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak now...");

            try {
                googleVoiceLauncher.launch(intent);
                announceForAccessibility("Opening Google Voice Recognizer");
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, "Google Voice Recognizer not available", Toast.LENGTH_SHORT).show();
                announceForAccessibility("Google Voice Recognizer is not available on this device.");
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_RECORD_AUDIO_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                initializeSpeechToText();
            } else {
                Toast.makeText(this, "Audio permission denied", Toast.LENGTH_SHORT).show();
                tvResult.setText("Audio permission is required for speech recognition.");
            }
        }
    }

    @Override
    public void onSpeechResult(String result) {
        tvResult.setText(result);
        btnStartListening.setEnabled(true);
        btnStopListening.setEnabled(false);
        announceForAccessibility("Speech recognized: " + result);
    }

    @Override
    public void onSpeechError(String error) {
        if (!error.equals("No speech match found")) { // Avoid showing toast for common "no match" errors
            tvResult.setText("Error: " + error);
        }
        btnStartListening.setEnabled(true);
        btnStopListening.setEnabled(false);
        announceForAccessibility("Speech recognition error: " + error);
    }

    @Override
    public void onSpeechReady() {
        // Ready to listen
    }

    @Override
    public void onSpeechBeginning() {
        tvResult.setText("Listening... Speak now!");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (sttManager != null) {
            sttManager.destroy();
        }
    }

    private void announceForAccessibility(String message) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.JELLY_BEAN) {
            getWindow().getDecorView().announceForAccessibility(message);
        }
    }
}
