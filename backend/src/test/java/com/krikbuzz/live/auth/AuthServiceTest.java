package com.krikbuzz.live.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.krikbuzz.live.auth.AuthDtos.LoginRequest;
import com.krikbuzz.live.auth.AuthDtos.SignupRequest;
import com.krikbuzz.live.config.JwtProperties;
import com.krikbuzz.live.exception.DuplicateEmailException;
import com.krikbuzz.live.exception.InvalidCredentialsException;
import com.krikbuzz.live.exception.ValidationException;
import com.krikbuzz.live.user.Role;
import com.krikbuzz.live.user.User;
import com.krikbuzz.live.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;
    private Clock clock;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService(
                new JwtProperties("unit-test-secret-key-at-least-32-bytes-long", 3600, "krikbuzz-live"),
                clock
        );
        jwtService.init();
        authService = new AuthService(userRepository, passwordEncoder, jwtService, clock);
    }

    @Test
    void signupAlwaysAssignsFanNormalizesEmailAndHashesPassword() {
        when(userRepository.existsByEmail("fan@example.test")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = authService.signup(new SignupRequest("  FAN@Example.Test ", "StrongPass123", "Demo Fan"));

        assertThat(response.token()).isNotBlank();
        assertThat(response.user().email()).isEqualTo("fan@example.test");
        assertThat(response.user().role()).isEqualTo(Role.FAN);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getPasswordHash()).isNotEqualTo("StrongPass123");
        assertThat(passwordEncoder.matches("StrongPass123", captor.getValue().getPasswordHash())).isTrue();
    }

    @Test
    void signupRejectsDuplicateEmailAndOversizedUtf8Password() {
        when(userRepository.existsByEmail("fan@example.test")).thenReturn(true);

        assertThatThrownBy(() -> authService.signup(new SignupRequest("fan@example.test", "StrongPass123", "Fan")))
                .isInstanceOf(DuplicateEmailException.class);

        String multiBytePassword = "🔥".repeat(19); // 76 UTF-8 bytes
        assertThatThrownBy(() -> authService.signup(new SignupRequest("new@example.test", multiBytePassword, "Fan")))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = new User(
                UUID.randomUUID(),
                "fan@example.test",
                "Demo Fan",
                passwordEncoder.encode("StrongPass123"),
                Role.FAN,
                clock.instant()
        );
        when(userRepository.findByEmail("fan@example.test")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("fan@example.test", "WrongPassword")))
                .isInstanceOf(InvalidCredentialsException.class);
    }
}
