package com.fastbi.api.fastbiapi.controller;

import com.fastbi.api.fastbiapi.model.User;
import com.fastbi.api.fastbiapi.repository.UserRepository;
import com.fastbi.api.fastbiapi.security.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class AuthController {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private UserRepository userRepository;

    @PostMapping("/auth/token")
    public ResponseEntity<Map<String, Object>> generateToken(@RequestBody Map<String, String> credentials) {
        String clientId = credentials.get("client_id");
        String secret = credentials.get("secret");

        if (clientId == null || secret == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "client_id and secret are required"));
        }

        // Authenticate user
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(clientId, secret)
            );

            UserDetails userDetails = userDetailsService().loadUserByUsername(clientId);
            String token = jwtTokenProvider.generateToken(clientId, userDetails.getAuthorities());

            Map<String, Object> response = new HashMap<>();
            response.put("token", token);
            response.put("client_id", clientId);
            response.put("expires_in", 1000 * 60 * 10); // 10 minutes

            return ResponseEntity.status(HttpStatus.CREATED).body(response);

        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Invalid credentials", "reason", e.getMessage()));
        }
    }

    @PostMapping("/auth/validate")
    public ResponseEntity<Map<String, String>> validateToken(@RequestBody Map<String, String> request) {
        String token = request.get("token");

        if (token == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Token is required"));
        }

        boolean isValid = jwtTokenProvider.validateToken(token);

        Map<String, String> response = new HashMap<>();
        response.put("status", isValid ? "AUTHORIZED" : "NOT AUTHORIZED");
        return ResponseEntity.ok(response);
    }

    private UserDetailsService userDetailsService() {
        return username -> {
            User user = userRepository.findByEmail(username)
                    .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + username));
            return org.springframework.security.core.userdetails.User
                    .withUsername(user.getEmail())
                    .password(user.getPassword())
                    .roles(user.getRole())
                    .build();
        };
    }
}