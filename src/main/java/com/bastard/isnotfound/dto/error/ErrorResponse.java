package com.bastard.isnotfound.dto.error;

public record ErrorResponse(
    int status,
    String message
) {}
