package com.api.eventsphere.event.repositories;

import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventAccessCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EventAccessCodeRepository extends JpaRepository<EventAccessCode, Long> {
    Optional<EventAccessCode> findByCodeAndActiveTrue(String code);

    Optional<EventAccessCode> findByEventIdAndActiveTrue(Long eventId);

    boolean existsByCode( String code);
}
