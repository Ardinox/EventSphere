package com.api.eventsphere.event.services;

import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.event.dto.request.CreateEventRequest;
import com.api.eventsphere.event.dto.request.UpdateEventRequest;
import com.api.eventsphere.event.dto.response.EventResponse;
import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.repositories.EventOrganizerRepository;
import com.api.eventsphere.event.repositories.EventRepository;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class EventServiceImplementTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private EventOrganizerRepository eventOrganizerRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private EventServiceImplement eventService;

    @AfterEach
    void tearDown() {
        // Always clear SecurityContext so auth state doesn't leak between tests
        SecurityContextHolder.clearContext();
    }

    @Test
    void createEvent_shouldReturnCreatedEvent() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);

        CreateEventRequest request = new CreateEventRequest(
                "Tech Conference",
                "A technology conference",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 17, 0),
                "Auditorium, New Administrative Building",
                500
        );

        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> {
            Event event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        EventResponse response = eventService.createEvent(request);

        assertNotNull(response);
        assertEquals(1L, response.id());
        assertEquals("Tech Conference", response.title());
        assertEquals(500, response.capacity());
        assertEquals(EventStatus.DRAFT, response.status());

        verify(userRepository).findByEmail("owner@example.com");
        verify(eventRepository, times(1)).save(any(Event.class));
    }

    @Test
    void createEvent_shouldThrowExceptionWhenEndTimeIsBeforeStartTime() {
        CreateEventRequest request = new CreateEventRequest(
                "Tech Conference",
                "A technology conference",
                LocalDateTime.of(2027, 8, 15, 17, 0),
                LocalDateTime.of(2027, 8, 15, 10, 0),
                "Auditorium, New Administrative Building",
                500
        );

        assertThrows(IllegalArgumentException.class, () -> eventService.createEvent(request));
        verifyNoInteractions(eventRepository, userRepository);
    }

    @Test
    void getAllEvents_shouldReturnAllEvents() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        Event event1 = createSampleEvent(1L, "Tech Conference", owner);
        Event event2 = createSampleEvent(2L, "Developer Meetup", owner);

        Pageable pageable = PageRequest.of(0, 10);
        Page<Event> eventPage = new PageImpl<>(List.of(event1, event2), pageable, 2);

        when(eventRepository.findAll(pageable)).thenReturn(eventPage);

        Page<EventResponse> responses = eventService.getAllEvents(pageable);

        assertEquals(2, responses.getContent().size());
        assertEquals(2, responses.getTotalElements());
        assertEquals(1, responses.getTotalPages());
        assertEquals("Tech Conference", responses.getContent().getFirst().title());

        verify(eventRepository).findAll(pageable);
    }

    @Test
    void getEventById_shouldReturnEventWhenIdExists() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        Event event = createSampleEvent(1L, "Tech Conference", owner);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));

        EventResponse response = eventService.getEventById(1L);

        assertNotNull(response);
        assertEquals(1L, response.id());
        assertEquals("Tech Conference", response.title());
        verify(eventRepository).findById(1L);
    }

    @Test
    void getEventById_shouldThrowExceptionWhenEventNotFound() {
        when(eventRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> eventService.getEventById(999L)
        );
        verify(eventRepository).findById(999L);
    }

    @Test
    void updateEvent_shouldUpdateExistingEvent() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);
        Event existingEvent = createSampleEvent(1L, "Old Titles", owner);

        UpdateEventRequest request = new UpdateEventRequest(
                "Updated title",
                "Updated description",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 18, 0),
                "Kolkata",
                600
        );

        when(eventRepository.findById(1L)).thenReturn(Optional.of(existingEvent));
        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EventResponse response = eventService.updateEvent(1L, request);

        assertEquals("Updated title", response.title());
        assertEquals("Updated description", response.description());
        assertEquals("Kolkata", response.venue());
        assertEquals(600, response.capacity());

        verify(eventRepository).findById(1L);
        verify(eventRepository).save(existingEvent);
    }

    @Test
    void updateEvent_shouldThrowExceptionWhenEventDoesNotExist() {
        UpdateEventRequest request = new UpdateEventRequest(
                "Updated title",
                "Updated description",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 18, 0),
                "Kolkata",
                600
        );

        when(eventRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> eventService.updateEvent(999L, request)
        );

        verify(eventRepository).findById(999L);
        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void updateEvent_shouldThrowAccessDeniedWhenUserIsNotOwner() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        AppUser otherUser = createSampleUser(2L, "other@example.com");
        mockAuthenticatedUser(otherUser);

        Event existingEvent = createSampleEvent(1L, "Old Title", owner);
        UpdateEventRequest request = new UpdateEventRequest(
                "Updated title",
                "Updated description",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 18, 0),
                "Kolkata",
                600
        );

        when(eventRepository.findById(1L)).thenReturn(Optional.of(existingEvent));

        assertThrows(AccessDeniedException.class, () -> eventService.updateEvent(1L, request));
        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void deleteEvent_shouldDeleteWhenEventExistsAndUserIsOwner() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);
        Event event = createSampleEvent(1L, "Tech Conference", owner);

        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));

        eventService.deleteEvent(1L);

        verify(eventRepository).findById(1L);
        verify(eventRepository).deleteById(1L);
    }

    @Test
    void deleteEvent_shouldThrowExceptionWhenEventDoesNotExist() {
        when(eventRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> eventService.deleteEvent(999L)
        );

        verify(eventRepository).findById(999L);
        verify(eventRepository, never()).deleteById(anyLong());
    }

    @Test
    void deleteEvent_shouldThrowAccessDeniedWhenUserIsNotOwner() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        AppUser otherUser = createSampleUser(2L, "other@example.com");
        mockAuthenticatedUser(otherUser);

        Event event = createSampleEvent(1L, "Tech Conference", owner);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));

        assertThrows(AccessDeniedException.class, () -> eventService.deleteEvent(1L));
        verify(eventRepository, never()).deleteById(anyLong());
    }

    @Test
    void publishEvent_shouldPublishEvent() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);
        Event event = createSampleEvent(1L, "Tech Conference", owner);

        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EventResponse response = eventService.publishEvent(1L);

        assertEquals(EventStatus.PUBLISHED, response.status());
        verify(eventRepository).findById(1L);
        verify(eventRepository).save(event);
    }

    @Test
    void publishEvent_shouldThrowExceptionWhenEventDoesNotExist() {
        when(eventRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> eventService.publishEvent(999L)
        );
        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void publishEvent_shouldThrowExceptionWhenEventAlreadyPublished() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);
        Event event = createSampleEvent(1L, "Tech Conference", owner);
        event.setStatus(EventStatus.PUBLISHED);

        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));

        assertThrows(IllegalStateException.class, () -> eventService.publishEvent(1L));
        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void searchEvents_shouldReturnMatchingEvents() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        Event event = createSampleEvent(1L, "Tech Conference", owner);
        event.setStatus(EventStatus.PUBLISHED);

        Pageable pageable = PageRequest.of(0, 10);
        Page<Event> eventPage = new PageImpl<>(List.of(event), pageable, 1);

        when(eventRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(eventPage);

        Page<EventResponse> responses = eventService.searchEvents("tech", EventStatus.PUBLISHED, pageable);

        assertEquals(1, responses.getContent().size());
        assertEquals("Tech Conference", responses.getContent().getFirst().title());
        verify(eventRepository).findAll(any(Specification.class), eq(pageable));
    }

    private void mockAuthenticatedUser(AppUser user) {
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                user.getEmail(),
                null,
                List.of()
        );
        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(authentication);
        SecurityContextHolder.setContext(securityContext);

        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
    }

    private AppUser createSampleUser(Long id, String email) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setEmail(email);
        return user;
    }

    private Event createSampleEvent(Long id, String title, AppUser createdBy) {
        Event event = new Event();
        event.setId(id);
        event.setTitle(title);
        event.setDescription("Sample description");
        event.setStartDateTime(LocalDateTime.of(2027, 8, 15, 10, 0));
        event.setEndDateTime(LocalDateTime.of(2027, 8, 15, 17, 0));
        event.setVenue("Delhi");
        event.setCapacity(500);
        event.setStatus(EventStatus.DRAFT);
        event.setCreatedBy(createdBy);
        return event;
    }
}