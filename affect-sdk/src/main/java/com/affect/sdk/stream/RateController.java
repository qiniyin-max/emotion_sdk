package com.affect.sdk.stream;

public class RateController {
    private int currentFps;
    private int currentResolution;
    private int currentJpegQuality;
    
    private final int minFps;
    private final int maxFps;
    private final int minResolution;
    private final int maxResolution;
    private final int minJpegQuality;
    private final int maxJpegQuality;
    
    private long lastUploadTime = 0;
    private long targetLatencyMs = 1000; // 目标延迟1秒

    public RateController(int minFps, int maxFps, int minResolution, int maxResolution, int minJpegQuality, int maxJpegQuality) {
        this.minFps = minFps;
        this.maxFps = maxFps;
        this.minResolution = minResolution;
        this.maxResolution = maxResolution;
        this.minJpegQuality = minJpegQuality;
        this.maxJpegQuality = maxJpegQuality;
        
        // 初始值设为中间值
        this.currentFps = (minFps + maxFps) / 2;
        this.currentResolution = (minResolution + maxResolution) / 2;
        this.currentJpegQuality = (minJpegQuality + maxJpegQuality) / 2;
    }

    public void recordUploadTime(long uploadTimeMs) {
        this.lastUploadTime = uploadTimeMs;
        
        // 根据上传时间调整参数
        if (uploadTimeMs > targetLatencyMs * 1.5) {
            // 上传太慢，降低质量
            decreaseQuality();
        } else if (uploadTimeMs < targetLatencyMs * 0.5) {
            // 上传很快，可以提高质量
            increaseQuality();
        }
    }

    private void decreaseQuality() {
        // 优先降低帧率
        if (currentFps > minFps) {
            currentFps = Math.max(minFps, currentFps - 2);
            return;
        }
        
        // 然后降低分辨率
        if (currentResolution > minResolution) {
            currentResolution = Math.max(minResolution, currentResolution - 32);
            return;
        }
        
        // 最后降低JPEG质量
        if (currentJpegQuality > minJpegQuality) {
            currentJpegQuality = Math.max(minJpegQuality, currentJpegQuality - 5);
        }
    }

    private void increaseQuality() {
        // 优先提高JPEG质量
        if (currentJpegQuality < maxJpegQuality) {
            currentJpegQuality = Math.min(maxJpegQuality, currentJpegQuality + 5);
            return;
        }
        
        // 然后提高分辨率
        if (currentResolution < maxResolution) {
            currentResolution = Math.min(maxResolution, currentResolution + 32);
            return;
        }
        
        // 最后提高帧率
        if (currentFps < maxFps) {
            currentFps = Math.min(maxFps, currentFps + 2);
        }
    }

    public void applyServerLimits(Integer maxFps, String maxResolution, Integer maxJpegQuality) {
        if (maxFps != null) {
            this.currentFps = Math.min(this.currentFps, maxFps);
        }
        
        if (maxResolution != null) {
            // 解析分辨率字符串，如 "320x320"
            String[] parts = maxResolution.split("x");
            if (parts.length == 2) {
                try {
                    int maxRes = Math.max(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
                    this.currentResolution = Math.min(this.currentResolution, maxRes);
                } catch (NumberFormatException e) {
                    // 忽略格式错误
                }
            }
        }
        
        if (maxJpegQuality != null) {
            this.currentJpegQuality = Math.min(this.currentJpegQuality, maxJpegQuality);
        }
    }

    public int getCurrentFps() {
        return currentFps;
    }

    public int getCurrentResolution() {
        return currentResolution;
    }

    public int getCurrentJpegQuality() {
        return currentJpegQuality;
    }

    public long getLastUploadTime() {
        return lastUploadTime;
    }
}