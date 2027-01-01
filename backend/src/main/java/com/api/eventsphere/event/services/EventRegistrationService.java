package com.api.eventsphere.event.services;

import com.api.eventsphere.event.dto.response.EventRegistrationResponse;
import com.api.eventsphere.event.enums.RegistrationStatus;
import com.api.eventsphere.event.enums.VerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface EventRegistrationService {
    EventRegistrationResponse registerForEvent(Long eventId, String accessCode);

    EventRegistrationResponse getMyRegistration(Long eventId);

    void cancelRegistration(Long eventId);

    List<EventRegistrationResponse> getMyRegistrations(Long eventId);

    EventRegistrationResponse updateVerificationStatus(Long eventId, Long registrationId, VerificationStatus verificationStatus);

    Page<EventRegistrationResponse> getEventRegistrations(
            Long eventId,
            RegistrationStatus registrationStatus,
            VerificationStatus verificationStatus,
            String search,
            Pageable pageable);
}
