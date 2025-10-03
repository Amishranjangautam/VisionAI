package com.app.impairment.utils;

import android.graphics.Bitmap;
import android.util.Base64;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class OpenAiManager {

    private static final String OPENAI_API_KEY = "";
    private static final String OPENAI_API_URL = "https://api.openai.com/v1/chat/completions";

    // 120s timeout for large requests
    private static final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build();

    private static final String TAG = "OpenAiManager";

    public interface OpenAiListener {
        void onCaptionGenerated(String caption);
        void onCaptionError(String error);
    }

    // 👉 Main entry point
    public static void generateCaption(Bitmap bitmap, OpenAiListener listener) {
        // Step 1: Compress & convert image to Base64
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 60, baos); // compress to ~60% quality
        byte[] imageBytes = baos.toByteArray();
        String base64Image = Base64.encodeToString(imageBytes, Base64.NO_WRAP);

        // Step 2: Build the full data URI for OpenAI
        String dataUri = "data:image/jpeg;base64," + base64Image;

        // Step 3: Call OpenAI
        callOpenAiWithBase64Image(dataUri, listener);
    }

    private static void callOpenAiWithBase64Image(String base64DataUri, OpenAiListener listener) {
        try {
            JSONObject jsonBody = new JSONObject();
            jsonBody.put("model", "gpt-4o-2024-08-06");  // ✅ Vision + text model
            jsonBody.put("max_tokens", 300);

            JSONArray messages = new JSONArray();
            JSONObject userMessage = new JSONObject();
            userMessage.put("role", "user");

            JSONArray contentArray = new JSONArray();

            // Instruction text
            JSONObject textPart = new JSONObject();
            textPart.put("type", "text");
            textPart.put("text", "Describe this image in detail for a visually impaired user.");
            contentArray.put(textPart);

            // Image content (using base64 Data URI)
            JSONObject imagePart = new JSONObject();
            imagePart.put("type", "image_url");
            JSONObject imageUrlObject = new JSONObject();
            imageUrlObject.put("url", base64DataUri);
            imagePart.put("image_url", imageUrlObject);
            contentArray.put(imagePart);

            userMessage.put("content", contentArray);
            messages.put(userMessage);
            jsonBody.put("messages", messages);

            RequestBody requestBody = RequestBody.create(jsonBody.toString(), MediaType.parse("application/json"));

            Request request = new Request.Builder()
                    .url(OPENAI_API_URL)
                    .addHeader("Authorization", "Bearer " + OPENAI_API_KEY)
                    .post(requestBody)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    Log.e(TAG, "OpenAI request failed: ", e);
                    listener.onCaptionError("Network request failed: " + e.getMessage());
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    if (response.body() == null) {
                        listener.onCaptionError("API Error: Empty response body");
                        return;
                    }
                    String responseBody = response.body().string();
                    Log.d(TAG, "OpenAI Response: " + responseBody);

                    if (response.isSuccessful()) {
                        try {
                            JSONObject jsonResp = new JSONObject(responseBody);
                            String caption = jsonResp.getJSONArray("choices")
                                    .getJSONObject(0)
                                    .getJSONObject("message")
                                    .getString("content");
                            listener.onCaptionGenerated(caption);
                        } catch (JSONException e) {
                            Log.e(TAG, "OpenAI JSON parsing error: ", e);
                            listener.onCaptionError("Error parsing API response.");
                        }
                    } else {
                        Log.e(TAG, "OpenAI Error: " + response.code() + " " + responseBody);
                        listener.onCaptionError("API Error: " + response.code() + " " + response.message());
                    }
                }
            });
        } catch (JSONException e) {
            Log.e(TAG, "JSON creation error: ", e);
            listener.onCaptionError("Error creating request body.");
        }
    }
}
