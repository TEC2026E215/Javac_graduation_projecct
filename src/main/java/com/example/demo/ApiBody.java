package com.example.demo;

import java.util.LinkedHashMap;
import java.util.Map;

/** APIの返事(JSON)の基本の形: {"success": true/false, "message": "..."} */
public final class ApiBody {

    private ApiBody() {
    }

    public static Map<String, Object> of(boolean success, String message) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("success", success);
        if (message != null) {
            map.put("message", message);
        }
        return map;
    }
}
