package com.api.eventsphere.event.services;

import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.event.dto.request.CreateEventRequest;
import com.api.eventsphere.event.dto.request.UpdateEventRequest;
import com.api.eventsphere.event.dto.response.EventResponse;
import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.enums.EventVisibility;
import com.api.eventsphere.event.enums.RegistrationVerificationMode;
import com.api.eventsphere.event.repositories.EventOrganizerRepository;
import com.api.eventsphere.event.repositories.EventRepository;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class EventServiceImplementTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private EventOrganizerRepository eventOrganizerRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EventAccessCodeService accessCodeService;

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
                500,
                EventVisibility.PRIVATE,
                RegistrationVerificationMode.NONE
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
        assertEquals(RegistrationVerificationMode.NONE, response.registrationVerificationMode());

        verify(userRepository).findByEmail("owner@example.com");
        verify(eventRepository, times(1)).save(any(Event.class));
        verify(accessCodeService, times(1)).generateInitialCode(any(Event.class));
    }

    @Test
    void createEvent_shouldDefaultVerificationModeToNoneWhenOmitted() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);

        CreateEventRequest request = new CreateEventRequest(
                "Default Mode Conference",
                "No mode specified",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 17, 0),
                "Auditorium",
                500,
                EventVisibility.PUBLIC,
                null
        );

        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> {
            Event event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        EventResponse response = eventService.createEvent(request);

        ArgumentCaptor<Event> eventCaptor = ArgumentCaptor.forClass(Event.class);
        verify(eventRepository).save(eventCaptor.capture());
        assertEquals(RegistrationVerificationMode.NONE, eventCaptor.getValue().getRegistrationVerificationMode());
        assertEquals(RegistrationVerificationMode.NONE, response.registrationVerificationMode());
    }

    @Test
    void createEvent_shouldSaveExplicitManualVerificationMode() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);

        CreateEventRequest request = new CreateEventRequest(
                "Manual Approval Conference",
                "Requires manual approval",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 17, 0),
                "Auditorium",
                500,
                EventVisibility.PUBLIC,
                RegistrationVerificationMode.MANUAL
        );

        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> {
            Event event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        EventResponse response = eventService.createEvent(request);

        ArgumentCaptor<Event> eventCaptor = ArgumentCaptor.forClass(Event.class);
        verify(eventRepository).save(eventCaptor.capture());
        assertEquals(RegistrationVerificationMode.MANUAL, eventCaptor.getValue().getRegistrationVerificationMode());
        assertEquals(RegistrationVerificationMode.MANUAL, response.registrationVerificationMode());
    }

    @Test
    void createEvent_shouldSaveExplicitPublicVisibility() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);

        CreateEventRequest request = new CreateEventRequest(
                "Public Tech Conference",
                "Open to everyone",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 17, 0),
                "Auditorium",
                500,
                EventVisibility.PUBLIC,
                RegistrationVerificationMode.NONE
        );

        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> {
            Event event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        eventService.createEvent(request);

        ArgumentCaptor<Event> eventCaptor = ArgumentCaptor.forClass(Event.class);
        verify(eventRepository).save(eventCaptor.capture());
        assertEquals(EventVisibility.PUBLIC, eventCaptor.getValue().getVisibility());
    }

    @Test
    void createEvent_shouldSaveExplicitPrivateVisibility() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);

        CreateEventRequest request = new CreateEventRequest(
                "Private Meetup",
                "Invite only",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 17, 0),
                "Room B",
                50,
                EventVisibility.PRIVATE,
                RegistrationVerificationMode.NONE
        );

        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> {
            Event event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        eventService.createEvent(request);

        ArgumentCaptor<Event> eventCaptor = ArgumentCaptor.forClass(Event.class);
        verify(eventRepository).save(eventCaptor.capture());
        assertEquals(EventVisibility.PRIVATE, eventCaptor.getValue().getVisibility());
    }

    @Test
    void createEvent_shouldDefaultToPrivateWhenVisibilityIsOmitted() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);

        CreateEventRequest request = new CreateEventRequest(
                "Default Visibility Event",
                "No visibility specified",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 17, 0),
                "Room C",
                100,
                null,
                null
        );

        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> {
            Event event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        eventService.createEvent(request);

        ArgumentCaptor<Event> eventCaptor = ArgumentCaptor.forClass(Event.class);
        verify(eventRepository).save(eventCaptor.capture());
        assertEquals(EventVisibility.PRIVATE, eventCaptor.getValue().getVisibility());
    }

    @Test
    void createEvent_shouldThrowExceptionWhenEndTimeIsBeforeStartTime() {
        CreateEventRequest request = new CreateEventRequest(
                "Tech Conference",
                "A technology conference",
                LocalDateTime.of(2027, 8, 15, 17, 0),
                LocalDateTime.of(2027, 8, 15, 10, 0),
                "Auditorium, New Administrative Building",
                500,
                EventVisibility.PRIVATE,
                RegistrationVerificationMode.NONE
        );

        assertThrows(IllegalArgumentException.class, () -> eventService.createEvent(request));
        verifyNoInteractions(eventRepository, userRepository);
    }

    @Test
    void getAllEvents_shouldReturnOnlyPublicEvents() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        Event publicEvent = createSampleEvent(1L, "Tech Conference", owner);
        publicEvent.setVisibility(EventVisibility.PUBLIC);

        Pageable pageable = PageRequest.of(0, 10);
        Page<Event> eventPage = new PageImpl<>(List.of(publicEvent), pageable, 1);

        when(eventRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(eventPage);

        Page<EventResponse> responses = eventService.getAllEvents(pageable);

        assertEquals(1, responses.getContent().size());
        assertEquals(1, responses.getTotalElements());
        assertEquals("Tech Conference", responses.getContent().getFirst().title());
        assertEquals(EventVisibility.PUBLIC, responses.getContent().getFirst().visibility());

        verify(eventRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    void getEventById_anonymousUserRequestsPublicEvent_shouldReturnEvent() {
        mockAnonymousUser();
        AppUser owner = createSampleUser(1L, "owner@example.com");
        Event event = createSampleEvent(1L, "Public Tech Conference", owner);
        event.setVisibility(EventVisibility.PUBLIC);

        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));

        EventResponse response = eventService.getEventById(1L);

        assertNotNull(response);
        assertEquals(1L, response.id());
        assertEquals("Public Tech Conference", response.title());
        assertEquals(EventVisibility.PUBLIC, response.visibility());
        verify(eventRepository).findById(1L);
        verifyNoInteractions(userRepository, eventOrganizerRepository);
    }

    @Test
    void getEventById_anonymousUserRequestsPrivateEvent_shouldThrowAccessDenied() {
        mockAnonymousUser();
        AppUser owner = createSampleUser(1L, "owner@example.com");
        Event privateEvent = createSampleEvent(1L, "Private Event", owner);
        privateEvent.setVisibility(EventVisibility.PRIVATE);

        when(eventRepository.findById(1L)).thenReturn(Optional.of(privateEvent));

        assertThrows(AccessDeniedException.class, () -> eventService.getEventById(1L));
        verifyNoInteractions(userRepository, eventOrganizerRepository);
    }

    @Test
    void getEventById_unrelatedUserRequestsPrivateEvent_shouldThrowAccessDenied() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        AppUser otherUser = createSampleUser(2L, "other@example.com");
        mockAuthenticatedUser(otherUser);

        Event privateEvent = createSampleEvent(1L, "Private Event", owner);
        privateEvent.setVisibility(EventVisibility.PRIVATE);

        when(eventRepository.findById(1L)).thenReturn(Optional.of(privateEvent));
        when(eventOrganizerRepository.existsByEventIdAndUserId(1L, 2L)).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> eventService.getEventById(1L));
        verify(eventOrganizerRepository).existsByEventIdAndUserId(1L, 2L);
    }

    @Test
    void getEventById_ownerRequestsPrivateEvent_shouldReturnEvent() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);

        Event privateEvent = createSampleEvent(1L, "Owner Private Event", owner);
        privateEvent.setVisibility(EventVisibility.PRIVATE);

        when(eventRepository.findById(1L)).thenReturn(Optional.of(privateEvent));
        when(eventOrganizerRepository.existsByEventIdAndUserId(1L, 1L)).thenReturn(true);

        EventResponse response = eventService.getEventById(1L);

        assertNotNull(response);
        assertEquals(1L, response.id());
        assertEquals("Owner Private Event", response.title());
        verify(eventOrganizerRepository).existsByEventIdAndUserId(1L, 1L);
    }

    @Test
    void getEventById_registeredOrganiserRequestsPrivateEvent_shouldReturnEvent() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        AppUser organiser = createSampleUser(3L, "organiser@example.com");
        mockAuthenticatedUser(organiser);

        Event privateEvent = createSampleEvent(1L, "Team Private Event", owner);
        privateEvent.setVisibility(EventVisibility.PRIVATE);

        when(eventRepository.findById(1L)).thenReturn(Optional.of(privateEvent));
        when(eventOrganizerRepository.existsByEventIdAndUserId(1L, 3L)).thenReturn(true);

        EventResponse response = eventService.getEventById(1L);

        assertNotNull(response);
        assertEquals(1L, response.id());
        assertEquals("Team Private Event", response.title());
        verify(eventOrganizerRepository).existsByEventIdAndUserId(1L, 3L);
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
                600,
                null,
                null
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
    void updateEvent_shouldUpdateVerificationModeToManual() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);
        Event existingEvent = createSampleEvent(1L, "Old Title", owner);
        existingEvent.setRegistrationVerificationMode(RegistrationVerificationMode.NONE);

        UpdateEventRequest request = new UpdateEventRequest(
                "Old Title",
                "Now manual",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 18, 0),
                "Kolkata",
                600,
                null,
                RegistrationVerificationMode.MANUAL
        );

        when(eventRepository.findById(1L)).thenReturn(Optional.of(existingEvent));
        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EventResponse response = eventService.updateEvent(1L, request);

        assertEquals(RegistrationVerificationMode.MANUAL, existingEvent.getRegistrationVerificationMode());
        assertEquals(RegistrationVerificationMode.MANUAL, response.registrationVerificationMode());
        verify(eventRepository).save(existingEvent);
    }

    @Test
    void updateEvent_shouldRetainExistingVerificationModeWhenNull() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);
        Event existingEvent = createSampleEvent(1L, "Old Title", owner);
        existingEvent.setRegistrationVerificationMode(RegistrationVerificationMode.MANUAL);

        UpdateEventRequest request = new UpdateEventRequest(
                "Updated title",
                "Mode omitted",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 18, 0),
                "Kolkata",
                600,
                null,
                null
        );

        when(eventRepository.findById(1L)).thenReturn(Optional.of(existingEvent));
        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EventResponse response = eventService.updateEvent(1L, request);

        assertEquals(RegistrationVerificationMode.MANUAL, existingEvent.getRegistrationVerificationMode());
        assertEquals(RegistrationVerificationMode.MANUAL, response.registrationVerificationMode());
        verify(eventRepository).save(existingEvent);
    }

    @Test
    void updateEvent_shouldUpdateVisibilityFromPrivateToPublic() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);
        Event existingEvent = createSampleEvent(1L, "Private Event", owner);
        existingEvent.setVisibility(EventVisibility.PRIVATE);

        UpdateEventRequest request = new UpdateEventRequest(
                "Private Event",
                "Now public",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 18, 0),
                "Kolkata",
                600,
                EventVisibility.PUBLIC,
                null
        );

        when(eventRepository.findById(1L)).thenReturn(Optional.of(existingEvent));
        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> invocation.getArgument(0));

        eventService.updateEvent(1L, request);

        assertEquals(EventVisibility.PUBLIC, existingEvent.getVisibility());
        verify(eventRepository).save(existingEvent);
    }

    @Test
    void updateEvent_shouldUpdateVisibilityFromPublicToPrivate() {
        AppUser owner = createSampleUser(1L, "owner@example.com");
        mockAuthenticatedUser(owner);
        Event existingEvent = createSampleEvent(1L, "Public Event", owner);
        existingEvent.setVisibility(EventVisibility.PUBLIC);

        UpdateEventRequest request = new UpdateEventRequest(
                "Public Event",
                "Now private",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 18, 0),
                "Kolkata",
                600,
                EventVisibility.PRIVATE,
                null
        );

        when(eventRepository.findById(1L)).thenReturn(Optional.of(existingEvent));
        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> invocation.getArgument(0));

        eventService.updateEvent(1L, request);

        assertEquals(EventVisibility.PRIVATE, existingEvent.getVisibility());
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
                600,
                null,
                null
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
                600,
                null,
                null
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

    private void mockAnonymousUser() {
        Authentication authentication = new AnonymousAuthenticationToken(
                "key",
                "anonymousUser",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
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
        event.setVisibility(EventVisibility.PRIVATE);
        event.setRegistrationVerificationMode(RegistrationVerificationMode.NONE);
        event.setCreatedBy(createdBy);
        return event;
    }
}