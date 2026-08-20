package com.fastbi.api.fastbiapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "JWT token to validate")
public record ValidateTokenRequest(
        @Schema(description = "JWT Token")
        String token
) {
}