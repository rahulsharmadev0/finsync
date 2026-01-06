package com.finsync.bsync_atm.logic.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

/**
 * JSON utility for serialization and deserialization.
 * Uses Google Gson library.
 */
public class JsonUtil {
    
    private static final Gson gson = new GsonBuilder()
            .setPrettyPrinting()
            .create();
    
    /**
     * Convert object to JSON string
     */
    public static String toJson(Object obj) {
        return gson.toJson(obj);
    }
    
    /**
     * Parse JSON string to object
     */
    public static <T> T fromJson(String json, Class<T> clazz) {
        return gson.fromJson(json, clazz);
    }
}
