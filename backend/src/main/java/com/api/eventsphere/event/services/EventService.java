package com.api.eventsphere.event.services;

import com.api.eventsphere.event.dto.request.*;
import com.api.eventsphere.event.dto.response.EventResponse;

import java.util.List;

public interface EventService {
    EventResponse createEvent(CreateEventRequest request);

    List<EventResponse> getAllEvents();

    EventResponse getEventById(Long id);

    EventResponse updateEvent(Long id, UpdateEventRequest request);

    void deleteEvent(Long id);
}
