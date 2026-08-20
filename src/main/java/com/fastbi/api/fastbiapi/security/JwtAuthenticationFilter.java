package com.fastbi.api.fastbiapi.security;

import com.fastbi.api.fastbiapi.service.implementations.AuthTokenService;
import com.nimbusds.jwt.JWTParser;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Autowired
    private AuthTokenService authTokenService;

    @Value("${jwt.header_name:Authorization}")
    private String jwtHeaderName;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/api/v1/auth/")
                || path.startsWith("/swagger-ui")
                || path.equals("/swagger-ui.html")
                || path.startsWith("/webjars/")
                || path.startsWith("/v3/api-docs");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader = request.getHeader(jwtHeaderName);
        if (authHeader == null || authHeader.isEmpty()) {
            writeUnauthorized(response, "Missing authorization header", null);
            return;
        }

        String token;
        if (authHeader.length() > 7 && authHeader.startsWith("Bearer ")) {
            token = authHeader.substring(7);
        } else {
            writeUnauthorized(response, "Invalid authorization header format. Use 'Bearer <token>'", null);
            return;
        }

        if (!authTokenService.validateToken(token)) {
            writeUnauthorized(response, "Invalid or expired token", "invalid token or expired");
            return;
        }

        try {
            SignedJWT signedJWT = (SignedJWT) JWTParser.parse(token);
            String clientId = signedJWT.getJWTClaimsSet().getStringClaim("client_id");

            Authentication authentication = new UsernamePasswordAuthenticationToken(
                    clientId,
                    null,
                    Collections.emptyList()
            );

            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (Exception e) {
            writeUnauthorized(response, "Invalid or expired token", "invalid token or expired");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private void writeUnauthorized(HttpServletResponse response, String error, String reason) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        String body = reason == null
                ? "{\"error\": \"" + error + "\"}"
                : "{\"error\": \"" + error + "\", \"reason\": \"" + reason + "\"}";
        response.getWriter().write(body);
    }
}