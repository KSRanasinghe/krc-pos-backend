package com.ksr.krc_pos_backend.security;

import com.ksr.krc_pos_backend.exception.UnauthorizedException;
import com.ksr.krc_pos_backend.model.RefreshToken;
import com.ksr.krc_pos_backend.model.User;
import com.ksr.krc_pos_backend.repo.RefreshTokenRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepo refreshTokenRepo;

    private RefreshTokenService refreshTokenService;

    @BeforeEach
    void setUp() {
        refreshTokenService = new RefreshTokenService(refreshTokenRepo);
    }

    @Test
    void rejectsARevokedToken() {
        RefreshToken token = RefreshToken.builder()
                .token("abc")
                .revoked(true)
                .expiresAt(LocalDateTime.now().plusDays(1))
                .build();
        when(refreshTokenRepo.findByToken("abc")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> refreshTokenService.validateRefreshToken("abc"))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void rejectsAnExpiredToken() {
        RefreshToken token = RefreshToken.builder()
                .token("abc")
                .revoked(false)
                .expiresAt(LocalDateTime.now().minusDays(1))
                .build();
        when(refreshTokenRepo.findByToken("abc")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> refreshTokenService.validateRefreshToken("abc"))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void acceptsAValidToken() {
        RefreshToken token = RefreshToken.builder()
                .token("abc")
                .revoked(false)
                .expiresAt(LocalDateTime.now().plusDays(1))
                .build();
        when(refreshTokenRepo.findByToken("abc")).thenReturn(Optional.of(token));

        RefreshToken result = refreshTokenService.validateRefreshToken("abc");

        assertThat(result).isEqualTo(token);
    }

    @Test
    void generatingATokenReusesTheExistingRowForThatUser() {
        User user = User.builder().username("keshara").build();
        RefreshToken existing = RefreshToken.builder().token("old-token").user(user).revoked(true).build();

        when(refreshTokenRepo.findByUser(user)).thenReturn(Optional.of(existing));
        when(refreshTokenRepo.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        RefreshToken result = refreshTokenService.generateRefreshToken(user);

        // same row reused (not a new one), but refreshed to be valid again
        assertThat(result).isSameAs(existing);
        assertThat(result.getToken()).isNotEqualTo("old-token");
        assertThat(result.isRevoked()).isFalse();
    }

    @Test
    void generatingATokenCreatesANewRowWhenUserHasNone() {
        User user = User.builder().username("keshara").build();

        when(refreshTokenRepo.findByUser(user)).thenReturn(Optional.empty());
        when(refreshTokenRepo.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        RefreshToken result = refreshTokenService.generateRefreshToken(user);

        assertThat(result.getUser()).isEqualTo(user);
        assertThat(result.isRevoked()).isFalse();
    }
}
