package com.app.impairment.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.app.impairment.R;
import com.app.impairment.utils.TTSManager;

public class TextToSpeechActivity extends AppCompatActivity implements TTSManager.TextToSpeechListener {

    private EditText etInputText;
    private Button btnSpeak, btnPause, btnStop;
    private SeekBar seekBarRate, seekBarPitch;
    private TextView tvRateValue, tvPitchValue;
    private TTSManager ttsManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_text_to_speech);

        initializeViews();
        setupAccessibility();
        initializeTextToSpeech();
        setupClickListeners();
        setupSeekBars();
    }

    private void initializeViews() {
        etInputText = findViewById(R.id.et_input_text);
        btnSpeak = findViewById(R.id.btn_speak);
        btnPause = findViewById(R.id.btn_pause);
        btnStop = findViewById(R.id.btn_stop);
        seekBarRate = findViewById(R.id.seekbar_rate);
        seekBarPitch = findViewById(R.id.seekbar_pitch);
        tvRateValue = findViewById(R.id.tv_rate_value);
        tvPitchValue = findViewById(R.id.tv_pitch_value);
    }

    private void setupAccessibility() {
        etInputText.setContentDescription("Enter text to be spoken");
        btnSpeak.setContentDescription("Speak the entered text");
        btnPause.setContentDescription("Pause speech");
        btnStop.setContentDescription("Stop speech");
        seekBarRate.setContentDescription("Speech rate control");
        seekBarPitch.setContentDescription("Speech pitch control");

        // Set hint text for better accessibility
        etInputText.setHint("Enter text here to convert to speech");
    }

    private void initializeTextToSpeech() {
        ttsManager = new TTSManager(this, this);
    }

    private void setupClickListeners() {
        btnSpeak.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = etInputText.getText().toString().trim();
                if (!text.isEmpty()) {
                    ttsManager.speak(text);
                    announceForAccessibility("Speaking text");
                } else {
                    Toast.makeText(TextToSpeechActivity.this,
                            "Please enter text to speak", Toast.LENGTH_SHORT).show();
                    etInputText.requestFocus();
                }
            }
        });

        btnPause.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ttsManager.pause();
                announceForAccessibility("Speech paused");
            }
        });

        btnStop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ttsManager.stop();
                announceForAccessibility("Speech stopped");
            }
        });
    }

    private void setupSeekBars() {
        // Speech Rate SeekBar (0.1x to 2.0x)
        seekBarRate.setMax(19);
        seekBarRate.setProgress(10);
        updateRateValue(1.0f);

        seekBarRate.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float rate = 0.1f + (progress * 0.1f);
                updateRateValue(rate);
                if (ttsManager != null) {
                    ttsManager.setSpeechRate(rate);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                float rate = 0.1f + (seekBar.getProgress() * 0.1f);
                announceForAccessibility("Speech rate set to " + String.format("%.1f", rate));
            }
        });

        // Speech Pitch SeekBar (0.5x to 2.0x)
        seekBarPitch.setMax(15);
        seekBarPitch.setProgress(5);
        updatePitchValue(1.0f);

        seekBarPitch.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float pitch = 0.5f + (progress * 0.1f);
                updatePitchValue(pitch);
                if (ttsManager != null) {
                    ttsManager.setPitch(pitch);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                float pitch = 0.5f + (seekBar.getProgress() * 0.1f);
                announceForAccessibility("Speech pitch set to " + String.format("%.1f", pitch));
            }
        });
    }

    private void updateRateValue(float rate) {
        tvRateValue.setText(String.format("%.1fx", rate));
    }

    private void updatePitchValue(float pitch) {
        tvPitchValue.setText(String.format("%.1fx", pitch));
    }

    // TTSManager.TextToSpeechListener implementation
    @Override
    public void onTTSInitialized(boolean success) {
        runOnUiThread(() -> {
            if (!success) {
                Toast.makeText(this, "Text-to-Speech initialization failed", Toast.LENGTH_SHORT).show();
                btnSpeak.setEnabled(false);
            } else {
                btnSpeak.setEnabled(true);
                ttsManager.setSpeechRate(1.0f);
                ttsManager.setPitch(1.0f);
            }
        });
    }

    @Override
    public void onSpeechStart() {
        runOnUiThread(() -> {
            btnSpeak.setEnabled(false);
            btnPause.setEnabled(true);
            btnStop.setEnabled(true);
        });
    }

    @Override
    public void onSpeechComplete() {
        runOnUiThread(() -> {
            btnSpeak.setEnabled(true);
            btnPause.setEnabled(false);
            btnStop.setEnabled(false);
        });
    }

    @Override
    public void onSpeechError(String error) {
        runOnUiThread(() -> {
            Toast.makeText(this, "Speech error: " + error, Toast.LENGTH_SHORT).show();
            btnSpeak.setEnabled(true);
            btnPause.setEnabled(false);
            btnStop.setEnabled(false);
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (ttsManager != null) {
            ttsManager.shutdown();
        }
    }

    private void announceForAccessibility(String message) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.JELLY_BEAN) {
            etInputText.announceForAccessibility(message);
        }
    }
}
