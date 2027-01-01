package com.api.eventsphere.event.dto.response;

import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.enums.EventVisibility;
import com.api.eventsphere.event.enums.RegistrationVerificationMode;

import java.time.LocalDateTime;

public record EventResponse(
        Long id,
        String title,
        String description,
        LocalDateTime startDateTime,
        LocalDateTime endDateTime,
        String venue,
        Integer capacity,
        EventStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        EventVisibility visibility,
        RegistrationVerificationMode registrationVerificationMode
) {}
