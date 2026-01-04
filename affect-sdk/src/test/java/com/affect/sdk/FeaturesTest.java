package com.affect.sdk;

import com.affect.sdk.core.AffectSDK;
import com.affect.sdk.core.TokenAuthProvider;
import com.affect.sdk.contracts.*;
import com.affect.sdk.features.ImageEmotion;
import com.affect.sdk.features.TextEmotion;

import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

import android.graphics.Bitmap;

public class FeaturesTest {
    private AffectSDK sdk;
    
    @Before
    public void setUp() {
        sdk = new AffectSDK.Builder()
                .baseUrl("https://test-api.example.com")
                .authProvider(new TokenAuthProvider("test-token"))
                .build();
    }
    
    @Test
    public void testImageEmotionWithNullBitmap() {
        Result<EmotionResult, AffectError> result = ImageEmotion.analyze(sdk, null, ImageCompressLevel.L1_256);
        
        assertTrue(result.isError());
        assertEquals(Error.INVALID_PARAMETER, result.getError().getCode());
        assertEquals("Bitmap cannot be null", result.getError().getMessage());
    }
    
    @Test
    public void testTextEmotionWithNullText() {
        Result<EmotionResult, AffectError> result = TextEmotion.analyze(sdk, null);
        
        assertTrue(result.isError());
        assertEquals(Error.INVALID_PARAMETER, result.getError().getCode());
        assertEquals("Text cannot be null or empty", result.getError().getMessage());
    }
    
    @Test
    public void testTextEmotionWithEmptyText() {
        Result<EmotionResult, AffectError> result = TextEmotion.analyze(sdk, "");
        
        assertTrue(result.isError());
        assertEquals(Error.INVALID_PARAMETER, result.getError().getCode());
        assertEquals("Text cannot be null or empty", result.getError().getMessage());
    }
    
    @Test
    public void testTextEmotionWithWhitespaceText() {
        Result<EmotionResult, AffectError> result = TextEmotion.analyze(sdk, "   ");
        
        assertTrue(result.isError());
        assertEquals(Error.INVALID_PARAMETER, result.getError().getCode());
        assertEquals("Text cannot be null or empty", result.getError().getMessage());
    }
    
    @Test
    public void testTextEmotionWithLongText() {
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 5000; i++) {
            longText.append("a");
        }
        
        Result<EmotionResult, AffectError> result = TextEmotion.analyze(sdk, longText.toString());
        
        assertTrue(result.isError());
        assertEquals(Error.INVALID_PARAMETER, result.getError().getCode());
        assertTrue(result.getError().getMessage().contains("Text too long"));
    }
    
    @Test
    public void testTextEmotionWithValidText() {
        Result<EmotionResult, AffectError> result = TextEmotion.analyze(sdk, "今天心情很好！");
        
        // 由于网络请求会失败，应该返回错误
        assertTrue(result.isError());
        assertEquals(Error.NETWORK_ERROR, result.getError().getCode());
    }
}