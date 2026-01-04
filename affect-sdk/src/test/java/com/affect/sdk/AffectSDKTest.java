package com.affect.sdk;

import com.affect.sdk.core.AffectSDK;
import com.affect.sdk.core.TokenAuthProvider;
import com.affect.sdk.contracts.*;
import com.affect.sdk.features.*;
import com.affect.sdk.media.VadConfig;

import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

import android.graphics.Bitmap;

public class AffectSDKTest {
    private AffectSDK sdk;
    
    @Before
    public void setUp() {
        sdk = new AffectSDK.Builder()
                .baseUrl("https://test-api.example.com")
                .authProvider(new TokenAuthProvider("test-token"))
                .build();
    }
    
    @Test
    public void testSDKInitialization() {
        assertNotNull(sdk);
        assertNotNull(sdk.getConfig());
        assertNotNull(sdk.getAuthProvider());
        assertNotNull(sdk.getTransportManager());
        assertNotNull(sdk.getSessionManager());
        assertNotNull(sdk.getMetricsReporter());
        assertNotNull(sdk.getTraceIdProvider());
    }
    
    @Test
    public void testImageCompressLevel() {
        assertEquals(224, ImageCompressLevel.L0_224.getSize());
        assertEquals(60, ImageCompressLevel.L0_224.getQuality());
        
        assertEquals(256, ImageCompressLevel.L1_256.getSize());
        assertEquals(70, ImageCompressLevel.L1_256.getQuality());
        
        assertEquals(320, ImageCompressLevel.L2_320.getSize());
        assertEquals(75, ImageCompressLevel.L2_320.getQuality());
        
        assertEquals(480, ImageCompressLevel.L3_480.getSize());
        assertEquals(80, ImageCompressLevel.L3_480.getQuality());
    }
    
    @Test
    public void testEncoder() {
        assertEquals("pcm", Encoder.PCM.getValue());
        assertEquals("opus", Encoder.OPUS.getValue());
        assertEquals("aac", Encoder.AAC.getValue());
    }
    
    @Test
    public void testResultClass() {
        String successValue = "Success";
        Result<String, String> successResult = Result.success(successValue);
        
        assertTrue(successResult.isSuccess());
        assertFalse(successResult.isError());
        assertEquals(successValue, successResult.getValue());
        
        String errorValue = "Error";
        Result<String, String> errorResult = Result.error(errorValue);
        
        assertFalse(errorResult.isSuccess());
        assertTrue(errorResult.isError());
        assertEquals(errorValue, errorResult.getError());
    }
    
    @Test
    public void testAffectError() {
        AffectError error1 = new AffectError(1001, "Network error");
        assertEquals(1001, error1.getCode());
        assertEquals("Network error", error1.getMessage());
        assertNull(error1.getCause());
        
        Exception cause = new Exception("Connection failed");
        AffectError error2 = new AffectError(1001, "Network error", cause);
        assertEquals(cause, error2.getCause());
    }
    
    @Test
    public void testEmotionResult() {
        Map<String, Float> scores = new java.util.HashMap<>();
        scores.put("Happiness", 0.8f);
        scores.put("Sadness", 0.1f);
        
        EmotionResult result = new EmotionResult(
            System.currentTimeMillis(),
            "image",
            "Happiness",
            scores,
            "Test reason",
            "test-trace-id"
        );
        
        assertNotNull(result.getTimestamp());
        assertEquals("image", result.getMode());
        assertEquals("Happiness", result.getLabel());
        assertEquals(2, result.getScores().size());
        assertEquals("Test reason", result.getReason());
        assertEquals("test-trace-id", result.getTraceId());
    }
    
    @Test
    public void testVadConfig() {
        VadConfig config1 = new VadConfig(true, 2);
        assertTrue(config1.isEnabled());
        assertEquals(2, config1.getAggressiveness());
        
        VadConfig config2 = new VadConfig(false, 0);
        assertFalse(config2.isEnabled());
        assertEquals(0, config2.getAggressiveness());
    }
}