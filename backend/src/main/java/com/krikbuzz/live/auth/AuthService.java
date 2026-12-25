package com.krikbuzz.live.auth;

import com.krikbuzz.live.auth.AuthDtos.AuthResponse;
import com.krikbuzz.live.auth.AuthDtos.LoginRequest;
import com.krikbuzz.live.auth.AuthDtos.SignupRequest;
import com.krikbuzz.live.exception.DuplicateEmailException;
import com.krikbuzz.live.exception.InvalidCredentialsException;
import com.krikbuzz.live.exception.ValidationException;
import com.krikbuzz.live.user.Role;
import com.krikbuzz.live.user.User;
import com.krikbuzz.live.user.UserDto;
import com.krikbuzz.live.user.UserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    @Transactional
    public AuthResponse signup(SignupRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        String trimmedName = request.name().trim();
        if (trimmedName.isEmpty()) {
            throw new ValidationException("INVALID_NAME", "Name must not be blank");
        }
        if (request.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new ValidationException("INVALID_PASSWORD", "Password must not exceed 72 UTF-8 bytes");
        }
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateEmailException(normalizedEmail);
        }

        String hash = passwordEncoder.encode(request.password());
        User user = new User(
                UUID.randomUUID(),
                normalizedEmail,
                trimmedName,
                hash,
                Role.FAN,
                clock.instant()
        );

        try {
            User saved = userRepository.saveAndFlush(user);
            String token = jwtService.generateToken(saved);
            return new AuthResponse(token, UserDto.from(saved));
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateEmailException(normalizedEmail);
        }
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        String token = jwtService.generateToken(user);
        return new AuthResponse(token, UserDto.from(user));
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
