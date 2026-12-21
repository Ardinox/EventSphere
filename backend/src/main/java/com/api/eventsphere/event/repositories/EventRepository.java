
package com.api.eventsphere.event.repositories;

import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.enums.EventStatus;

import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EventRepository extends JpaRepository<Event, Long> {

    List<Event> findByTitle(String title);

    List<Event> findByStatus(EventStatus status);

    List<Event> findByTitleContainingIgnoreCase(String title);
}
