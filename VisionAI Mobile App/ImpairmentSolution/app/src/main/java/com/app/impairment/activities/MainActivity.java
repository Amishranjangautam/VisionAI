package com.app.impairment.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;

import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.util.UnstableApi;

import com.app.impairment.R;
import com.google.android.material.card.MaterialCardView;

public class MainActivity extends AppCompatActivity {

    private MaterialCardView cardSpeechToText, cardTextToSpeech, cardImageToAudio, cardVideoSubtitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initializeViews();
        setupClickListeners();
        applyAnimations();
    }

    private void initializeViews() {
        cardSpeechToText = findViewById(R.id.card_speech_to_text);
        cardTextToSpeech = findViewById(R.id.card_text_to_speech);
        cardImageToAudio = findViewById(R.id.card_image_to_audio);
        cardVideoSubtitle = findViewById(R.id.card_video_subtitle);
    }

    private void setupClickListeners() {
        cardSpeechToText.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SpeechToTextActivity.class));
                announceForAccessibility("Opening Speech to Text");
            }
        });

        cardTextToSpeech.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, TextToSpeechActivity.class));
                announceForAccessibility("Opening Text to Speech");
            }
        });

        cardImageToAudio.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ImageToAudioActivity.class));
                announceForAccessibility("Opening Image to Audio");
            }
        });

        cardVideoSubtitle.setOnClickListener(new View.OnClickListener() {
            @OptIn(markerClass = UnstableApi.class) @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, VideoSubtitleActivity.class));
                announceForAccessibility("Opening Video Subtitle");
            }
        });
    }

    private void applyAnimations() {
        Animation fadeIn = AnimationUtils.loadAnimation(this, R.anim.fade_in);
        cardSpeechToText.startAnimation(fadeIn);
        cardTextToSpeech.startAnimation(fadeIn);
        cardImageToAudio.startAnimation(fadeIn);
        cardVideoSubtitle.startAnimation(fadeIn);
    }

    private void announceForAccessibility(String message) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.JELLY_BEAN) {
            getWindow().getDecorView().announceForAccessibility(message);
        }
    }
}
