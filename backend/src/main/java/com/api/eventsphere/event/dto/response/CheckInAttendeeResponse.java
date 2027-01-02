package com.api.eventsphere.event.dto.response;

import com.api.eventsphere.event.enums.RegistrationStatus;
import com.api.eventsphere.event.enums.VerificationStatus;

public record CheckInAttendeeResponse(
        Long registrationId,
        String attendeeName,
        RegistrationStatus registrationStatus,
        VerificationStatus verificationStatus
) {}
