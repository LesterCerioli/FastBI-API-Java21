package com.fastbi.api.fastbiapi.security;

import com.nimbusds.jose.jwt.JJWT;
import com.nimbusds.jose.jwt.SignedJWT;
import com.nimbusds.jose.jwt.model.RSAJWTClaimSet;
import com.nimbusds.jose.jwt.model.RSAJWTClaimsSet;
import com.nimbusds.jose.jwt.parser.JWTParser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.security.Key;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.header_name:Authorization}")
    private String jwtHeaderName;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String token = getTokenFromRequest(request);

        if (token != null && !token.isEmpty()) {
            try {
                SignedJWT signedJWT = JWTParser.parse(token);

                String email = signedJWT.getJWTClaimsSet().getSubject();
                String organizationName = signedJWT.getJWTClaimsSet().getStringClaim("organization_name");

                // Get roles from claims
                List<String> roles = new ArrayList<>();
                if (signedJWT.getJWTClaimsSet().containsKey("roles")) {
                    Object claim = signedJWT.getJWTClaimsSet().getClaim("roles");
                    if (claim instanceof List) {
                        roles = (List<String>) claim;
                    } else if (claim instanceof String) {
                        roles = Arrays.asList(((String) claim).split(","));
                    }
                }

                List<GrantedAuthority> authorities = roles.stream()
                        .map(SimpleAuthority::new)
                        .collect(Collectors.toList());

                Authentication authentication = new UsernamePasswordAuthenticationToken(
                        email,
                        null,
                        authorities
                );

                SecurityContextHolder.getContext().setAuthentication(authentication);

            } catch (Exception e) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json");
                try {
                    response.getWriter().write("{\"error\": \"Invalid or expired JWT token\"}");
                } catch (IOException ex) {
                    ex.printStackTrace();
                }
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private String getTokenFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader(jwtHeaderName);
        if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}