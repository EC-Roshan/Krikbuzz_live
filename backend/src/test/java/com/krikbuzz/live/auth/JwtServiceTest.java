package com.krikbuzz.live.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krikbuzz.live.config.JwtProperties;
import com.krikbuzz.live.user.Role;
import com.krikbuzz.live.user.User;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String TEST_SECRET = "unit-test-secret-key-at-least-32-bytes-long";

    @Test
    void generatesAndParsesValidToken() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);
        JwtService jwtService = new JwtService(new JwtProperties(TEST_SECRET, 3600, "krikbuzz-live"), clock);
        jwtService.init();

        User user = new User(UUID.randomUUID(), "fan@example.test", "Fan", "hash", Role.FAN, clock.instant());
        String token = jwtService.generateToken(user);

        var parsed = jwtService.parseToken(token);
        assertThat(parsed).isPresent();
        assertThat(parsed.get().userId()).isEqualTo(user.getId());
        assertThat(parsed.get().email()).isEqualTo("fan@example.test");
        assertThat(parsed.get().role()).isEqualTo(Role.FAN);
    }

    @Test
    void rejectsExpiredAndTamperedTokens() {
        Clock issueClock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);
        JwtService issuer = new JwtService(new JwtProperties(TEST_SECRET, 60, "krikbuzz-live"), issueClock);
        issuer.init();

        User user = new User(UUID.randomUUID(), "fan@example.test", "Fan", "hash", Role.FAN, issueClock.instant());
        String token = issuer.generateToken(user);

        Clock expiredClock = Clock.fixed(Instant.parse("2026-12-25T10:05:00Z"), ZoneOffset.UTC);
        JwtService verifier = new JwtService(new JwtProperties(TEST_SECRET, 60, "krikbuzz-live"), expiredClock);
        verifier.init();

        assertThat(verifier.parseToken(token)).isEmpty();
        assertThat(issuer.parseToken(token + "tamper")).isEmpty();
    }

    @Test
    void rejectsShortSecret() {
        Clock clock = Clock.systemUTC();
        JwtService jwtService = new JwtService(new JwtProperties("too-short", 3600, "krikbuzz-live"), clock);
        assertThatThrownBy(jwtService::init)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 UTF-8 bytes");
    }
}
