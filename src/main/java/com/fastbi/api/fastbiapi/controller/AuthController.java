package com.fastbi.api.fastbiapi.controller;

import com.fastbi.api.fastbiapi.dto.ErrorResponse;
import com.fastbi.api.fastbiapi.dto.GenerateTokenRequest;
import com.fastbi.api.fastbiapi.dto.TokenResponse;
import com.fastbi.api.fastbiapi.dto.ValidateTokenRequest;
import com.fastbi.api.fastbiapi.service.implementations.AuthTokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Auth")
public class AuthController {

    @Autowired
    private AuthTokenService authTokenService;

    @Operation(
            summary = "Generate Token",
            description = "Generates a new JWT token for API access"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Token generated successfully",
                    content = @Content(schema = @Schema(implementation = TokenResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Invalid credentials",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Internal server error",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/auth/token")
    public ResponseEntity<Map<String, Object>> generateToken(@RequestBody GenerateTokenRequest credentials) {
        String clientId = credentials.clientId();
        String secret = credentials.secret();

        if (clientId == null || clientId.isEmpty() || secret == null || secret.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "client_id and secret are required"));
        }

        String token;
        try {
            token = authTokenService.generateToken(clientId, secret);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Invalid credentials", "details", e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to generate token", "details", e.getMessage()));
        }

        String expiresAt = OffsetDateTime.now()
                .plusMinutes(10)
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX"));

        Map<String, Object> response = new HashMap<>();
        response.put("token", token);
        response.put("client_id", clientId);
        response.put("expires_at", expiresAt);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(
            summary = "Validate Token",
            description = "Validates a JWT token"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "Bad Request"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @PostMapping("/auth/validate")
    public ResponseEntity<Map<String, String>> validateToken(@RequestBody @Schema(description = "JWT Token") ValidateTokenRequest request) {
        String token = request.token();

        if (token == null || token.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Invalid request body"));
        }

        if (!authTokenService.validateToken(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "NOT AUTHORIZED", "reason", "invalid token or expired"));
        }

        return ResponseEntity.ok(Map.of("message", "SUCCESS", "status", "AUTHORIZED"));
    }
}