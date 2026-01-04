package com.affect.sdk.contracts;

import java.util.Map;

public class EmotionResult {
    private final long timestamp;
    private final String mode;
    private final String label;
    private final Map<String, Float> scores;
    private final String reason;
    private final String traceId;

    public EmotionResult(long timestamp, String mode, String label, Map<String, Float> scores, String reason, String traceId) {
        this.timestamp = timestamp;
        this.mode = mode;
        this.label = label;
        this.scores = scores;
        this.reason = reason;
        this.traceId = traceId;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public String getMode() {
        return mode;
    }

    public String getLabel() {
        return label;
    }

    public Map<String, Float> getScores() {
        return scores;
    }

    public String getReason() {
        return reason;
    }

    public String getTraceId() {
        return traceId;
    }

    @Override
    public String toString() {
        return "EmotionResult{" +
                "timestamp=" + timestamp +
                ", mode='" + mode + '\'' +
                ", label='" + label + '\'' +
                ", scores=" + scores +
                ", reason='" + reason + '\'' +
                ", traceId='" + traceId + '\'' +
                '}';
    }
}