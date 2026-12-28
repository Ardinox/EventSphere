package com.api.eventsphere.event.dto.response;

import com.api.eventsphere.event.enums.EventVisibility;

import java.time.LocalDateTime;

public record EventJoinPreviewResponse(
        String title,
        String description,
        LocalDateTime startDateTime,
        LocalDateTime endDateTime,
        String venue,
        EventVisibility visibility
) {
}
