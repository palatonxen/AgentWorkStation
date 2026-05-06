package com.example.minilynxe.exception;

import java.time.LocalDateTime;

public record ErrorResponse(
        String error,
        String message,
        String path,
        LocalDateTime timestamp
) {
}
