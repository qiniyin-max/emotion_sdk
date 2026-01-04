package com.affect.sdk.transport;

import java.util.Map;

public class Response {
    private final int code;
    private final String body;
    private final Map<String, String> headers;
    private final boolean isSuccessful;

    public Response(int code, String body, Map<String, String> headers, boolean isSuccessful) {
        this.code = code;
        this.body = body;
        this.headers = headers;
        this.isSuccessful = isSuccessful;
    }

    public int getCode() {
        return code;
    }

    public String getBody() {
        return body;
    }

    public Map<String, String> getHeaders() {
        return headers;
    }

    public boolean isSuccessful() {
        return isSuccessful;
    }

    @Override
    public String toString() {
        return "Response{" +
                "code=" + code +
                ", body='" + body + '\'' +
                ", headers=" + headers +
                ", isSuccessful=" + isSuccessful +
                '}';
    }
}