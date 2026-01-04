package com.affect.sdk.media;

import android.util.Log;

public class VadProcessor {
    private static final String TAG = "VadProcessor";
    
    private final VadConfig config;
    
    public VadProcessor(VadConfig config) {
        this.config = config;
    }
    
    public boolean isSpeech(byte[] audioData) {
        if (!config.isEnabled()) {
            return true; // 如果禁用VAD，认为所有音频都是语音
        }
        
        try {
            // 简化的VAD实现：基于能量阈值
            return detectSpeechByEnergy(audioData, config.getAggressiveness());
        } catch (Exception e) {
            Log.e(TAG, "VAD processing failed", e);
            return true; // 出错时默认认为是语音
        }
    }
    
    private boolean detectSpeechByEnergy(byte[] audioData, int aggressiveness) {
        if (audioData == null || audioData.length == 0) {
            return false;
        }
        
        // 计算音频能量
        double energy = calculateEnergy(audioData);
        
        // 根据aggressiveness设置阈值
        double threshold = getEnergyThreshold(aggressiveness);
        
        return energy > threshold;
    }
    
    private double calculateEnergy(byte[] audioData) {
        double sum = 0;
        
        // 假设16位PCM音频
        for (int i = 0; i < audioData.length - 1; i += 2) {
            short sample = (short) ((audioData[i + 1] << 8) | (audioData[i] & 0xFF));
            sum += sample * sample;
        }
        
        return Math.sqrt(sum / (audioData.length / 2));
    }
    
    private double getEnergyThreshold(int aggressiveness) {
        // aggressiveness越高，阈值越高，越难检测为语音
        switch (aggressiveness) {
            case 0:
                return 100.0;  // 最不敏感
            case 1:
                return 200.0;
            case 2:
                return 300.0;
            case 3:
                return 400.0;  // 最敏感
            default:
                return 250.0;
        }
    }
}