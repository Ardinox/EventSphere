
package com.api.eventsphere.event.repositories;

import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.enums.EventStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EventRepository extends JpaRepository<Event, Long>, JpaSpecificationExecutor<Event> {

    List<Event> findByTitle(String title);

    List<Event> findByStatus(EventStatus status);

    List<Event> findByTitleContainingIgnoreCase(String title);
}
