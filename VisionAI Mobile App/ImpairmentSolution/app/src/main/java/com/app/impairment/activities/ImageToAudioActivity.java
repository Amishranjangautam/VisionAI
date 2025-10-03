package com.app.impairment.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import androidx.appcompat.app.AlertDialog;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.app.impairment.R;
import com.app.impairment.utils.OpenAiManager;
import com.app.impairment.utils.TTSManager;

import java.io.IOException;
import java.io.InputStream;

public class ImageToAudioActivity extends AppCompatActivity implements
        OpenAiManager.OpenAiListener, TTSManager.TextToSpeechListener {

    private static final int REQUEST_CAMERA_PERMISSION = 100;
    private static final int REQUEST_STORAGE_PERMISSION = 101;
    private static final int REQUEST_IMAGE_CAPTURE = 200;
    private static final int REQUEST_IMAGE_PICK = 201;

    private ImageView ivSelectedImage;
    private TextView tvCaption;
    private Button btnCamera, btnGallery, btnSpeakCaption, btnPauseCaption, btnStopCaption;
    private ProgressBar progressBar;

    private TTSManager ttsManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_image_to_audio);

        initializeViews();
        setupAccessibility();
        initializeModels();
        setupClickListeners();
    }

    private void initializeViews() {
        ivSelectedImage = findViewById(R.id.iv_selected_image);
        tvCaption = findViewById(R.id.tv_caption);
        btnCamera = findViewById(R.id.btn_camera);
        btnGallery = findViewById(R.id.btn_gallery);
        btnSpeakCaption = findViewById(R.id.btn_speak_caption);
        btnPauseCaption = findViewById(R.id.btn_pause_caption);
        btnStopCaption = findViewById(R.id.btn_stop_caption);
        progressBar = findViewById(R.id.progress_bar);
    }

    private void setupAccessibility() {
        ivSelectedImage.setContentDescription("Selected image for captioning");
        tvCaption.setContentDescription("Generated image caption");
        btnCamera.setContentDescription("Take photo with camera");
        btnGallery.setContentDescription("Select image from gallery");
        btnSpeakCaption.setContentDescription("Speak the image caption aloud");
        btnPauseCaption.setContentDescription("Pause the speech");
        btnStopCaption.setContentDescription("Stop the speech");

        tvCaption.setFocusable(true);
        tvCaption.setFocusableInTouchMode(true);
    }

    private void initializeModels() {
        ttsManager = new TTSManager(this, this);
    }

    private void setupClickListeners() {
        btnCamera.setOnClickListener(v -> handleCameraPermission());
        btnGallery.setOnClickListener(v -> handleStoragePermission());

        btnSpeakCaption.setOnClickListener(v -> {
            String caption = tvCaption.getText().toString();
            if (caption.isEmpty() || caption.equals(getString(R.string.caption_placeholder))) {
                Toast.makeText(ImageToAudioActivity.this, "No caption available to speak", Toast.LENGTH_SHORT).show();
            } else {
                ttsManager.speak(caption);
            }
        });

        btnPauseCaption.setOnClickListener(v -> ttsManager.pause());
        btnStopCaption.setOnClickListener(v -> ttsManager.stop());
    }

    private void handleCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA_PERMISSION);
        } else {
            openCamera();
        }
    }

    private void handleStoragePermission() {
        String permission = getStoragePermission();
        if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
            if (ActivityCompat.shouldShowRequestPermissionRationale(this, permission)) {
                new AlertDialog.Builder(this)
                    .setTitle("Permission Needed")
                    .setMessage("This permission is needed to access your gallery and select an image.")
                    .setPositiveButton("OK", (dialog, which) -> ActivityCompat.requestPermissions(this, new String[]{permission}, REQUEST_STORAGE_PERMISSION))
                    .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                    .create().show();
            } else {
                ActivityCompat.requestPermissions(this, new String[]{permission}, REQUEST_STORAGE_PERMISSION);
            }
        } else {
            openGallery();
        }
    }

    private String getStoragePermission() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    private void openCamera() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        startActivityForResult(intent, REQUEST_IMAGE_CAPTURE);
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        startActivityForResult(intent, REQUEST_IMAGE_PICK);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;

        Bitmap bitmap = null;
        try {
            if (requestCode == REQUEST_IMAGE_CAPTURE) {
                Bundle extras = data.getExtras();
                if (extras != null) bitmap = (Bitmap) extras.get("data");
            } else if (requestCode == REQUEST_IMAGE_PICK) {
                Uri imageUri = data.getData();
                if (imageUri != null) {
                    try (InputStream inputStream = getContentResolver().openInputStream(imageUri)) {
                        bitmap = BitmapFactory.decodeStream(inputStream);
                    }
                }
            }
            if (bitmap != null) processImage(bitmap);
        } catch (IOException e) {
            Toast.makeText(this, "Error loading image", Toast.LENGTH_SHORT).show();
        }
    }

    private void processImage(Bitmap bitmap) {
        ivSelectedImage.setImageBitmap(bitmap);
        tvCaption.setText("Generating caption...");
        progressBar.setVisibility(View.VISIBLE);
        btnSpeakCaption.setEnabled(false);
        btnPauseCaption.setEnabled(false);
        btnStopCaption.setEnabled(false);
        OpenAiManager.generateCaption(bitmap, this);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (requestCode == REQUEST_CAMERA_PERMISSION) openCamera();
            else if (requestCode == REQUEST_STORAGE_PERMISSION) openGallery();
        } else {
            if (requestCode == REQUEST_STORAGE_PERMISSION && !ActivityCompat.shouldShowRequestPermissionRationale(this, getStoragePermission())) {
                new AlertDialog.Builder(this)
                    .setTitle("Permission Denied")
                    .setMessage("You have permanently denied storage permission. Please enable it in app settings to select images.")
                    .setPositiveButton("Go to Settings", (dialog, which) -> {
                        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                        Uri uri = Uri.fromParts("package", getPackageName(), null);
                        intent.setData(uri);
                        startActivity(intent);
                    })
                    .setNegativeButton("Cancel", null)
                    .create().show();
            } else {
                String permissionType = requestCode == REQUEST_CAMERA_PERMISSION ? "Camera" : "Storage";
                Toast.makeText(this, permissionType + " permission is required.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public void onCaptionGenerated(String caption) {
        runOnUiThread(() -> {
            tvCaption.setText(caption);
            progressBar.setVisibility(View.GONE);
            btnSpeakCaption.setEnabled(true);
            announceForAccessibility("Caption generated: " + caption);
        });
    }

    @Override
    public void onCaptionError(String error) {
        runOnUiThread(() -> {
            tvCaption.setText("Error: " + error);
            progressBar.setVisibility(View.GONE);
            btnSpeakCaption.setEnabled(false);
            announceForAccessibility("Error generating caption: " + error);
        });
    }

    @Override
    public void onTTSInitialized(boolean success) {
        runOnUiThread(() -> {
            btnSpeakCaption.setEnabled(success);
            btnPauseCaption.setEnabled(false);
            btnStopCaption.setEnabled(false);
        });
    }

    @Override
    public void onSpeechStart() {
        runOnUiThread(() -> {
            btnSpeakCaption.setEnabled(false);
            btnPauseCaption.setEnabled(true);
            btnStopCaption.setEnabled(true);
        });
    }

    @Override
    public void onSpeechComplete() {
        runOnUiThread(() -> {
            btnSpeakCaption.setEnabled(true);
            btnPauseCaption.setEnabled(false);
            btnStopCaption.setEnabled(false);
        });
    }

    @Override
    public void onSpeechError(String error) {
        runOnUiThread(() -> {
            Toast.makeText(this, "TTS Error: " + error, Toast.LENGTH_SHORT).show();
            btnSpeakCaption.setEnabled(true);
            btnPauseCaption.setEnabled(false);
            btnStopCaption.setEnabled(false);
        });
    }

    private void announceForAccessibility(String message) {
        getWindow().getDecorView().announceForAccessibility(message);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (ttsManager != null) ttsManager.shutdown();
    }
}
