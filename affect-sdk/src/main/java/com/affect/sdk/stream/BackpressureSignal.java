package com.affect.sdk.stream;

public class BackpressureSignal {
    private final Integer maxFps;
    private final String maxResolution;
    private final Integer jpegQualityMax;

    public BackpressureSignal(Integer maxFps, String maxResolution, Integer jpegQualityMax) {
        this.maxFps = maxFps;
        this.maxResolution = maxResolution;
        this.jpegQualityMax = jpegQualityMax;
    }

    public Integer getMaxFps() {
        return maxFps;
    }

    public String getMaxResolution() {
        return maxResolution;
    }

    public Integer getJpegQualityMax() {
        return jpegQualityMax;
    }

    @Override
    public String toString() {
        return "BackpressureSignal{" +
                "maxFps=" + maxFps +
                ", maxResolution='" + maxResolution + '\'' +
                ", jpegQualityMax=" + jpegQualityMax +
                '}';
    }
}