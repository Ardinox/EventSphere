package com.api.eventsphere.user.dto.response;

public record LoginResponse(
        Long id,
        String fullName,
        String email,
        String message
) {
}
