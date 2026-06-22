package com.careeros.global.common;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.slf4j.MDC;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse<T> {
    private String status;
    private String code;
    private String message;
    private T data;
    private String traceId;

    public static <T> ApiResponse<T> success(T data, String message) {
        return new ApiResponse<>("SUCCESS", "S000", message, data, traceId());
    }

    public static <T> ApiResponse<T> error(String code, String message) {
        return new ApiResponse<>("ERROR", code, message, null, traceId());
    }

    private static String traceId() {
        String id = MDC.get("traceId");
        return id != null ? id : "unknown";
    }
}
