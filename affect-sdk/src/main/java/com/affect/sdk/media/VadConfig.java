package com.affect.sdk.media;

public class VadConfig {
    private final boolean enabled;
    private final int aggressiveness;

    public VadConfig(boolean enabled, int aggressiveness) {
        this.enabled = enabled;
        this.aggressiveness = aggressiveness;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public int getAggressiveness() {
        return aggressiveness;
    }
}