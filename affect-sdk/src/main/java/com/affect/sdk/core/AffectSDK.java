package com.affect.sdk.core;

import com.affect.sdk.transport.TransportManager;
import com.affect.sdk.stream.SessionManager;

public class AffectSDK {
    private final Config config;
    private final AuthProvider authProvider;
    private final TransportManager transportManager;
    private final SessionManager sessionManager;
    private final MetricsReporter metricsReporter;
    private final TraceIdProvider traceIdProvider;

    private AffectSDK(Config config, AuthProvider authProvider) {
        this.config = config;
        this.authProvider = authProvider;
        this.transportManager = new TransportManager(config, authProvider);
        this.sessionManager = new SessionManager(config, transportManager);
        this.metricsReporter = new MetricsReporter();
        this.traceIdProvider = new TraceIdProvider();
    }

    public Config getConfig() {
        return config;
    }

    public AuthProvider getAuthProvider() {
        return authProvider;
    }

    public TransportManager getTransportManager() {
        return transportManager;
    }

    public SessionManager getSessionManager() {
        return sessionManager;
    }

    public MetricsReporter getMetricsReporter() {
        return metricsReporter;
    }

    public TraceIdProvider getTraceIdProvider() {
        return traceIdProvider;
    }

    public static class Builder {
        private String baseUrl;
        private AuthProvider authProvider;
        private long httpTimeoutMs = 15000;
        private long wsHeartbeatMs = 5000;
        private int maxRetryAttempts = 3;
        private long retryBaseDelayMs = 300;

        public Builder baseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
            return this;
        }

        public Builder authProvider(AuthProvider authProvider) {
            this.authProvider = authProvider;
            return this;
        }

        public Builder httpTimeoutMs(long httpTimeoutMs) {
            this.httpTimeoutMs = httpTimeoutMs;
            return this;
        }

        public Builder wsHeartbeatMs(long wsHeartbeatMs) {
            this.wsHeartbeatMs = wsHeartbeatMs;
            return this;
        }

        public Builder maxRetryAttempts(int maxRetryAttempts) {
            this.maxRetryAttempts = maxRetryAttempts;
            return this;
        }

        public Builder retryBaseDelayMs(long retryBaseDelayMs) {
            this.retryBaseDelayMs = retryBaseDelayMs;
            return this;
        }

        public AffectSDK build() {
            if (baseUrl == null) {
                throw new IllegalArgumentException("baseUrl is required");
            }
            if (authProvider == null) {
                authProvider = new DefaultAuthProvider();
            }

            Config config = new Config(
                baseUrl,
                httpTimeoutMs,
                wsHeartbeatMs,
                new RetryPolicy(maxRetryAttempts, retryBaseDelayMs)
            );

            return new AffectSDK(config, authProvider);
        }
    }
}