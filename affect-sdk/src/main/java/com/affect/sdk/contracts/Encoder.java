package com.affect.sdk.contracts;

public enum Encoder {
    PCM("pcm"),
    OPUS("opus"),
    AAC("aac");

    private final String value;

    Encoder(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }
}