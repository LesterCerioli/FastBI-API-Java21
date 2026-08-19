package com.fastbi.api.fastbiapi.security;

import com.nimbusds.jose.jwt.JJWT;
import com.nimbusds.jose.jwt.SignedJWT;
import com.nimbusds.jose.jwt.model.RSAJWTClaimsSet;
import com.nimbusds.jose.jwt.parser.JWTParser;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Component
public class JwtTokenProvider {

    private final String jwtSecret;
    private final int jwtExpirationInMs;

    public JwtTokenProvider(@Value("${jwt.secret}") String jwtSecret,
                            @Value("${jwt.expiration}") int jwtExpirationInMs) {
        this.jwtSecret = jwtSecret;
        this.jwtExpirationInMs = jwtExpirationInMs;
    }

    public String generateToken(String username, Collection<? extends GrantedAuthority> authorities) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + jwtExpirationInMs);

        String rolesClaim = authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.joining(","));

        return JJWT.create()
                .withSubject(username)
                .withIssuedAt(now)
                .withExpiresAt(expiry)
                .withClaim("organization_name", "")
                .withClaim("roles", rolesClaim)
                .sign(JJWT.HMAC_ALGORITHM_HS256, jwtSecret);
    }

    public String getUsernameFromToken(String token) {
        try {
            SignedJWT signedJWT = JWTParser.parse(token);
            return signedJWT.getJWTClaimsSet().getSubject();
        } catch (Exception e) {
            return null;
        }
    }

    public boolean validateToken(String token) {
        try {
            SignedJWT signedJWT = JWTParser.parse(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}