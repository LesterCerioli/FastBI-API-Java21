package com.fastbi.api.fastbiapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Error response")
public record ErrorResponse(
        @Schema(description = "Error message", example = "Invalid request")
        String error,

        @Schema(description = "Error details", example = "Field 'name' is required")
        String details
) {
}