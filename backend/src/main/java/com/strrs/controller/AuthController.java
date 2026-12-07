package com.strrs.controller;

import com.strrs.dto.AuthDtos.AuthResponse;
import com.strrs.dto.AuthDtos.LoginRequest;
import com.strrs.dto.AuthDtos.RefreshRequest;
import com.strrs.dto.AuthDtos.RegisterRequest;
import com.strrs.dto.CommonDtos.MessageResponse;
import com.strrs.service.AuthResult;
import com.strrs.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    public static final String REFRESH_COOKIE = "strrs_refresh";

    private final AuthService authService;
    private final long refreshDays;

    public AuthController(AuthService authService,
                          @org.springframework.beans.factory.annotation.Value("${strrs.jwt.refresh-token-days:7}")
                          long refreshDays) {
        this.authService = authService;
        this.refreshDays = refreshDays;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request,
                                                 HttpServletRequest httpRequest) {
        AuthResult result = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.SET_COOKIE, refreshCookie(result.refreshToken(), httpRequest).build().toString())
                .body(result.response());
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request,
                                              HttpServletRequest httpRequest) {
        AuthResult result = authService.login(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(result.refreshToken(), httpRequest).build().toString())
                .body(result.response());
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String cookieToken,
            @RequestBody(required = false) RefreshRequest body,
            HttpServletRequest httpRequest) {
        String token = cookieToken;
        if ((token == null || token.isBlank()) && body != null) {
            token = body.refreshToken();
        }
        AuthResult result = authService.refresh(token);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(result.refreshToken(), httpRequest).build().toString())
                .body(result.response());
    }

    @PostMapping("/logout")
    public ResponseEntity<MessageResponse> logout(HttpServletRequest httpRequest) {
        ResponseCookie cleared = refreshCookie("", httpRequest)
                .maxAge(Duration.ZERO)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cleared.toString())
                .body(new MessageResponse("Signed out successfully"));
    }

    private ResponseCookie.ResponseCookieBuilder refreshCookie(String token, HttpServletRequest request) {
        return ResponseCookie.from(REFRESH_COOKIE, token)
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Strict")
                .path("/api/auth")
                .maxAge(Duration.ofDays(refreshDays));
    }
}
