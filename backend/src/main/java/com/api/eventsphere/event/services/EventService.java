package com.api.eventsphere.event.services;

import com.api.eventsphere.event.dto.request.*;
import com.api.eventsphere.event.dto.response.EventResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface EventService {
    EventResponse createEvent(CreateEventRequest request);

    Page<EventResponse> getAllEvents(Pageable pageable);

    EventResponse getEventById(Long id);

    EventResponse updateEvent(Long id, UpdateEventRequest request);

    void deleteEvent(Long id);

    EventResponse publishEvent(Long id);
}
