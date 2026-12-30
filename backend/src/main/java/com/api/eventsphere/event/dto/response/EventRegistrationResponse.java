package com.api.eventsphere.event.dto.response;

import com.api.eventsphere.event.enums.RegistrationStatus;
import com.api.eventsphere.event.enums.VerificationStatus;

import java.time.LocalDateTime;

public record EventRegistrationResponse(
        Long id,
        Long eventId,
        String eventTitle,
        Long userId,
        String attendeeName,
        String attendeeEmail,
        RegistrationStatus registrationStatus,
        VerificationStatus verificationStatus,
        LocalDateTime registeredAt
) {}
