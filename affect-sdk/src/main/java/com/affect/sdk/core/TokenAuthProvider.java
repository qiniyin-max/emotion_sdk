package com.affect.sdk.core;

public class TokenAuthProvider implements AuthProvider {
    private final String token;
    private final String headerName;

    public TokenAuthProvider(String token) {
        this(token, "Authorization");
    }

    public TokenAuthProvider(String token, String headerName) {
        this.token = token;
        this.headerName = headerName;
    }

    @Override
    public java.util.Map<String, String> getHeaders() {
        java.util.Map<String, String> headers = new java.util.HashMap<>();
        headers.put(headerName, "Bearer " + token);
        return headers;
    }
}