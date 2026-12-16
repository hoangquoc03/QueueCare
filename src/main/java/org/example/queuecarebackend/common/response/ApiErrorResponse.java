package org.example.queuecarebackend.common.response;

import java.time.Instant;
import java.util.List;

public record ApiErrorResponse(
        boolean success,
        String message,
        Object data,
        List<ApiError> errors,
        Instant timestamp,
        String path
) {
    public static ApiErrorResponse of(String message, List<ApiError> errors, String path) {
        return new ApiErrorResponse(false, message, null, errors, Instant.now(), path);
    }
}
