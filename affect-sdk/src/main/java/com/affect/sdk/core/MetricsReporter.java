package com.affect.sdk.core;

import android.util.Log;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class MetricsReporter {
    private static final String TAG = "MetricsReporter";
    
    private final Map<String, AtomicLong> counters = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> timers = new ConcurrentHashMap<>();
    
    public void increment(String metric) {
        increment(metric, 1);
    }
    
    public void increment(String metric, long value) {
        counters.computeIfAbsent(metric, k -> new AtomicLong(0))
                .addAndGet(value);
    }
    
    public void recordTime(String metric, long durationMs) {
        timers.computeIfAbsent(metric, k -> new AtomicLong(0))
              .set(durationMs);
    }
    
    public void recordEvent(String event, long value, Map<String, String> tags) {
        String metricName = buildMetricName(event, tags);
        increment(metricName, value);
        
        if ("request_duration".equals(event)) {
            recordTime(metricName, value);
        }
        
        Log.d(TAG, "Event: " + event + ", value: " + value + ", tags: " + tags);
    }
    
    private String buildMetricName(String event, Map<String, String> tags) {
        if (tags == null || tags.isEmpty()) {
            return event;
        }
        
        StringBuilder sb = new StringBuilder(event);
        for (Map.Entry<String, String> entry : tags.entrySet()) {
            sb.append(".").append(entry.getKey()).append("_").append(entry.getValue());
        }
        return sb.toString();
    }
    
    public Map<String, Long> getCounters() {
        Map<String, Long> result = new ConcurrentHashMap<>();
        for (Map.Entry<String, AtomicLong> entry : counters.entrySet()) {
            result.put(entry.getKey(), entry.getValue().get());
        }
        return result;
    }
    
    public Map<String, Long> getTimers() {
        Map<String, Long> result = new ConcurrentHashMap<>();
        for (Map.Entry<String, AtomicLong> entry : timers.entrySet()) {
            result.put(entry.getKey(), entry.getValue().get());
        }
        return result;
    }
}