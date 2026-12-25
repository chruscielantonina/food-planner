package com.chrus.foodplanner.security;

import com.chrus.foodplanner.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Service responsible for handling JSON Web Tokens (JWT).
 * It manages token generation, extraction of user data (claims),
 * and validation of token signatures and expiration dates.
 */
@Service
public class JwtService {

    /** Secret key used to sign tokens and verify their signatures. */
    @Value("${jwt.secret}")
    private String secret;

    /** Token lifetime in milliseconds. */
    @Value("${jwt.expiration}")
    private long expirationMs;

    /**
     * Converts the configured secret into a key for the HMAC algorithm.
     *
     * @return the key used to sign and verify tokens
     */
    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Generates a signed JWT for the authenticated user.
     * The token contains the user's email as the subject, the role and the expiration date.
     *
     * @param user the user for whom the token is generated
     * @return a signed JWT string
     */
    public String generateToken(User user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .subject(user.getEmail())
                .claim("role", user.getRole().name())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * Extracts the user's email from the provided token.
     *
     * @param token the JWT string
     * @return the email stored in the token
     */
    public String extractEmail(String token) {
        return parseClaims(token).getSubject();
    }

    /**
     * Validates the token by checking its signature and expiration date.
     *
     * @param token the JWT string
     * @return true if the token is valid and not expired, false otherwise
     */
    public boolean isTokenValid(String token) {
        try {
            Claims claims = parseClaims(token);
            return claims.getExpiration().after(new Date());
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Verifies the token's signature using the secret key and extracts the data (claims) from it.
     * An exception is thrown if the token is malformed, expired or has an invalid signature.
     *
     * @param token the JWT string
     * @return the claims stored in the token
     */
    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}