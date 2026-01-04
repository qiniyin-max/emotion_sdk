package com.affect.sdk.stream;

import android.util.Log;

import com.affect.sdk.contracts.AffectError;
import com.affect.sdk.contracts.StreamEmotionResult;
import com.affect.sdk.contracts.WsMessages;
import com.affect.sdk.core.Config;
import com.affect.sdk.core.Error;
import com.affect.sdk.transport.TransportManager;
import com.affect.sdk.transport.WsClient;
import com.affect.sdk.utils.Json;

import java.util.UUID;
import java.util.function.Consumer;
public class SessionManager {
    private final Config config;
    private final TransportManager transportManager;

    public SessionManager(Config config, TransportManager transportManager) {
        this.config = config;
        this.transportManager = transportManager;
    }

    public AudioStreamSession createAudioStreamSession(int sampleRate, int chunkMs, com.affect.sdk.media.VadConfig vadConfig) {
        WsClient wsClient = transportManager.wsConnect("/ws/v1/emotion/stream");
        return new AudioStreamSession(wsClient, config, sampleRate, chunkMs, vadConfig);
    }

    public VideoStreamSession createVideoStreamSession(int targetFps, android.util.Size minResolution, int jpegQualityMin, int jpegQualityMax) {
        WsClient wsClient = transportManager.wsConnect("/ws/v1/emotion/stream");
        return new VideoStreamSession(wsClient, config, targetFps, minResolution, jpegQualityMin, jpegQualityMax);
    }

    public static class AudioStreamSession extends StreamSession {
        private final Config config;
        private final int sampleRate;
        private final int chunkMs;
        private final com.affect.sdk.media.VadConfig vadConfig;
        private String traceId;

        public AudioStreamSession(WsClient wsClient, Config config, int sampleRate, int chunkMs, com.affect.sdk.media.VadConfig vadConfig) {
            super(wsClient);
            this.config = config;
            this.sampleRate = sampleRate;
            this.chunkMs = chunkMs;
            this.vadConfig = vadConfig;
        }

        @Override
        public void start(Consumer<StreamEmotionResult> onResult) {
            setResultHandler(onResult);
            setState(SessionState.CONNECTING);
            
            traceId = UUID.randomUUID().toString();
            
            // 发送初始化消息
            WsMessages.InitMessage initMessage = new WsMessages.InitMessage();
            initMessage.mode = WsMessages.MODE_AUDIO;
            initMessage.trace_id = traceId;
            initMessage.client = new WsMessages.InitMessage.ClientInfo();
            initMessage.limits = new WsMessages.InitMessage.Limits();
            initMessage.limits.max_fps = 1; // 音频每秒1个分片
            
            String jsonMessage = Json.toJson(initMessage);
            sendMessage(jsonMessage);
            
            setState(SessionState.READY);
        }

        @Override
        public void stop() {
            setState(SessionState.STOPPING);
            wsClient.close();
            setState(SessionState.CLOSED);
        }

        @Override
        protected void handleMessage(String message) {
            try {
                // 解析消息类型
                if (message.contains("\"type\":\"ack\"")) {
                    handleAckMessage(message);
                } else if (message.contains("\"type\":\"result\"")) {
                    handleResultMessage(message);
                } else if (message.contains("\"type\":\"error\"")) {
                    handleErrorMessage(message);
                } else if (message.contains("\"type\":\"limit\"")) {
                    handleLimitMessage(message);
                }
            } catch (Exception e) {
                handleError(new AffectError(Error.SERVER_ERROR, "Failed to handle message", e));
            }
        }

        private void handleAckMessage(String message) {
            setState(SessionState.STREAMING);
            // 可以处理服务端返回的限制参数
        }

        private void handleResultMessage(String message) {
            WsMessages.ResultMessage resultMessage = Json.fromJson(message, WsMessages.ResultMessage.class);
            StreamEmotionResult result = new StreamEmotionResult(
                resultMessage.ts,
                resultMessage.label,
                resultMessage.scores,
                resultMessage.trace_id
            );
            handleResult(result);
        }

        private void handleErrorMessage(String message) {
            WsMessages.ErrorMessage errorMessage = Json.fromJson(message, WsMessages.ErrorMessage.class);
            AffectError error = new AffectError(errorMessage.code, errorMessage.message);
            handleError(error);
        }

        private void handleLimitMessage(String message) {
            // 处理服务端返回的限制参数
            Log.d("AudioStreamSession", "Received limit message: " + message);
        }
    }

    public static class VideoStreamSession extends StreamSession {
        private final Config config;
        private final int targetFps;
        private final android.util.Size minResolution;
        private final int jpegQualityMin;
        private final int jpegQualityMax;
        private String traceId;

        public VideoStreamSession(WsClient wsClient, Config config, int targetFps, android.util.Size minResolution, int jpegQualityMin, int jpegQualityMax) {
            super(wsClient);
            this.config = config;
            this.targetFps = targetFps;
            this.minResolution = minResolution;
            this.jpegQualityMin = jpegQualityMin;
            this.jpegQualityMax = jpegQualityMax;
        }

        @Override
        public void start(Consumer<StreamEmotionResult> onResult) {
            setResultHandler(onResult);
            setState(SessionState.CONNECTING);
            
            traceId = UUID.randomUUID().toString();
            
            // 发送初始化消息
            WsMessages.InitMessage initMessage = new WsMessages.InitMessage();
            initMessage.mode = WsMessages.MODE_VIDEO;
            initMessage.trace_id = traceId;
            initMessage.client = new WsMessages.InitMessage.ClientInfo();
            initMessage.limits = new WsMessages.InitMessage.Limits();
            initMessage.limits.max_fps = targetFps;
            initMessage.limits.max_resolution = minResolution.getWidth() + "x" + minResolution.getHeight();
            
            String jsonMessage = Json.toJson(initMessage);
            sendMessage(jsonMessage);
            
            setState(SessionState.READY);
        }

        @Override
        public void stop() {
            setState(SessionState.STOPPING);
            wsClient.close();
            setState(SessionState.CLOSED);
        }

        @Override
        protected void handleMessage(String message) {
            try {
                // 解析消息类型
                if (message.contains("\"type\":\"ack\"")) {
                    handleAckMessage(message);
                } else if (message.contains("\"type\":\"result\"")) {
                    handleResultMessage(message);
                } else if (message.contains("\"type\":\"error\"")) {
                    handleErrorMessage(message);
                } else if (message.contains("\"type\":\"limit\"")) {
                    handleLimitMessage(message);
                }
            } catch (Exception e) {
                handleError(new AffectError(Error.SERVER_ERROR, "Failed to handle message", e));
            }
        }

        private void handleAckMessage(String message) {
            setState(SessionState.STREAMING);
            // 可以处理服务端返回的限制参数
        }

        private void handleResultMessage(String message) {
            WsMessages.ResultMessage resultMessage = Json.fromJson(message, WsMessages.ResultMessage.class);
            StreamEmotionResult result = new StreamEmotionResult(
                resultMessage.ts,
                resultMessage.label,
                resultMessage.scores,
                resultMessage.trace_id
            );
            handleResult(result);
        }

        private void handleErrorMessage(String message) {
            WsMessages.ErrorMessage errorMessage = Json.fromJson(message, WsMessages.ErrorMessage.class);
            AffectError error = new AffectError(errorMessage.code, errorMessage.message);
            handleError(error);
        }

        private void handleLimitMessage(String message) {
            // 处理服务端返回的限制参数
            Log.d("VideoStreamSession", "Received limit message: " + message);
        }
    }
}