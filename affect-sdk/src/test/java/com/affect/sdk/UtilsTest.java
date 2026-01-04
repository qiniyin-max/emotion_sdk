package com.affect.sdk;

import com.affect.sdk.utils.Json;
import com.affect.sdk.utils.Bytes;
import com.affect.sdk.utils.Time;

import org.junit.Test;
import static org.junit.Assert.*;

public class UtilsTest {
    
    @Test
    public void testJsonSerialization() {
        String testString = "Hello World";
        String json = Json.toJson(testString);
        assertEquals("\"Hello World\"", json);
        
        String deserialized = Json.fromJson(json, String.class);
        assertEquals(testString, deserialized);
    }
    
    @Test
    public void testJsonObjectSerialization() {
        TestObject obj = new TestObject("test", 123);
        String json = Json.toJson(obj);
        assertTrue(json.contains("\"name\":\"test\""));
        assertTrue(json.contains("\"value\":123"));
        
        TestObject deserialized = Json.fromJson(json, TestObject.class);
        assertEquals(obj.name, deserialized.name);
        assertEquals(obj.value, deserialized.value);
    }
    
    @Test
    public void testJsonValidation() {
        assertTrue(Json.isValidJson("{\"key\":\"value\"}"));
        assertTrue(Json.isValidJson("[1,2,3]"));
        assertTrue(Json.isValidJson("\"string\""));
        assertTrue(Json.isValidJson("123"));
        assertFalse(Json.isValidJson("invalid json"));
        assertFalse(Json.isValidJson(""));
        assertFalse(Json.isValidJson(null));
    }
    
    @Test
    public void testBytesConversion() {
        int testInt = 12345;
        byte[] intBytes = Bytes.toBytes(testInt);
        int restoredInt = Bytes.toInt(intBytes);
        assertEquals(testInt, restoredInt);
        
        long testLong = 1234567890123L;
        byte[] longBytes = Bytes.toBytes(testLong);
        long restoredLong = Bytes.toLong(longBytes);
        assertEquals(testLong, restoredLong);
        
        float testFloat = 123.456f;
        byte[] floatBytes = Bytes.toBytes(testFloat);
        float restoredFloat = Bytes.toFloat(floatBytes);
        assertEquals(testFloat, restoredFloat, 0.001f);
        
        double testDouble = 123.456789;
        byte[] doubleBytes = Bytes.toBytes(testDouble);
        double restoredDouble = Bytes.toDouble(doubleBytes);
        assertEquals(testDouble, restoredDouble, 0.000001);
    }
    
    @Test
    public void testBase64Conversion() {
        byte[] testData = "Hello World".getBytes();
        String base64 = Bytes.toBase64(testData);
        assertNotNull(base64);
        
        byte[] restoredData = Bytes.fromBase64(base64);
        assertArrayEquals(testData, restoredData);
    }
    
    @Test
    public void testBytesConcat() {
        byte[] array1 = {1, 2, 3};
        byte[] array2 = {4, 5, 6};
        byte[] array3 = {7, 8, 9};
        
        byte[] result = Bytes.concat(array1, array2, array3);
        assertEquals(9, result.length);
        assertEquals(1, result[0]);
        assertEquals(5, result[4]);
        assertEquals(9, result[8]);
    }
    
    @Test
    public void testTimeFunctions() {
        long currentTime = Time.currentTimeMillis();
        assertTrue(currentTime > 0);
        
        long currentSeconds = Time.currentTimeSeconds();
        assertTrue(currentSeconds > 0);
        assertTrue(currentTime / 1000 >= currentSeconds);
        
        String formattedTime = Time.formatTimestamp(currentTime);
        assertNotNull(formattedTime);
        assertTrue(formattedTime.contains("-"));
        assertTrue(formattedTime.contains(":"));
        
        long startTime = Time.currentTimeMillis();
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        long elapsedTime = Time.getElapsedTime(startTime);
        assertTrue(elapsedTime >= 100);
        
        assertFalse(Time.isExpired(currentTime, 60000)); // 1分钟内不认为过期
        assertTrue(Time.isExpired(currentTime - 120000, 60000)); // 2分钟前认为过期
    }
    
    private static class TestObject {
        public String name;
        public int value;
        
        public TestObject(String name, int value) {
            this.name = name;
            this.value = value;
        }
    }
}