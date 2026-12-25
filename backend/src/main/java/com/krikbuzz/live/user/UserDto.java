package com.krikbuzz.live.user;

import java.util.UUID;

public record UserDto(
        UUID id,
        String email,
        String name,
        Role role
) {
    public static UserDto from(User user) {
        return new UserDto(user.getId(), user.getEmail(), user.getName(), user.getRole());
    }
}
