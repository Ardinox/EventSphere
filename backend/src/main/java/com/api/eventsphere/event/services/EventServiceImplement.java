package com.api.eventsphere.event.services;

import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.event.dto.request.*;
import com.api.eventsphere.event.dto.response.EventResponse;
import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventOrganiserEntity;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.enums.OrganiserRole;
import com.api.eventsphere.event.repositories.EventOrganizerRepository;
import com.api.eventsphere.event.repositories.EventRepository;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class EventServiceImplement implements EventService {

    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final EventOrganizerRepository eventOrganizerRepository;

    public EventServiceImplement(EventRepository eventRepository, UserRepository userRepository, EventOrganizerRepository eventOrganizerRepository) {

        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.eventOrganizerRepository = eventOrganizerRepository;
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

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        AppUser creator = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        event.setCreatedBy(creator);

        Event savedEvent = eventRepository.save(event);

        EventOrganiserEntity owner = new EventOrganiserEntity();
        owner.setEvent(savedEvent);
        owner.setUser(creator);
        owner.setRole(OrganiserRole.OWNER);
        eventOrganizerRepository.save(owner);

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
                new ResourceNotFoundException("Event not found with ID: " + id));

        AppUser currentUser = getCurrentUser();

        verifyEventOwnership(event, currentUser);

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
        Event event = eventRepository.findById(id)
                .orElseThrow(()->
                    new ResourceNotFoundException("Event not found with ID: " + id)
                );

        AppUser currentUser = getCurrentUser();
        verifyEventOwnership(event, currentUser);

        eventRepository.deleteById(id);
    }

    @Override
    @Transactional
    public EventResponse publishEvent(Long id) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Event not found with ID: " + id)
                );

        AppUser currentUser = getCurrentUser();
        verifyEventOwnership(event, currentUser);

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

    private AppUser getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new IllegalStateException("User is not Authenticated");
        }

        String email = authentication.getName();

        return userRepository.findByEmail(email).orElseThrow(() ->
                new ResourceNotFoundException("Authenticated user not found"));
    }

    private void verifyEventOwnership(Event event, AppUser user) {
        if (event.getCreatedBy() == null || !event.getCreatedBy().getId().equals(user.getId())) {
            throw new AccessDeniedException("You are not authorized to perform this action.");
        }
    }
}
