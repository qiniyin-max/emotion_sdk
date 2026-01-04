package com.affect.sdk.contracts;

public enum ImageCompressLevel {
    L0_224(224, 60),
    L1_256(256, 70),
    L2_320(320, 75),
    L3_480(480, 80);

    private final int size;
    private final int quality;

    ImageCompressLevel(int size, int quality) {
        this.size = size;
        this.quality = quality;
    }

    public int getSize() {
        return size;
    }

    public int getQuality() {
        return quality;
    }
}