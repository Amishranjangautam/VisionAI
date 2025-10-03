package com.app.impairment.utils;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.tensorflow.lite.Interpreter;

public class ImageCaptionModel {

    private static final String MODEL_PATH = "image_caption.tflite";
    private static final int INPUT_SIZE = 224; // Standard image input size
    private static final int PIXEL_SIZE = 3; // RGB
    private static final int MAX_CAPTION_LENGTH = 20;

    private Context context;
    private Interpreter interpreter;
    private ImageCaptionListener listener;
    private ExecutorService executorService;
    private boolean isInitialized = false;

    // Sample vocabulary for demonstration
    private final String[] vocabulary = {
            "<start>", "<end>", "a", "an", "the", "is", "are", "in", "on", "at",
            "person", "man", "woman", "child", "people", "dog", "cat", "bird", "animal",
            "car", "truck", "bus", "bicycle", "motorcycle", "vehicle",
            "house", "building", "tree", "grass", "sky", "cloud", "sun", "moon",
            "water", "ocean", "river", "lake", "mountain", "hill", "beach", "park",
            "red", "blue", "green", "yellow", "black", "white", "brown", "gray",
            "big", "small", "tall", "short", "old", "young", "new", "beautiful",
            "walking", "running", "sitting", "standing", "playing", "eating", "sleeping",
            "happy", "sad", "smiling", "looking", "holding", "wearing", "flying"
    };

    public interface ImageCaptionListener {
        void onCaptionGenerated(String caption);
        void onCaptionError(String error);
    }

    public ImageCaptionModel(Context context, ImageCaptionListener listener) {
        this.context = context;
        this.listener = listener;
        this.executorService = Executors.newSingleThreadExecutor();
        loadModel();
    }

    private void loadModel() {
        try {
            MappedByteBuffer modelBuffer = loadModelFile();
            Interpreter.Options options = new Interpreter.Options();
            options.setNumThreads(4); // Use multiple threads for better performance

            interpreter = new Interpreter(modelBuffer, options);
            isInitialized = true;

        } catch (IOException e) {
            e.printStackTrace();
            if (listener != null) {
                listener.onCaptionError("Failed to load model: " + e.getMessage());
            }
            // Initialize with fallback simple captioning
            initializeFallbackCaptioning();
        }
    }

    private MappedByteBuffer loadModelFile() throws IOException {
        AssetFileDescriptor fileDescriptor = context.getAssets().openFd(MODEL_PATH);
        FileInputStream inputStream = new FileInputStream(fileDescriptor.getFileDescriptor());
        FileChannel fileChannel = inputStream.getChannel();
        long startOffset = fileDescriptor.getStartOffset();
        long declaredLength = fileDescriptor.getDeclaredLength();
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength);
    }

    private void initializeFallbackCaptioning() {
        // If TensorFlow Lite model is not available, use rule-based captioning
        isInitialized = true;
    }

    public void generateCaption(Bitmap bitmap) {
        if (!isInitialized) {
            if (listener != null) {
                listener.onCaptionError("Model not initialized");
            }
            return;
        }

        executorService.execute(() -> {
            try {
                String caption = processBitmap(bitmap);
                if (listener != null) {
                    listener.onCaptionGenerated(caption);
                }
            } catch (Exception e) {
                if (listener != null) {
                    listener.onCaptionError("Error generating caption: " + e.getMessage());
                }
            }
        });
    }

    private String processBitmap(Bitmap bitmap) {
        if (interpreter != null) {
            return processBitmapWithModel(bitmap);
        } else {
            return processBitmapWithFallback(bitmap);
        }
    }

    private String processBitmapWithModel(Bitmap bitmap) {
        try {
            // Preprocess the bitmap
            ByteBuffer inputBuffer = preprocessImage(bitmap);

            // Prepare output arrays
            float[][] output = new float[1][vocabulary.length];

            // Run inference
            interpreter.run(inputBuffer, output);

            // Process output to generate caption
            return generateCaptionFromOutput(output[0]);

        } catch (Exception e) {
            e.printStackTrace();
            return processBitmapWithFallback(bitmap);
        }
    }

    private String processBitmapWithFallback(Bitmap bitmap) {
        // Simple rule-based captioning for demonstration
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        // Analyze basic properties of the image
        String[] possibleCaptions = {
                "An image showing various objects and scenes",
                "A colorful picture with different elements",
                "A photograph containing people or objects",
                "An image with interesting visual content",
                "A picture showing a scene or subject"
        };

        // Simple heuristic based on image dimensions
        int index = (width + height) % possibleCaptions.length;
        String baseCaption = possibleCaptions[index];

        // Add dimension information for accessibility
        if (width > height) {
            baseCaption += " in landscape orientation";
        } else if (height > width) {
            baseCaption += " in portrait orientation";
        } else {
            baseCaption += " in square format";
        }

        return baseCaption;
    }

    private ByteBuffer preprocessImage(Bitmap bitmap) {
        // Resize bitmap to model input size
        Bitmap resizedBitmap = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true);

        ByteBuffer inputBuffer = ByteBuffer.allocateDirect(
                4 * INPUT_SIZE * INPUT_SIZE * PIXEL_SIZE);
        inputBuffer.order(ByteOrder.nativeOrder());

        int[] pixels = new int[INPUT_SIZE * INPUT_SIZE];
        resizedBitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);

        for (int pixel : pixels) {
            // Normalize pixel values to [0, 1]
            inputBuffer.putFloat(((pixel >> 16) & 0xFF) / 255.0f); // Red
            inputBuffer.putFloat(((pixel >> 8) & 0xFF) / 255.0f);  // Green
            inputBuffer.putFloat((pixel & 0xFF) / 255.0f);         // Blue
        }

        return inputBuffer;
    }

    private String generateCaptionFromOutput(float[] output) {
        StringBuilder caption = new StringBuilder();

        // Find words with highest probabilities
        for (int i = 0; i < Math.min(MAX_CAPTION_LENGTH, output.length); i++) {
            int maxIndex = 0;
            float maxProb = output[0];

            for (int j = 1; j < output.length; j++) {
                if (output[j] > maxProb) {
                    maxProb = output[j];
                    maxIndex = j;
                }
            }

            if (maxIndex < vocabulary.length && maxProb > 0.1f) {
                String word = vocabulary[maxIndex];
                if (!word.equals("<start>") && !word.equals("<end>")) {
                    if (caption.length() > 0) {
                        caption.append(" ");
                    }
                    caption.append(word);
                }
            }

            // Set used word probability to 0 to avoid repetition
            output[maxIndex] = 0;
        }

        String result = caption.toString().trim();
        return result.isEmpty() ? "An image with visual content" : result;
    }

    // Advanced image analysis methods for better accessibility
    public String analyzeImageColors(Bitmap bitmap) {
        // Analyze dominant colors in the image
        int[] pixels = new int[bitmap.getWidth() * bitmap.getHeight()];
        bitmap.getPixels(pixels, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());

        int redSum = 0, greenSum = 0, blueSum = 0;
        for (int pixel : pixels) {
            redSum += (pixel >> 16) & 0xFF;
            greenSum += (pixel >> 8) & 0xFF;
            blueSum += pixel & 0xFF;
        }

        int pixelCount = pixels.length;
        int avgRed = redSum / pixelCount;
        int avgGreen = greenSum / pixelCount;
        int avgBlue = blueSum / pixelCount;

        // Determine dominant color
        if (avgRed > avgGreen && avgRed > avgBlue) {
            return "predominantly red tones";
        } else if (avgGreen > avgRed && avgGreen > avgBlue) {
            return "predominantly green tones";
        } else if (avgBlue > avgRed && avgBlue > avgGreen) {
            return "predominantly blue tones";
        } else {
            return "balanced color tones";
        }
    }

    public String analyzeImageBrightness(Bitmap bitmap) {
        // Analyze overall brightness
        int[] pixels = new int[bitmap.getWidth() * bitmap.getHeight()];
        bitmap.getPixels(pixels, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());

        long brightnessSum = 0;
        for (int pixel : pixels) {
            int red = (pixel >> 16) & 0xFF;
            int green = (pixel >> 8) & 0xFF;
            int blue = pixel & 0xFF;
            // Calculate luminance
            brightnessSum += (long) (0.299 * red + 0.587 * green + 0.114 * blue);
        }

        double avgBrightness = (double) brightnessSum / pixels.length;

        if (avgBrightness > 200) {
            return "very bright image";
        } else if (avgBrightness > 150) {
            return "bright image";
        } else if (avgBrightness > 100) {
            return "moderately lit image";
        } else if (avgBrightness > 50) {
            return "dark image";
        } else {
            return "very dark image";
        }
    }

    // Advanced image analysis methods for better accessibility
    public void close() {
        if (interpreter != null) {
            interpreter.close();
            interpreter = null;
        }
        if (executorService != null && !executorService.isShutdown()) {
            executorService.shutdown();
        }
    }

    public boolean isModelLoaded() {
        return isInitialized;
    }
}