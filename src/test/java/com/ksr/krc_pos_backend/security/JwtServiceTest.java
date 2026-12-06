package com.ksr.krc_pos_backend.security;

import com.ksr.krc_pos_backend.model.User;
import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        // a 256-bit base64url-encoded key, same shape as a real jwt.secret value
        ReflectionTestUtils.setField(jwtService, "secretKey",
                "dGhpcy1pcy1hLXRlc3Qtc2VjcmV0LWtleS1mb3Itand0LXNpZ25pbmc");
        ReflectionTestUtils.setField(jwtService, "expiration", 900000L);
    }

    private AppUserDetails userDetails(String username) {
        return new AppUserDetails(User.builder().username(username).password("hashed").build());
    }

    @Test
    void generatedTokenCanBeValidatedForTheSameUser() {
        AppUserDetails user = userDetails("keshara");

        String token = jwtService.generateToken(user);

        assertThat(jwtService.validateToken(token, user)).isTrue();
        assertThat(jwtService.extractUsername(token)).isEqualTo("keshara");
    }

    @Test
    void tokenDoesNotValidateForADifferentUser() {
        String token = jwtService.generateToken(userDetails("keshara"));

        assertThat(jwtService.validateToken(token, userDetails("someone-else"))).isFalse();
    }

    @Test
    void expiredTokenThrowsOnValidation() {
        // JwtFilter is the one that catches this (it logs and treats the request as unauthenticated) -
        // JwtService itself lets jjwt's expiry check raise it, it doesn't swallow it
        ReflectionTestUtils.setField(jwtService, "expiration", -1000L);
        AppUserDetails user = userDetails("keshara");

        String token = jwtService.generateToken(user);

        assertThatThrownBy(() -> jwtService.validateToken(token, user))
                .isInstanceOf(ExpiredJwtException.class);
    }
}
