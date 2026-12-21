package com.api.eventsphere.event.services;

import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.event.dto.request.*;
import com.api.eventsphere.event.dto.response.EventResponse;
import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.repositories.EventRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class EventServiceImplement implements EventService {

    private final EventRepository eventRepository;

    public EventServiceImplement(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    @Override
    @Transactional
    public EventResponse createEvent(CreateEventRequest request) {
        validateEventDates(
                request.startDateTime(),
                request.endDateTime()
        );

        Event event = new Event();

        event.setTitle(request.title());
        event.setDescription(request.description());
        event.setStartDateTime(request.startDateTime());
        event.setEndDateTime(request.endDateTime());
        event.setVenue(request.venue());
        event.setCapacity(request.capacity());
        event.setStatus(EventStatus.DRAFT);

        Event savedEvent = eventRepository.save(event);

        return mapToResponse(savedEvent);
    }

    @Override
    public Page<EventResponse> getAllEvents(Pageable pageable) {

        return eventRepository.findAll(pageable)
                .map(this::mapToResponse);
    }

    @Override
    public EventResponse getEventById(Long id) {
        Event event = eventRepository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException("Event not found with ID: " + id)
        );
        return mapToResponse(event);
    }

    @Override
    @Transactional
    public EventResponse updateEvent(Long id, UpdateEventRequest request) {
        validateEventDates(request.startDateTime(), request.endDateTime());

        Event event = eventRepository.findById(id).orElseThrow(() ->
                new RuntimeException("Event not found with ID: " + id));

        event.setTitle(request.title());
        event.setDescription(request.description());
        event.setStartDateTime(request.startDateTime());
        event.setEndDateTime(request.endDateTime());
        event.setVenue(request.venue());
        event.setCapacity(request.capacity());

        Event updatedEvent = eventRepository.save(event);
        return mapToResponse(updatedEvent);
    }

    @Override
    @Transactional
    public void deleteEvent(Long id) {
        if (!eventRepository.existsById(id)) {
            throw new ResourceNotFoundException("Event not found with ID: " + id);
        }
        eventRepository.deleteById(id);
    }

    @Override
    @Transactional
    public EventResponse publishEvent(Long id) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Event not found with ID: " + id)
                );

        if (event.getStatus() != EventStatus.DRAFT) {
            throw new IllegalStateException(
                    "Only draft events can be published"
            );
        }
        event.setStatus(EventStatus.PUBLISHED);
        Event publishedEvent = eventRepository.save(event);
        return mapToResponse(publishedEvent);
    }

    @Override
    public Page<EventResponse> searchEvents(
            String title,
            EventStatus status,
            Pageable pageable
    ) {
        Specification<Event> specification = (
                root,
                query,
                criteriaBuilder
        ) ->
                criteriaBuilder.conjunction();

        if (title != null && !title.isBlank()) {
            String searchTitle = "%" + title.trim().toLowerCase() + "%";

            specification = specification.and(
                    (root, query, criteriaBuilder) ->
                            criteriaBuilder.like(
                                    criteriaBuilder.lower(root.get("title")),
                                    searchTitle
                            )
            );
        }
        if (status != null) {

            specification = specification.and(
                    (root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(
                                    root.get("status"),
                                    status
                            )
            );
        }

        return eventRepository.findAll(specification, pageable)
                .map(this::mapToResponse);
    }

    private void validateEventDates(LocalDateTime startDateTime, LocalDateTime endDateTime) {
        if (!endDateTime.isAfter(startDateTime)) {
            throw new IllegalArgumentException(
                    "Event end time must be after start time"
            );
        }
    }

    private EventResponse mapToResponse(Event event) {
        return new EventResponse(
                event.getId(),
                event.getTitle(),
                event.getDescription(),
                event.getStartDateTime(),
                event.getEndDateTime(),
                event.getVenue(),
                event.getCapacity(),
                event.getStatus(),
                event.getCreatedAt(),
                event.getUpdatedAt()
        );
    }
}
