package com.affect.sdk.core;

import java.util.UUID;

public class TraceIdProvider {
    
    public String generateTraceId() {
        return UUID.randomUUID().toString();
    }
    
    public String generateTraceId(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString();
    }
}