package com.ksr.krc_pos_backend.service;

import com.ksr.krc_pos_backend.dto.AuthResponseDto;
import com.ksr.krc_pos_backend.dto.UserRequestDto;
import com.ksr.krc_pos_backend.model.RefreshToken;
import com.ksr.krc_pos_backend.model.User;
import com.ksr.krc_pos_backend.repo.RefreshTokenRepo;
import com.ksr.krc_pos_backend.repo.UserRepo;
import com.ksr.krc_pos_backend.security.JwtService;
import com.ksr.krc_pos_backend.security.RefreshTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepo userRepo;
    @Mock
    private PasswordEncoder encoder;
    @Mock
    private AuthenticationManager authManager;
    @Mock
    private RefreshTokenService refreshTokenService;
    @Mock
    private JwtService jwtService;
    @Mock
    private RefreshTokenRepo refreshTokenRepo;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepo, encoder, authManager, refreshTokenService,
                jwtService, refreshTokenRepo);
    }

    @Test
    void loginReturnsAccessAndRefreshTokensForTheAuthenticatedUser() {
        User user = User.builder().username("keshara").password("hashed").build();
        UserRequestDto req = UserRequestDto.builder().username("keshara").password("plain").build();

        when(userRepo.findByUsername("keshara")).thenReturn(Optional.of(user));
        when(jwtService.generateToken(any())).thenReturn("access-token-123");
        when(refreshTokenService.generateRefreshToken(user))
                .thenReturn(RefreshToken.builder().token("refresh-token-456").build());

        AuthResponseDto response = userService.login(req);

        assertThat(response.getAccessToken()).isEqualTo("access-token-123");
        assertThat(response.getRefreshToken()).isEqualTo("refresh-token-456");
        assertThat(response.getUser().getUsername()).isEqualTo("keshara");
        // the password must actually be checked, not skipped
        verify(authManager).authenticate(any());
    }

    @Test
    void refreshingATokenIssuesANewAccessAndRefreshToken() {
        User user = User.builder().username("keshara").password("hashed").build();
        RefreshToken oldToken = RefreshToken.builder().token("old-refresh").user(user).build();

        when(refreshTokenService.validateRefreshToken("old-refresh")).thenReturn(oldToken);
        when(jwtService.generateToken(any())).thenReturn("new-access-token");
        when(refreshTokenService.generateRefreshToken(user))
                .thenReturn(RefreshToken.builder().token("new-refresh-token").build());

        AuthResponseDto response = userService.validateRefreshToken("old-refresh");

        assertThat(response.getAccessToken()).isEqualTo("new-access-token");
        assertThat(response.getRefreshToken()).isEqualTo("new-refresh-token");
        assertThat(response.getUser().getUsername()).isEqualTo("keshara");
    }
}
