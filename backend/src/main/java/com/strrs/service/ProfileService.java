package com.strrs.service;

import com.strrs.dto.AuthDtos.PasswordChangeRequest;
import com.strrs.dto.AuthDtos.ProfileResponse;
import com.strrs.dto.AuthDtos.ProfileUpdateRequest;
import com.strrs.entity.User;
import com.strrs.exception.BadRequestException;
import com.strrs.exception.DuplicateResourceException;
import com.strrs.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class ProfileService {

    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public ProfileService(CurrentUserService currentUserService,
                          UserRepository userRepository,
                          PasswordEncoder passwordEncoder) {
        this.currentUserService = currentUserService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public ProfileResponse getProfile() {
        return toResponse(currentUserService.requireUser());
    }

    @Transactional
    public ProfileResponse update(ProfileUpdateRequest request) {
        User user = currentUserService.requireUser();
        String email = request.email().trim().toLowerCase();
        userRepository.findByEmailIgnoreCase(email)
                .filter(other -> !other.getId().equals(user.getId()))
                .ifPresent(other -> {
                    throw new DuplicateResourceException("This email is already in use");
                });
        user.setName(request.name().trim());
        user.setEmail(email);
        if (request.preferredLanguage() != null && !request.preferredLanguage().isBlank()) {
            user.setPreferredLanguage(request.preferredLanguage().trim());
        }
        return toResponse(userRepository.save(user));
    }

    @Transactional
    public void changePassword(PasswordChangeRequest request) {
        User user = currentUserService.requireUser();
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect");
        }
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new BadRequestException("New passwords do not match");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BadRequestException("New password must be different from the current password");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    private ProfileResponse toResponse(User user) {
        return new ProfileResponse(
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
