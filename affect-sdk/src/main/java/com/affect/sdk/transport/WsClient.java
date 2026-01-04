package com.affect.sdk.transport;

import android.util.Log;
import okhttp3.*;
import okio.ByteString;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class WsClient {
    private static final String TAG = "WsClient";
    
    private final OkHttpClient client;
    private WebSocket webSocket;
    private String url;
    private Consumer<String> messageHandler;
    private Runnable heartbeatHandler;
    private Runnable closeHandler;
    private boolean isConnected = false;
    private boolean shouldReconnect = true;

    public WsClient(long timeoutMs) {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS) // WebSocket需要长时间连接
                .writeTimeout(0, TimeUnit.MILLISECONDS)
                .build();
    }

    public void connect(String url) {
        this.url = url;
        connectInternal();
    }

    private void connectInternal() {
        Request request = new Request.Builder()
                .url(url)
                .build();

        webSocket = client.newWebSocket(request, new WebSocketListener() {

            public void onOpen(WebSocket webSocket, Response response) {
                Log.d(TAG, "WebSocket connected");
                isConnected = true;
            }


            public void onMessage(WebSocket webSocket, String text) {
                Log.d(TAG, "Received message: " + text);
                if (messageHandler != null) {
                    messageHandler.accept(text);
                }
                
                // 检查是否是心跳消息
                if (text.contains("\"type\":\"heartbeat\"") && heartbeatHandler != null) {
                    heartbeatHandler.run();
                }
            }

            @Override
            public void onMessage(WebSocket webSocket, ByteString bytes) {
                Log.d(TAG, "Received bytes: " + bytes.hex());
            }

            @Override
            public void onClosing(WebSocket webSocket, int code, String reason) {
                Log.d(TAG, "WebSocket closing: " + code + " " + reason);
                webSocket.close(1000, null);
                isConnected = false;
            }

            @Override
            public void onClosed(WebSocket webSocket, int code, String reason) {
                Log.d(TAG, "WebSocket closed: " + code + " " + reason);
                isConnected = false;
                
                if (closeHandler != null) {
                    closeHandler.run();
                }
                
                // 自动重连
                if (shouldReconnect) {
                    reconnect();
                }
            }


            public void onFailure(WebSocket webSocket, Throwable t, Response response) {
                Log.e(TAG, "WebSocket failure", t);
                isConnected = false;
                
                if (shouldReconnect) {
                    reconnect();
                }
            }
        });
    }

    public void send(String text) {
        if (webSocket != null && isConnected) {
            webSocket.send(text);
        } else {
            Log.w(TAG, "WebSocket not connected, cannot send message");
        }
    }

    public void send(byte[] bytes) {
        if (webSocket != null && isConnected) {
            webSocket.send(ByteString.of(bytes));
        } else {
            Log.w(TAG, "WebSocket not connected, cannot send bytes");
        }
    }

    public void onMessage(Consumer<String> handler) {
        this.messageHandler = handler;
    }

    public void onHeartbeat(Runnable handler) {
        this.heartbeatHandler = handler;
    }

    public void onClose(Runnable handler) {
        this.closeHandler = handler;
    }

    public void close() {
        shouldReconnect = false;
        if (webSocket != null) {
            webSocket.close(1000, "Client closing");
        }
    }

    private void reconnect() {
        // 延迟重连，避免频繁重连
        try {
            Thread.sleep(3000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        if (shouldReconnect) {
            Log.d(TAG, "Reconnecting WebSocket...");
            connectInternal();
        }
    }

    public boolean isConnected() {
        return isConnected;
    }
}