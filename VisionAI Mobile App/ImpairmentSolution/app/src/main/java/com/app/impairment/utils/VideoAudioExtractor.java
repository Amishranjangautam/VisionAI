package com.app.impairment.utils;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;

import com.app.impairment.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class VideoAudioExtractor {

    private final Context context;
    private final ExecutorService executorService;
    private final Handler mainHandler;

    public interface AudioExtractionCallback {
        void onAudioExtracted(String audioPath);
        void onExtractionError(String error);
    }

    public VideoAudioExtractor(Context context) {
        this.context = context;
        this.executorService = Executors.newSingleThreadExecutor();
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public void extractAudio(Uri videoUri, AudioExtractionCallback callback) {
        executorService.execute(() -> {
            try {
                File outputFile = new File(context.getCacheDir(), "extracted_audio.mp4");
                if (outputFile.exists()) {
                    outputFile.delete();
                }

                MediaExtractor extractor = new MediaExtractor();
                extractor.setDataSource(context, videoUri, null);

                int audioTrackIndex = -1;
                for (int i = 0; i < extractor.getTrackCount(); i++) {
                    MediaFormat format = extractor.getTrackFormat(i);
                    String mime = format.getString(MediaFormat.KEY_MIME);
                    if (mime != null && mime.startsWith("audio/")) {
                        audioTrackIndex = i;
                        break;
                    }
                }

                if (audioTrackIndex == -1) {
                    mainHandler.post(() -> callback.onExtractionError("No audio track found"));
                    return;
                }

                extractor.selectTrack(audioTrackIndex);
                MediaFormat audioFormat = extractor.getTrackFormat(audioTrackIndex);

                MediaMuxer muxer = new MediaMuxer(outputFile.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
                int muxerTrackIndex = muxer.addTrack(audioFormat);
                muxer.start();

                ByteBuffer buffer = ByteBuffer.allocate(1024 * 1024);
                MediaCodec.BufferInfo bufferInfo = new MediaCodec.BufferInfo();

                while (true) {
                    int sampleSize = extractor.readSampleData(buffer, 0);
                    if (sampleSize < 0) {
                        break;
                    }
                    bufferInfo.offset = 0;
                    bufferInfo.size = sampleSize;
                    bufferInfo.presentationTimeUs = extractor.getSampleTime();
                    bufferInfo.flags = extractor.getSampleFlags();
                    muxer.writeSampleData(muxerTrackIndex, buffer, bufferInfo);
                    extractor.advance();
                }

                muxer.stop();
                muxer.release();
                extractor.release();

                mainHandler.post(() -> callback.onAudioExtracted(outputFile.getAbsolutePath()));

            } catch (IOException e) {
                mainHandler.post(() -> callback.onExtractionError("Failed to extract audio: " + e.getMessage()));
            }
        });
    }

    public void cleanup() {
        if (!executorService.isShutdown()) {
            executorService.shutdown();
        }
    }
}
