package com.affect.sdk.core;

import java.util.HashMap;
import java.util.Map;

public class DefaultAuthProvider implements AuthProvider {
    @Override
    public Map<String, String> getHeaders() {
        return new HashMap<>();
    }
}