package com.ksr.krc_pos_backend.controller;

import com.ksr.krc_pos_backend.dto.AuthResponseDto;
import com.ksr.krc_pos_backend.dto.RefreshTokenRequestDto;
import com.ksr.krc_pos_backend.dto.UserRequestDto;
import com.ksr.krc_pos_backend.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @PostMapping("/login")
    public ResponseEntity<AuthResponseDto> login(@Valid @RequestBody UserRequestDto userRequestDto) {
        return new ResponseEntity<>(userService.login(userRequestDto), HttpStatus.OK);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponseDto> validateRefreshToken(@Valid @RequestBody RefreshTokenRequestDto requestDto) {
        return new ResponseEntity<>(userService.validateRefreshToken(requestDto.getRefreshToken()), HttpStatus.OK);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequestDto requestDto) {
        userService.logout(requestDto.getRefreshToken());
        return ResponseEntity.noContent().build();
    }
}
