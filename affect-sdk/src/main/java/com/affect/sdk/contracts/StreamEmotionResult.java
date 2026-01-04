package com.affect.sdk.contracts;

import java.util.Map;

public class StreamEmotionResult {
    private final long timestamp;
    private final String label;
    private final Map<String, Float> scores;
    private final String traceId;

    public StreamEmotionResult(long timestamp, String label, Map<String, Float> scores, String traceId) {
        this.timestamp = timestamp;
        this.label = label;
        this.scores = scores;
        this.traceId = traceId;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public String getLabel() {
        return label;
    }

    public Map<String, Float> getScores() {
        return scores;
    }

    public String getTraceId() {
        return traceId;
    }

    @Override
    public String toString() {
        return "StreamEmotionResult{" +
                "timestamp=" + timestamp +
                ", label='" + label + '\'' +
                ", scores=" + scores +
                ", traceId='" + traceId + '\'' +
                '}';
    }
}