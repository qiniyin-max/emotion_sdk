package com.affect.sdk.features;

import android.util.Log;
import com.affect.sdk.core.AffectSDK;
import com.affect.sdk.contracts.*;
import com.affect.sdk.media.AudioPipeline;
import com.affect.sdk.core.Error;

import java.io.File;

// AudioEmotionLocal 与本类位于同一包 com.affect.sdk.features 下，无需额外导入

public class AudioEmotion {
    private static final String TAG = "AudioEmotion";
    // private static final String API_PATH = "/api/v1/emotion/audio"; // 💥 移除：由 AudioEmotionLocal 处理 API 路径
    private static final int MIN_DURATION_MS = 1000; // 最小录音时长1秒
    private static final int MAX_DURATION_MS = 30000; // 最大录音时长30秒

    /**
     * 录制音频并调用 AudioEmotionLocal 的逻辑进行上传和情感分析
     */
    public static Result<EmotionResult, AffectError> recordAndAnalyze(AffectSDK sdk, long durationMs,
                                                                      int sampleRate, Encoder encoder) {
        // 参数验证
        if (durationMs < MIN_DURATION_MS || durationMs > MAX_DURATION_MS) {
            AffectError error = new AffectError(Error.INVALID_PARAMETER,
                    "Duration must be between " + MIN_DURATION_MS + " and " + MAX_DURATION_MS + " ms");
            return Result.error(error);
        }

        try {
            Log.d(TAG, "Recording audio for " + durationMs + "ms, sampleRate=" + sampleRate + ", encoder=" + encoder);

            // 1. 录音
            AudioPipeline pipeline = new AudioPipeline(sdk.getConfig(), encoder, durationMs);
            File audioFile = pipeline.process(null);

            if (audioFile == null || !audioFile.exists()) {
                AffectError error = new AffectError(Error.ENCODING_ERROR, "Failed to record audio");
                return Result.error(error);
            }

            // 2. 关键修改：直接调用 AudioEmotionLocal 的分析逻辑进行上传和解析
            //    所有网络请求细节和 JSON 解析都由 AudioEmotionLocal 处理
            Result<EmotionResult, AffectError> result = AudioEmotionLocal.analyze(sdk, audioFile);

            // 3. 清理临时文件
            if (audioFile.exists()) {
                audioFile.delete();
            }

            return result;

        } catch (Exception e) {
            Log.e(TAG, "Audio recording and analysis failed", e);
            AffectError error = new AffectError(Error.ENCODING_ERROR, "Failed to record and analyze audio", e);
            return Result.error(error);
        }
    }

}