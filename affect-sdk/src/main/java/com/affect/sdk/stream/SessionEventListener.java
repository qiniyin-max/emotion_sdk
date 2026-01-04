package com.affect.sdk.stream;

import com.affect.sdk.contracts.StreamEmotionResult;

public interface SessionEventListener {
    void onConnected();
    void onReady();
    void onResult(StreamEmotionResult result);
    void onHeartbeat();
    void onError(com.affect.sdk.contracts.AffectError error);
    void onClosed();
}