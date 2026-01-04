package com.affect.sdk.media;

public interface MediaPipeline<I, O> {
    O process(I input) throws Exception;
}