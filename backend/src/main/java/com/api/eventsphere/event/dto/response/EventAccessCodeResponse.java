package com.api.eventsphere.event.dto.response;

import java.time.LocalDateTime;

public record EventAccessCodeResponse (
        Long eventId,
        String code,
        String shareUrl,
        boolean active,
        LocalDateTime expiresAt
){}
