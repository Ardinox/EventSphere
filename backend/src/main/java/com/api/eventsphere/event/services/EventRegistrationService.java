package com.api.eventsphere.event.services;

import com.api.eventsphere.event.dto.response.EventRegistrationResponse;
import com.api.eventsphere.event.enums.VerificationStatus;

import java.util.List;

public interface EventRegistrationService {
    EventRegistrationResponse registerForEvent(Long eventId, String accessCode);

    EventRegistrationResponse getMyRegistration(Long eventId);

    void cancelRegistration(Long eventId);

    List<EventRegistrationResponse> getMyRegistrations(Long eventId);

    EventRegistrationResponse updateVerificationStatus(Long eventId, Long registrationId, VerificationStatus verificationStatus);
}
