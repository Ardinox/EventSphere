package com.api.eventsphere.event.repositories;

import com.api.eventsphere.event.entity.EventOrganiserEntity;
import com.api.eventsphere.event.enums.OrganiserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface EventOrganizerRepository extends JpaRepository<EventOrganiserEntity, Long> {
    Optional<EventOrganiserEntity> findByEventIdAndUserId(Long eventId, Long userId);

    boolean existsByEventIdAndUserId(Long eventId, Long userId);

    List<EventOrganiserEntity> findByEventId(Long eventId);

    List<EventOrganiserEntity> findByUserId(Long userId);

    boolean existsByEventIdAndUserIdAndRole(
            Long eventId,
            Long userId,
            OrganiserRole role
    );
}
