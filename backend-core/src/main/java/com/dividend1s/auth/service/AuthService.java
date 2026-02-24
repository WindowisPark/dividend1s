package com.dividend1s.auth.service;

import com.dividend1s.auth.dto.AuthResponse;
import com.dividend1s.auth.dto.LoginRequest;
import com.dividend1s.auth.dto.SignupRequest;
import com.dividend1s.auth.entity.User;
import com.dividend1s.auth.jwt.JwtTokenProvider;
import com.dividend1s.auth.repository.UserRepository;
import com.dividend1s.common.exception.BusinessException;
import com.dividend1s.common.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    @Value("${jwt.expiration-ms}")
    private long expirationMs;

    @Transactional
    public AuthResponse signup(SignupRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }

        User user = User.builder()
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .name(request.name())
                .companyName(request.companyName())
                .build();

        userRepository.save(user);

        String token = jwtTokenProvider.generate(user.getId(), user.getEmail());
        return new AuthResponse(user.getId(), token, expirationMs / 1000);
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

        if (!user.isActive()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        String token = jwtTokenProvider.generate(user.getId(), user.getEmail());
        return new AuthResponse(user.getId(), token, expirationMs / 1000);
    }
}
