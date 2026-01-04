package com.affect.sdk.media;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.util.Log;
import com.affect.sdk.contracts.Encoder;
import com.affect.sdk.core.Config;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public class AudioPipeline implements MediaPipeline<Void, File> {
    private static final String TAG = "AudioPipeline";
    
    private final Config.AudioConfig audioConfig;
    private final Encoder encoder;
    private final long durationMs;
    private AudioRecord audioRecord;
    private boolean isRecording = false;
    private File outputFile;

    public AudioPipeline(Config config, Encoder encoder, long durationMs) {
        this.audioConfig = config.getAudioConfig();
        this.encoder = encoder;
        this.durationMs = durationMs;
    }

    @Override
    public File process(Void input) throws Exception {
        try {
            setupAudioRecord();
            outputFile = createTempFile();
            startRecording();
            
            // 录制指定时长
            Thread.sleep(durationMs);
            
            stopRecording();
            
            Log.d(TAG, "Audio recording completed: " + outputFile.getAbsolutePath() + 
                      ", size: " + outputFile.length() + " bytes");
            
            return outputFile;
            
        } catch (Exception e) {
            Log.e(TAG, "Audio recording failed", e);
            throw new Exception("Audio recording failed", e);
        } finally {
            cleanup();
        }
    }

    private void setupAudioRecord() {
        int sampleRate = audioConfig.getSampleRate();
        int channelConfig = AudioFormat.CHANNEL_IN_MONO;
        int audioFormat = AudioFormat.ENCODING_PCM_16BIT;
        
        int bufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat);
        
        audioRecord = new AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            channelConfig,
            audioFormat,
            bufferSize * 2
        );
        
        if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
            throw new RuntimeException("AudioRecord initialization failed");
        }
    }

    private File createTempFile() throws IOException {
        File tempDir = new File(System.getProperty("java.io.tmpdir"));
        String extension = getFileExtension();
        return File.createTempFile("audio_", extension, tempDir);
    }

    private String getFileExtension() {
        switch (encoder) {
            case PCM:
                return ".pcm";
            case OPUS:
                return ".opus";
            case AAC:
                return ".aac";
            default:
                return ".raw";
        }
    }

    private void startRecording() {
        isRecording = true;
        audioRecord.startRecording();
        
        // 开始录音线程
        new Thread(() -> {
            List<byte[]> audioChunks = new ArrayList<>();
            byte[] buffer = new byte[audioConfig.getChunkMs() * audioConfig.getSampleRate() * 2 / 1000];
            
            while (isRecording) {
                int read = audioRecord.read(buffer, 0, buffer.length);
                if (read > 0) {
                    byte[] chunk = new byte[read];
                    System.arraycopy(buffer, 0, chunk, 0, read);
                    audioChunks.add(chunk);
                }
            }
            
            // 保存音频数据
            saveAudioData(audioChunks);
        }).start();
    }

    private void stopRecording() {
        isRecording = false;
        if (audioRecord != null) {
            audioRecord.stop();
        }
    }

    private void saveAudioData(List<byte[]> audioChunks) {
        try (FileOutputStream fos = new FileOutputStream(outputFile)) {
            for (byte[] chunk : audioChunks) {
                fos.write(chunk);
            }
            
            // 如果需要编码，在这里处理
            if (encoder == Encoder.OPUS) {
                encodeToOpus(outputFile);
            }
            
        } catch (IOException e) {
            Log.e(TAG, "Failed to save audio data", e);
        }
    }

    private void encodeToOpus(File pcmFile) {
        // Opus编码实现（简化版，实际需要引入Opus库）
        Log.d(TAG, "Encoding to Opus format (placeholder)");
        // 这里应该调用Opus编码库
    }

    private void cleanup() {
        if (audioRecord != null) {
            audioRecord.release();
            audioRecord = null;
        }
    }

    public File getOutputFile() {
        return outputFile;
    }
}