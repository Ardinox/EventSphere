package com.api.eventsphere.event.repositories;

import com.api.eventsphere.event.entity.EventRegistration;
import com.api.eventsphere.event.enums.RegistrationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EventRegistrationRepository
        extends JpaRepository<EventRegistration, Long> {

    Optional<EventRegistration> findByEventIdAndUserId(
            Long eventId,
            Long userId
    );

    List<EventRegistration> findByEventId(Long eventId);

    List<EventRegistration> findByEventIdAndRegistrationStatus(
            Long eventId,
            RegistrationStatus status
    );

    boolean existsByEventIdAndUserIdAndRegistrationStatus(
            Long eventId,
            Long userId,
            RegistrationStatus status
    );

    long countByEventIdAndRegistrationStatus(
            Long eventId,
            RegistrationStatus status
    );
}
