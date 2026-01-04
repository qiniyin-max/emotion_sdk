package com.affect.sdk.stream;

import com.affect.sdk.transport.WsClient;
import com.affect.sdk.contracts.StreamEmotionResult;
import com.affect.sdk.contracts.AffectError;
import java.util.function.Consumer;

public abstract class StreamSession {
    protected final WsClient wsClient;
    protected SessionState state = SessionState.IDLE;
    protected Consumer<StreamEmotionResult> resultHandler;
    protected SessionEventListener eventListener;

    public StreamSession(WsClient wsClient) {
        this.wsClient = wsClient;
        setupEventHandlers();
    }

    private void setupEventHandlers() {
        wsClient.onMessage(message -> {
            handleMessage(message);
        });

        wsClient.onHeartbeat(() -> {
            if (eventListener != null) {
                eventListener.onHeartbeat();
            }
        });

        wsClient.onClose(() -> {
            setState(SessionState.CLOSED);
            if (eventListener != null) {
                eventListener.onClosed();
            }
        });
    }

    protected abstract void handleMessage(String message);

    protected void setState(SessionState newState) {
        SessionState oldState = this.state;
        this.state = newState;
        
        // 触发状态变化事件
        if (eventListener != null) {
            switch (newState) {
                case CONNECTING:
                    // 连接中状态
                    break;
                case READY:
                    eventListener.onReady();
                    break;
                case STREAMING:
                    // 开始流式传输
                    break;
                case CLOSED:
                    eventListener.onClosed();
                    break;
            }
        }
    }

    public SessionState getState() {
        return state;
    }

    public boolean isConnected() {
        return state == SessionState.READY || state == SessionState.STREAMING;
    }

    public void setResultHandler(Consumer<StreamEmotionResult> handler) {
        this.resultHandler = handler;
    }

    public void setEventListener(SessionEventListener listener) {
        this.eventListener = listener;
    }

    protected void handleResult(StreamEmotionResult result) {
        if (resultHandler != null) {
            resultHandler.accept(result);
        }
        if (eventListener != null) {
            eventListener.onResult(result);
        }
    }

    protected void handleError(AffectError error) {
        if (eventListener != null) {
            eventListener.onError(error);
        }
    }

    public abstract void start(Consumer<StreamEmotionResult> onResult);

    public abstract void stop();

    protected void sendMessage(String message) {
        if (wsClient != null && isConnected()) {
            wsClient.send(message);
        }
    }
}