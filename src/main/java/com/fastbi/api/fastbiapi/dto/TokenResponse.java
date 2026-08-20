package com.fastbi.api.fastbiapi.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Token generated successfully")
public record TokenResponse(
        @Schema(description = "JWT token", example = "eyJhbGciOiJIUzI1NiIs...")
        String token,

        @JsonProperty("client_id")
        @Schema(description = "Client identifier", example = "my_client")
        String clientId,

        @JsonProperty("expires_at")
        @Schema(description = "Token expiration timestamp", example = "2025-12-31T23:59:59Z")
        String expiresAt
) {
}