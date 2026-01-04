package com.affect.sdk.transport;

import com.affect.sdk.core.AuthProvider;
import com.affect.sdk.core.Config;
import com.affect.sdk.core.RetryPolicy;
import com.affect.sdk.core.Error;
import com.affect.sdk.contracts.AffectError;
import com.affect.sdk.contracts.Result;
import android.util.Log;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class TransportManager {
    private static final String TAG = "TransportManager";
    
    private final Config config;
    private final AuthProvider authProvider;
    private final HttpClient httpClient;
    private final Map<String, WsClient> wsClients = new HashMap<>();

    public TransportManager(Config config, AuthProvider authProvider) {
        this.config = config;
        this.authProvider = authProvider;
        this.httpClient = new HttpClient(config.getBaseUrl(), config.getHttpTimeoutMs());
    }

    public Result<String, AffectError> post(String path, String jsonBody) {
        return executeWithRetry(() -> {
            Map<String, String> headers = authProvider.getHeaders();
            Response response = httpClient.post(path, jsonBody, headers);
            
            if (response.isSuccessful()) {
                return Result.success(response.getBody());
            } else {
                AffectError error = new AffectError(
                    Error.SERVER_ERROR,
                    "HTTP " + response.getCode() + ": " + response.getBody()
                );
                return Result.error(error);
            }
        });
    }

    public Result<String, AffectError> postMultipart(String path, Map<String, Object> parts) {
        return executeWithRetry(() -> {
            Map<String, String> headers = authProvider.getHeaders();
            Response response = httpClient.postMultipart(path, parts, headers);
            
            if (response.isSuccessful()) {
                return Result.success(response.getBody());
            } else {
                AffectError error = new AffectError(
                    Error.SERVER_ERROR,
                    "HTTP " + response.getCode() + ": " + response.getBody()
                );
                return Result.error(error);
            }
        });
    }

    public WsClient wsConnect(String path) {
        String wsUrl = convertToWebSocketUrl(config.getBaseUrl() + path);
        
        WsClient wsClient = new WsClient(config.getHttpTimeoutMs());
        wsClient.connect(wsUrl);
        
        // 存储客户端以便管理
        wsClients.put(path, wsClient);
        
        return wsClient;
    }

    private String convertToWebSocketUrl(String httpUrl) {
        if (httpUrl.startsWith("http://")) {
            return httpUrl.replace("http://", "ws://");
        } else if (httpUrl.startsWith("https://")) {
            return httpUrl.replace("https://", "wss://");
        }
        return httpUrl;
    }

    private Result<String, AffectError> executeWithRetry(HttpOperation operation) {
        RetryPolicy retryPolicy = config.getRetryPolicy();
        int attempts = 0;
        
        while (attempts < retryPolicy.getMaxAttempts()) {
            try {
                return operation.execute();
            } catch (IOException e) {
                attempts++;
                
                if (attempts >= retryPolicy.getMaxAttempts()) {
                    AffectError error = new AffectError(Error.NETWORK_ERROR, "Network error after " + attempts + " attempts", e);
                    return Result.error(error);
                }
                
                // 指数退避延迟
                long delayMs = retryPolicy.getDelayMs(attempts);
                Log.d(TAG, "Retry attempt " + attempts + ", delaying " + delayMs + "ms");
                
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    AffectError error = new AffectError(Error.NETWORK_ERROR, "Retry interrupted", ie);
                    return Result.error(error);
                }
            } catch (Exception e) {
                AffectError error = new AffectError(Error.ENCODING_ERROR, "Request processing error", e);
                return Result.error(error);
            }
        }
        
        AffectError error = new AffectError(Error.NETWORK_ERROR, "Max retry attempts exceeded");
        return Result.error(error);
    }

    public void close() {
        // 关闭所有WebSocket连接
        for (WsClient client : wsClients.values()) {
            client.close();
        }
        wsClients.clear();
        
        // 关闭HTTP客户端
        httpClient.close();
    }

    private interface HttpOperation {
        Result<String, AffectError> execute() throws IOException;
    }
}