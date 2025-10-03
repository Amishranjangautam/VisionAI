package com.app.impairment.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import com.app.impairment.R;
import com.app.impairment.utils.STTManager;
import com.app.impairment.utils.VideoAudioExtractor;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

@UnstableApi
public class VideoSubtitleActivity extends AppCompatActivity implements Player.Listener, STTManager.SpeechToTextListener {

    private static final int REQUEST_STORAGE_PERMISSION = 101;
    private static final int REQUEST_VIDEO_PICK = 301;

    private PlayerView playerView;
    private Button btnSelectVideo, btnToggleSubtitles;
    private ProgressBar progressBar;

    private ExoPlayer exoPlayer;
    private VideoAudioExtractor audioExtractor;
    private STTManager sttManager;
    private boolean subtitlesEnabled = true;
    private Uri currentVideoUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video_subtitle);

        initializeViews();
        setupAccessibility();
        checkPermissions();
        initializePlayer();
        setupClickListeners();
    }

    private void initializeViews() {
        playerView = findViewById(R.id.player_view);
        btnSelectVideo = findViewById(R.id.btn_select_video);
        btnToggleSubtitles = findViewById(R.id.btn_toggle_subtitles);
        progressBar = findViewById(R.id.progress_bar);
    }

    private void setupAccessibility() {
        btnSelectVideo.setContentDescription("Select a video to play with subtitles");
        btnToggleSubtitles.setContentDescription("Toggle subtitles on or off");
        playerView.setContentDescription("Video player");
    }

    private void checkPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},
                    REQUEST_STORAGE_PERMISSION);
        }
    }

    private void initializePlayer() {
        exoPlayer = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(exoPlayer);
        exoPlayer.addListener(this);

        playerView.setUseController(true);
        playerView.setControllerShowTimeoutMs(0);

        audioExtractor = new VideoAudioExtractor(this);
        sttManager = new STTManager(this, this);
    }

    private void setupClickListeners() {
        btnSelectVideo.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(VideoSubtitleActivity.this,
                    Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
                selectVideo();
            } else {
                Toast.makeText(VideoSubtitleActivity.this,
                        "Storage permission is required to select a video.", Toast.LENGTH_SHORT).show();
            }
        });

        btnToggleSubtitles.setOnClickListener(v -> toggleSubtitles());
    }

    private void selectVideo() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Video.Media.EXTERNAL_CONTENT_URI);
        intent.setType("video/*");
        startActivityForResult(intent, REQUEST_VIDEO_PICK);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_VIDEO_PICK && resultCode == RESULT_OK && data != null) {
            currentVideoUri = data.getData();
            if (currentVideoUri != null) {
                loadVideo(currentVideoUri);
            }
        }
    }

    private void loadVideo(Uri videoUri) {
        progressBar.setVisibility(View.VISIBLE);
        btnSelectVideo.setEnabled(false);

        try {
            MediaItem mediaItem = MediaItem.fromUri(videoUri);
            exoPlayer.setMediaItem(mediaItem);
            exoPlayer.prepare();
            exoPlayer.setPlayWhenReady(true);

            announceForAccessibility("Video loaded. Generating subtitles...");
            generateSubtitlesForVideo(videoUri);

        } catch (Exception e) {
            progressBar.setVisibility(View.GONE);
            btnSelectVideo.setEnabled(true);
            Toast.makeText(this, "Error loading video: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void generateSubtitlesForVideo(Uri videoUri) {
        audioExtractor.extractAudio(videoUri, new VideoAudioExtractor.AudioExtractionCallback() {
            @Override
            public void onAudioExtracted(String audioPath) {
                // This is a workaround
                runOnUiThread(() -> {
                    sttManager.startListening();
                    Toast.makeText(VideoSubtitleActivity.this, "Generating subtitles...", Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onExtractionError(String error) {
                progressBar.setVisibility(View.GONE);
                btnSelectVideo.setEnabled(true);
                Toast.makeText(VideoSubtitleActivity.this, "Failed to generate subtitles: " + error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void toggleSubtitles() {
        subtitlesEnabled = !subtitlesEnabled;
        if (subtitlesEnabled) {
            btnToggleSubtitles.setText(R.string.hide_subtitles);
            playerView.getSubtitleView().setVisibility(View.VISIBLE);
            announceForAccessibility("Subtitles are now visible.");
        } else {
            btnToggleSubtitles.setText(R.string.show_subtitles);
            playerView.getSubtitleView().setVisibility(View.GONE);
            announceForAccessibility("Subtitles are now hidden.");
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_STORAGE_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Storage permission granted.", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Storage permission is required to access videos.", Toast.LENGTH_LONG).show();
                btnSelectVideo.setEnabled(false);
            }
        }
    }

    @Override
    public void onPlaybackStateChanged(int playbackState) {
        if (playbackState == Player.STATE_BUFFERING) {
            progressBar.setVisibility(View.VISIBLE);
        } else {
            progressBar.setVisibility(View.GONE);
            if(playbackState == Player.STATE_READY){
                btnSelectVideo.setEnabled(true);
                btnToggleSubtitles.setEnabled(true);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (exoPlayer != null) {
            exoPlayer.release();
        }
        audioExtractor.cleanup();
        sttManager.destroy();
    }

    private void announceForAccessibility(String message) {
        playerView.announceForAccessibility(message);
    }

    @Override
    public void onSpeechResult(String result) {
        String srtContent = "1\n00:00:00,000 --> 00:01:00,000\n" + result;
        File srtFile = new File(getCacheDir(), "subtitles.srt");
        try (FileOutputStream stream = new FileOutputStream(srtFile)) {
            stream.write(srtContent.getBytes());
        } catch (IOException e) {
            e.printStackTrace();
        }

        MediaItem.SubtitleConfiguration subtitle = new MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(srtFile))
                .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                .setLanguage("en")
                .build();

        MediaItem mediaItem = MediaItem.fromUri(currentVideoUri)
                .buildUpon()
                .setSubtitleConfigurations(java.util.Collections.singletonList(subtitle))
                .build();

        exoPlayer.setMediaItem(mediaItem, false);

        Toast.makeText(this, "Subtitles generated successfully.", Toast.LENGTH_SHORT).show();

    }

    @Override
    public void onSpeechError(String error) {
        Toast.makeText(this, "STT Error: " + error, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onSpeechReady() {}

    @Override
    public void onSpeechBeginning() {}
}
