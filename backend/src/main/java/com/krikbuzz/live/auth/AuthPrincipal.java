package com.krikbuzz.live.auth;

import com.krikbuzz.live.user.Role;
import java.util.UUID;

public record AuthPrincipal(
        UUID userId,
        String email,
        Role role
) {
}
