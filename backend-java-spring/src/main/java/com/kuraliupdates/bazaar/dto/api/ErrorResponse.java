package com.kuraliupdates.bazaar.dto.api;

import java.time.Instant;

public record ErrorResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "Whether the operation succeeded in the error response response") boolean success,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Response message in the error response response") String message,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Machine-readable error code in the error response response") String code,
        @io.swagger.v3.oas.annotations.media.Schema(description = "Error timestamp in the error response response") Instant timestamp
) {
    public static ErrorResponse of(String message, String code) {
        return new ErrorResponse(false, message, code, Instant.now());
    }
}
