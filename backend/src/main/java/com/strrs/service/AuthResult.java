package com.strrs.service;

import com.strrs.dto.AuthDtos.AuthResponse;

public record AuthResult(AuthResponse response, String refreshToken) {
}
