package com.amazon.mvp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Unified API response envelope returned by all JSON REST endpoints.
 *
 * @param <T> payload type
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponseDto<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private T data;
    private String message;
    private boolean success;
    private int status;
    private LocalDateTime timestamp;

    /**
     * Builds a successful response envelope with payload, message, and HTTP status code.
     *
     * @param data    response payload
     * @param message human-readable status message
     * @param status  HTTP status code
     * @param <T>     payload type
     * @return populated ApiResponseDto instance
     */
    public static <T> ApiResponseDto<T> ok(T data, String message, int status) {
        return ApiResponseDto.<T>builder()
                .data(data)
                .message(message)
                .success(true)
                .status(status)
                .timestamp(LocalDateTime.now())
                .build();
    }

    /**
     * Builds an error response envelope without payload.
     *
     * @param message error description
     * @param status  HTTP status code
     * @param <T>     payload type
     * @return populated error ApiResponseDto instance
     */
    public static <T> ApiResponseDto<T> error(String message, int status) {
        return ApiResponseDto.<T>builder()
                .message(message)
                .success(false)
                .status(status)
                .timestamp(LocalDateTime.now())
                .build();
    }
}
