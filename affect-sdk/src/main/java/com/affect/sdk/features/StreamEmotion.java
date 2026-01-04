package com.affect.sdk.features;

import com.affect.sdk.core.AffectSDK;
import com.affect.sdk.contracts.*;
import com.affect.sdk.media.VadConfig;
import com.affect.sdk.stream.SessionManager;
import com.affect.sdk.stream.SessionManager.AudioStreamSession;
import com.affect.sdk.stream.SessionManager.VideoStreamSession;
import com.affect.sdk.stream.SessionEventListener;
import android.util.Size;
import java.util.function.Consumer;

public class StreamEmotion {
    
    /**
     * 创建音频流式会话
     */
    public static AudioStreamSession createAudioStream(AffectSDK sdk, int sampleRate, int chunkMs, VadConfig vadConfig) {
        return sdk.getSessionManager().createAudioStreamSession(sampleRate, chunkMs, vadConfig);
    }
    
    /**
     * 创建视频流式会话
     */
    public static VideoStreamSession createVideoStream(AffectSDK sdk, int targetFps, Size minResolution, 
                                                       int jpegQualityMin, int jpegQualityMax) {
        return sdk.getSessionManager().createVideoStreamSession(targetFps, minResolution, jpegQualityMin, jpegQualityMax);
    }
    
    /**
     * 启动音频流式识别
     */
    public static void startAudioStream(AffectSDK sdk, int sampleRate, Consumer<StreamEmotionResult> onResult) {
        startAudioStream(sdk, sampleRate, 1000, new VadConfig(true, 2), onResult);
    }
    
    /**
     * 启动音频流式识别（带VAD配置）
     */
    public static void startAudioStream(AffectSDK sdk, int sampleRate, int chunkMs, VadConfig vadConfig, 
                                      Consumer<StreamEmotionResult> onResult) {
        AudioStreamSession session = createAudioStream(sdk, sampleRate, chunkMs, vadConfig);
        session.start(onResult);
    }
    
    /**
     * 启动视频流式识别
     */
    public static void startVideoStream(AffectSDK sdk, int targetFps, Size minResolution, 
                                      Consumer<StreamEmotionResult> onResult) {
        startVideoStream(sdk, targetFps, minResolution, 45, 80, onResult);
    }
    
    /**
     * 启动视频流式识别（完整参数）
     */
    public static void startVideoStream(AffectSDK sdk, int targetFps, Size minResolution, 
                                      int jpegQualityMin, int jpegQualityMax, Consumer<StreamEmotionResult> onResult) {
        VideoStreamSession session = createVideoStream(sdk, targetFps, minResolution, jpegQualityMin, jpegQualityMax);
        session.start(onResult);
    }
}