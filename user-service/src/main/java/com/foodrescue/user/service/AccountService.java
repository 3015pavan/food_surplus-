package com.foodrescue.user.service;

import com.foodrescue.user.dto.LoginRequest;
import com.foodrescue.user.dto.RegisterRequest;
import com.foodrescue.user.dto.TokenResponse;
import com.foodrescue.user.dto.UpdateProfileRequest;
import com.foodrescue.user.dto.UserSummary;
import com.foodrescue.user.exception.ApiException;
import com.foodrescue.user.model.Role;
import com.foodrescue.user.model.User;
import com.foodrescue.user.repository.UserRepository;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;

    public AccountService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
    }

    @Transactional
    public UserSummary register(RegisterRequest request) {
        if (request.role() == Role.ADMIN) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Public registration cannot create ADMIN accounts");
        }
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        User user = new User(
                request.name().trim(),
                email,
                passwordEncoder.encode(request.password()),
                request.role(),
                request.city().trim(),
                clean(request.restaurantName()),
                clean(request.address()));
        return toSummary(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(normalizeEmail(request.email()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        return new TokenResponse(
                jwtTokenService.createToken(user),
                "Bearer",
                jwtTokenService.getExpirationSeconds(),
                toSummary(user));
    }

    @Transactional(readOnly = true)
    public UserSummary getById(UUID id) {
        return userRepository.findById(id)
                .map(AccountService::toSummary)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
    }

    @Transactional
    public UserSummary updateProfile(UUID id, UpdateProfileRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        user.updateProfile(
                request.name().trim(),
                request.city().trim(),
                clean(request.restaurantName()),
                clean(request.address()));
        return toSummary(user);
    }

    private static UserSummary toSummary(User user) {
        return new UserSummary(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getCity(),
                user.getRestaurantName(),
                user.getAddress(),
                user.getCreatedAt());
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
