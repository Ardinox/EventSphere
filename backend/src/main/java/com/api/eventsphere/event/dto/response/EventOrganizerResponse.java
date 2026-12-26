package com.api.eventsphere.event.dto.response;

import com.api.eventsphere.event.enums.OrganiserRole;

import java.time.LocalDateTime;

public record EventOrganizerResponse(
        Long id,
        Long userId,
        String fullName,
        String email,
        OrganiserRole role,
        LocalDateTime createdAt
) {
}
