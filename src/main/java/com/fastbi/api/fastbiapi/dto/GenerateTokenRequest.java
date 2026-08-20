package com.fastbi.api.fastbiapi.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Client credentials")
public record GenerateTokenRequest(
        @JsonProperty("client_id")
        @Schema(description = "Client identifier", example = "my_client")
        String clientId,

        @Schema(description = "Client secret")
        String secret
) {
}