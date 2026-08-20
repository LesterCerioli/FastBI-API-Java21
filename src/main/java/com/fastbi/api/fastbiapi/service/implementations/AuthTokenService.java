package com.fastbi.api.fastbiapi.service.implementations;

import com.fastbi.api.fastbiapi.model.AuthToken;
import com.fastbi.api.fastbiapi.repository.AuthTokenRepository;
import com.fastbi.api.fastbiapi.security.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthTokenService {

    @Autowired
    private AuthTokenRepository authTokenRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Value("${auth.client_id}")
    private String configuredClientId;

    @Value("${auth.secret}")
    private String configuredSecret;

    public String generateToken(String clientId, String clientSecret) {
        if (!configuredClientId.equals(clientId) || !configuredSecret.equals(clientSecret)) {
            throw new IllegalArgumentException("invalid client_id or secret");
        }

        LocalDateTime expiration = LocalDateTime.now().plusHours(2);
        String token = jwtTokenProvider.generateToken(clientId);

        AuthToken authToken = new AuthToken();
        authToken.setId(UUID.randomUUID());
        authToken.setClientId(clientId);
        authToken.setJwtToken(token);
        authToken.setExpiresAt(expiration);
        authTokenRepository.save(authToken);

        return token;
    }

    public boolean validateToken(String token) {
        boolean exists = authTokenRepository.existsByJwtTokenAndExpiresAtAfter(token, LocalDateTime.now());
        if (!exists) {
            return false;
        }
        return jwtTokenProvider.validateToken(token);
    }

    public Optional<String> getValidToken(String clientId) {
        return authTokenRepository.findFirstByClientIdAndExpiresAtAfterOrderByCreatedAtDesc(clientId, LocalDateTime.now());
    }
}