package com.fastbi.api.fastbiapi.repository;

import com.fastbi.api.fastbiapi.model.AuthToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface AuthTokenRepository extends JpaRepository<AuthToken, UUID> {

    boolean existsByJwtTokenAndExpiresAtAfter(String jwtToken, LocalDateTime expiresAt);

    Optional<String> findFirstByClientIdAndExpiresAtAfterOrderByCreatedAtDesc(String clientId, LocalDateTime expiresAt);
}