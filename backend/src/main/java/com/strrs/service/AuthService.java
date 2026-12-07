package com.strrs.service;

import com.strrs.dto.AuthDtos.AuthResponse;
import com.strrs.dto.AuthDtos.LoginRequest;
import com.strrs.dto.AuthDtos.RegisterRequest;
import com.strrs.dto.AuthDtos.UserSummary;
import com.strrs.entity.Role;
import com.strrs.entity.RoleName;
import com.strrs.entity.User;
import com.strrs.exception.BadRequestException;
import com.strrs.exception.DuplicateResourceException;
import com.strrs.exception.UnauthorizedException;
import com.strrs.repository.RoleRepository;
import com.strrs.repository.UserRepository;
import com.strrs.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.transaction.Transactional;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository,
                       RoleRepository roleRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResult register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (!request.password().equals(request.confirmPassword())) {
            throw new BadRequestException("Passwords do not match");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account with this email already exists");
        }
        Role role = roleRepository.findByName(RoleName.USER)
                .orElseThrow(() -> new IllegalStateException("USER role is missing"));

        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(role);
        user.setActive(true);
        user.setPreferredLanguage("en");
        user = userRepository.save(user);
        return issueTokens(user);
    }

    @Transactional
    public AuthResult login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.password()));
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        return issueTokens(user);
    }

    @Transactional
    public AuthResult refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new UnauthorizedException("Refresh token is missing. Please sign in again.");
        }
        try {
            Claims claims = jwtService.parse(refreshToken);
            if (!jwtService.isTokenType(claims, JwtService.TOKEN_TYPE_REFRESH)) {
                throw new UnauthorizedException("Invalid refresh token");
            }
            Long userId = claims.get("uid", Long.class);
            User user = (userId != null
                    ? userRepository.findById(userId)
                    : userRepository.findByEmailIgnoreCase(claims.getSubject()))
                    .orElseThrow(() -> new UnauthorizedException("Account no longer exists"));
            if (!Boolean.TRUE.equals(user.getActive())) {
                throw new UnauthorizedException("This account has been deactivated");
            }
            return issueTokens(user);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new UnauthorizedException("Your session has expired. Please sign in again.");
        }
    }

    private AuthResult issueTokens(User user) {
        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = jwtService.generateRefreshToken(user);
        AuthResponse response = new AuthResponse(
                accessToken,
                "Bearer",
                jwtService.getAccessTtlSeconds(),
                toSummary(user)
        );
        return new AuthResult(response, refreshToken);
    }

    public UserSummary toSummary(User user) {
        return new UserSummary(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole().getName().name(),
                user.getPreferredLanguage(),
                Boolean.TRUE.equals(user.getActive()),
                user.getCreatedAt()
        );
    }
}
