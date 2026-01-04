package com.affect.sdk.transport;

import okhttp3.*;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class HttpClient {
    private final OkHttpClient client;
    private final String baseUrl;

    public HttpClient(long timeoutMs) {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .writeTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .build();
        this.baseUrl = "";
    }

    public HttpClient(String baseUrl, long timeoutMs) {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .writeTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .build();
        this.baseUrl = baseUrl;
    }

    public Response post(String path, String jsonBody, Map<String, String> headers) throws IOException {
        RequestBody body = RequestBody.create(jsonBody, MediaType.parse("application/json; charset=utf-8"));
        return executeRequest(path, body, headers);
    }

    public Response postMultipart(String path, Map<String, Object> parts, Map<String, String> headers) throws IOException {
        MultipartBody.Builder multipartBuilder = new MultipartBody.Builder()
                .setType(MultipartBody.FORM);

        for (Map.Entry<String, Object> entry : parts.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if (value instanceof String) {
                multipartBuilder.addFormDataPart(key, (String) value);
            } else if (value instanceof byte[]) {
                multipartBuilder.addFormDataPart(key, key + ".jpg",
                        RequestBody.create((byte[]) value, MediaType.parse("image/jpeg")));
            } else if (value instanceof java.io.File) {
                java.io.File file = (java.io.File) value;
                String mediaType = getMediaType(file.getName());
                multipartBuilder.addFormDataPart(key, file.getName(),
                        RequestBody.create(file, MediaType.parse(mediaType)));
            }
        }

        return executeRequest(path, multipartBuilder.build(), headers);
    }

    private Response executeRequest(String path, RequestBody body, Map<String, String> headers) throws IOException {
        String url = baseUrl + path;
        
        Request.Builder requestBuilder = new Request.Builder()
                .url(url)
                .post(body);

        if (headers != null) {
            for (Map.Entry<String, String> header : headers.entrySet()) {
                requestBuilder.addHeader(header.getKey(), header.getValue());
            }
        }

        Request request = requestBuilder.build();

        try (okhttp3.Response response = client.newCall(request).execute()) {
            Map<String, String> responseHeaders = new java.util.HashMap<>();
            for (String name : response.headers().names()) {
                responseHeaders.put(name, response.header(name));
            }

            return new Response(
                    response.code(),
                    response.body() != null ? response.body().string() : "",
                    responseHeaders,
                    response.isSuccessful()
            );
        }
    }

    private String getMediaType(String fileName) {
        if (fileName.endsWith(".jpg") || fileName.endsWith(".jpeg")) {
            return "image/jpeg";
        } else if (fileName.endsWith(".png")) {
            return "image/png";
        } else if (fileName.endsWith(".mp4")) {
            return "video/mp4";
        } else if (fileName.endsWith(".wav")) {
            return "audio/wav";
        } else if (fileName.endsWith(".opus")) {
            return "audio/opus";
        } else if (fileName.endsWith(".aac")) {
            return "audio/aac";
        } else {
            return "application/octet-stream";
        }
    }

    public void close() {
        // OkHttpClient会自动管理连接池
    }
}