package com.affect.sdk.core;

import java.util.Map;

public interface AuthProvider {
    Map<String, String> getHeaders();
}