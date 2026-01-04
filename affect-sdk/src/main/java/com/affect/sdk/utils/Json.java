package com.affect.sdk.utils;

import com.squareup.moshi.Moshi;
import com.squareup.moshi.JsonAdapter;
import com.squareup.moshi.JsonDataException;
import com.squareup.moshi.JsonEncodingException;
import java.io.IOException;

public class Json {
    private static final Moshi moshi = new Moshi.Builder().build();

    public static String toJson(Object object) {
        if (object == null) {
            return "null";
        }
        
        try {
            JsonAdapter<Object> adapter = moshi.adapter(Object.class);
            return adapter.toJson(object);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize object to JSON", e);
        }
    }

    public static <T> T fromJson(String json, Class<T> clazz) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        
        try {
            JsonAdapter<T> adapter = moshi.adapter(clazz);
            return adapter.fromJson(json);
        } catch (IOException e) {
            throw new RuntimeException("Failed to deserialize JSON to " + clazz.getSimpleName(), e);
        }
    }

    public static boolean isValidJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            return false;
        }
        
        try {
            JsonAdapter<Object> adapter = moshi.adapter(Object.class);
            adapter.fromJson(json);
            return true;
        } catch (JsonEncodingException | JsonDataException e) { // 子类放前面
            return false;
        } catch (IOException e) {                               // 父类放后面
            return false;
        }
    }
}