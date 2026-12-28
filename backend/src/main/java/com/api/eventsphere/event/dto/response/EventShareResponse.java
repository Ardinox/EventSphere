package com.api.eventsphere.event.dto.response;

import java.time.LocalDateTime;

public record EventShareResponse(
        Long eventId,
        String accessCode,
        String shareUrl,
        LocalDateTime expiresAt
) {}
