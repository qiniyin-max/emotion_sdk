package com.affect.sdk.core;

import android.util.Size;
import com.affect.sdk.contracts.ImageCompressLevel;
import java.util.HashMap;
import java.util.Map;

public class Config {
    private final String baseUrl;
    private final long httpTimeoutMs;
    private final long wsHeartbeatMs;
    private final RetryPolicy retryPolicy;
    private final Map<ImageCompressLevel, ImageLevelConfig> imageLevels;
    private final AudioConfig audioConfig;
    private final VideoConfig videoConfig;

    public Config(String baseUrl, long httpTimeoutMs, long wsHeartbeatMs, RetryPolicy retryPolicy) {
        this.baseUrl = baseUrl;
        this.httpTimeoutMs = httpTimeoutMs;
        this.wsHeartbeatMs = wsHeartbeatMs;
        this.retryPolicy = retryPolicy;
        this.imageLevels = createDefaultImageLevels();
        this.audioConfig = createDefaultAudioConfig();
        this.videoConfig = createDefaultVideoConfig();
    }

    private Map<ImageCompressLevel, ImageLevelConfig> createDefaultImageLevels() {
        Map<ImageCompressLevel, ImageLevelConfig> levels = new HashMap<>();
        levels.put(ImageCompressLevel.L0_224, new ImageLevelConfig(new Size(224, 224), 60));
        levels.put(ImageCompressLevel.L1_256, new ImageLevelConfig(new Size(256, 256), 70));
        levels.put(ImageCompressLevel.L2_320, new ImageLevelConfig(new Size(320, 320), 75));
        levels.put(ImageCompressLevel.L3_480, new ImageLevelConfig(new Size(480, 480), 80));
        return levels;
    }

    private AudioConfig createDefaultAudioConfig() {
        return new AudioConfig(16000, 1000, true);
    }

    private VideoConfig createDefaultVideoConfig() {
        return new VideoConfig(15, new Size(224, 224), 45, 80);
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public long getHttpTimeoutMs() {
        return httpTimeoutMs;
    }

    public long getWsHeartbeatMs() {
        return wsHeartbeatMs;
    }

    public RetryPolicy getRetryPolicy() {
        return retryPolicy;
    }

    public Map<ImageCompressLevel, ImageLevelConfig> getImageLevels() {
        return imageLevels;
    }

    public AudioConfig getAudioConfig() {
        return audioConfig;
    }

    public VideoConfig getVideoConfig() {
        return videoConfig;
    }

    public static class ImageLevelConfig {
        private final Size size;
        private final int jpegQuality;

        public ImageLevelConfig(Size size, int jpegQuality) {
            this.size = size;
            this.jpegQuality = jpegQuality;
        }

        public Size getSize() {
            return size;
        }

        public int getJpegQuality() {
            return jpegQuality;
        }
    }

    public static class AudioConfig {
        private final int sampleRate;
        private final int chunkMs;
        private final boolean useOpus;

        public AudioConfig(int sampleRate, int chunkMs, boolean useOpus) {
            this.sampleRate = sampleRate;
            this.chunkMs = chunkMs;
            this.useOpus = useOpus;
        }

        public int getSampleRate() {
            return sampleRate;
        }

        public int getChunkMs() {
            return chunkMs;
        }

        public boolean isUseOpus() {
            return useOpus;
        }
    }

    public static class VideoConfig {
        private final int targetFps;
        private final Size minResolution;
        private final int jpegQualityMin;
        private final int jpegQualityMax;

        public VideoConfig(int targetFps, Size minResolution, int jpegQualityMin, int jpegQualityMax) {
            this.targetFps = targetFps;
            this.minResolution = minResolution;
            this.jpegQualityMin = jpegQualityMin;
            this.jpegQualityMax = jpegQualityMax;
        }

        public int getTargetFps() {
            return targetFps;
        }

        public Size getMinResolution() {
            return minResolution;
        }

        public int getJpegQualityMin() {
            return jpegQualityMin;
        }

        public int getJpegQualityMax() {
            return jpegQualityMax;
        }
    }
}