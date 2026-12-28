package com.api.eventsphere.event.services;

import com.api.eventsphere.event.dto.response.EventShareResponse;
import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventAccessCode;
import com.api.eventsphere.event.repositories.EventAccessCodeRepository;
import com.api.eventsphere.event.repositories.EventRepository;
import com.api.eventsphere.event.repositories.EventOrganizerRepository;
import com.api.eventsphere.user.repositories.UserRepository;
import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.event.dto.response.EventAccessCodeResponse;
import com.api.eventsphere.event.entity.EventOrganiserEntity;
import com.api.eventsphere.event.enums.OrganiserRole;
import com.api.eventsphere.user.entities.AppUser;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventAccessCodeServiceImplTest {

    @Mock
    private EventAccessCodeRepository accessCodeRepository;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private EventOrganizerRepository organizerRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private EventAccessCodeServiceImpl accessCodeService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(
                accessCodeService,
                "frontendBaseUrl",
                "http://localhost:3000"
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void mockAuthenticatedUser(String email) {
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                email,
                null,
                Collections.emptyList()
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private AppUser createUser(Long id, String email) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setEmail(email);
        return user;
    }

    private Event createEvent(Long id) {
        Event event = new Event();
        event.setId(id);
        return event;
    }

    private EventOrganiserEntity createOrganizer(Event event, AppUser user, OrganiserRole role) {
        EventOrganiserEntity organizer = new EventOrganiserEntity();
        organizer.setEvent(event);
        organizer.setUser(user);
        organizer.setRole(role);
        return organizer;
    }

    @Test
    void generateInitialCodeShouldThrowWhenUnableToGenerateUniqueCode() {
        Event event = createEvent(1L);

        when(accessCodeRepository.existsByCode(anyString())).thenReturn(true);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> accessCodeService.generateInitialCode(event)
        );

        assertEquals("Unable to generate a unique event access code", exception.getMessage());
        verify(accessCodeRepository, times(10)).existsByCode(anyString());
        verify(accessCodeRepository, never()).save(any(EventAccessCode.class));
    }

    @Test
    void regenerateCodeShouldRevokeExistingCodeAndCreateNewOneForOwner() {
        Long eventId = 1L;
        String email = "owner@example.com";
        Event event = createEvent(eventId);
        AppUser user = createUser(10L, email);
        EventOrganiserEntity organizer = createOrganizer(event, user, OrganiserRole.OWNER);

        EventAccessCode existingCode = new EventAccessCode();
        existingCode.setEvent(event);
        existingCode.setCode("OLD12345");
        existingCode.setActive(true);

        mockAuthenticatedUser(email);

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(organizerRepository.findByEventIdAndUserId(eventId, user.getId()))
                .thenReturn(Optional.of(organizer));
        when(accessCodeRepository.findByEventIdAndActiveTrue(eventId))
                .thenReturn(Optional.of(existingCode));
        when(accessCodeRepository.existsByCode(anyString())).thenReturn(false);
        when(accessCodeRepository.save(any(EventAccessCode.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        EventAccessCodeResponse response = accessCodeService.regenerateCode(eventId);

        assertFalse(existingCode.isActive());
        assertNotNull(existingCode.getRevokedAt());

        assertNotNull(response);
        assertEquals(eventId, response.eventId());
        assertNotNull(response.code());
        assertEquals(8, response.code().length());
        assertEquals("http://localhost:3000/join/" + response.code(), response.shareUrl());
        assertTrue(response.active());

        ArgumentCaptor<EventAccessCode> captor = ArgumentCaptor.forClass(EventAccessCode.class);
        verify(accessCodeRepository, times(2)).save(captor.capture());

        EventAccessCode savedNewCode = captor.getAllValues().get(1);
        assertEquals(event, savedNewCode.getEvent());
        assertEquals(response.code(), savedNewCode.getCode());
    }

    @Test
    void regenerateCodeShouldCreateNewCodeForAdminWhenNoActiveCodeExists() {
        Long eventId = 2L;
        String email = "admin@example.com";
        Event event = createEvent(eventId);
        AppUser user = createUser(20L, email);
        EventOrganiserEntity organizer = createOrganizer(event, user, OrganiserRole.ADMIN);

        mockAuthenticatedUser(email);

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(organizerRepository.findByEventIdAndUserId(eventId, user.getId()))
                .thenReturn(Optional.of(organizer));
        when(accessCodeRepository.findByEventIdAndActiveTrue(eventId))
                .thenReturn(Optional.empty());
        when(accessCodeRepository.existsByCode(anyString())).thenReturn(false);
        when(accessCodeRepository.save(any(EventAccessCode.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        EventAccessCodeResponse response = accessCodeService.regenerateCode(eventId);

        assertNotNull(response);
        assertEquals(eventId, response.eventId());
        assertEquals(8, response.code().length());
        assertTrue(response.active());
        verify(accessCodeRepository, times(1)).save(any(EventAccessCode.class));
    }

    @Test
    void regenerateCodeShouldThrowWhenEventNotFound() {
        Long eventId = 99L;
        when(eventRepository.findById(eventId)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> accessCodeService.regenerateCode(eventId)
        );

        assertEquals("Event not found with id: " + eventId, exception.getMessage());
        verifyNoInteractions(userRepository, organizerRepository, accessCodeRepository);
    }

    @Test
    void regenerateCodeShouldThrowWhenAuthenticatedUserNotFound() {
        Long eventId = 1L;
        String email = "missing@example.com";
        Event event = createEvent(eventId);

        mockAuthenticatedUser(email);

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(userRepository.findByEmail(email)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> accessCodeService.regenerateCode(eventId)
        );

        assertEquals("Authenticated User not found", exception.getMessage());
        verifyNoInteractions(organizerRepository, accessCodeRepository);
    }

    @Test
    void regenerateCodeShouldThrowWhenUserIsNotOrganizer() {
        Long eventId = 1L;
        String email = "user@example.com";
        Event event = createEvent(eventId);
        AppUser user = createUser(30L, email);

        mockAuthenticatedUser(email);

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(organizerRepository.findByEventIdAndUserId(eventId, user.getId()))
                .thenReturn(Optional.empty());

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> accessCodeService.regenerateCode(eventId)
        );

        assertEquals("You are not an organizer of this event", exception.getMessage());
        verifyNoInteractions(accessCodeRepository);
    }

    @Test
    void regenerateCodeShouldThrowWhenOrganizerIsNeitherOwnerNorAdmin() {
        Long eventId = 1L;
        String email = "staff@example.com";
        Event event = createEvent(eventId);
        AppUser user = createUser(40L, email);
        // Replace OrganiserRole.MODERATOR with whatever non-OWNER/non-ADMIN role your enum defines
        EventOrganiserEntity organizer = createOrganizer(event, user, OrganiserRole.CHECK_IN_STAFF);

        mockAuthenticatedUser(email);

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(organizerRepository.findByEventIdAndUserId(eventId, user.getId()))
                .thenReturn(Optional.of(organizer));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> accessCodeService.regenerateCode(eventId)
        );

        assertEquals("Only OWNER or ADMIN can regenerate access codes", exception.getMessage());
        verifyNoInteractions(accessCodeRepository);
    }

    @Test
    void generateInitialCodeShouldCreateUniqueEightCharacterCode() {

        Event event = new Event();
        event.setId(1L);

        when(accessCodeRepository.existsByCode(anyString()))
                .thenReturn(false);

        when(accessCodeRepository.save(any(EventAccessCode.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        accessCodeService.generateInitialCode(event);

        ArgumentCaptor<EventAccessCode> captor =
                ArgumentCaptor.forClass(EventAccessCode.class);

        verify(accessCodeRepository).save(captor.capture());

        EventAccessCode savedCode = captor.getValue();

        assertNotNull(savedCode.getCode());
        assertEquals(8, savedCode.getCode().length());
        assertTrue(savedCode.isActive());
        assertEquals(event, savedCode.getEvent());

        verify(accessCodeRepository).existsByCode(savedCode.getCode());
    }

    @Test
    void generateInitialCodeShouldRetryWhenCodeAlreadyExists() {

        Event event = new Event();
        event.setId(1L);

        when(accessCodeRepository.existsByCode(anyString()))
                .thenReturn(true, false);

        when(accessCodeRepository.save(any(EventAccessCode.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        accessCodeService.generateInitialCode(event);

        verify(accessCodeRepository, times(2))
                .existsByCode(anyString());

        verify(accessCodeRepository)
                .save(any(EventAccessCode.class));
    }

    @Test
    void getShareDetailsShouldReturnShareResponseForOwner() {
        Long eventId = 1L;
        String email = "owner@example.com";
        Event event = createEvent(eventId);
        AppUser user = createUser(10L, email);
        EventOrganiserEntity organizer = createOrganizer(event, user, OrganiserRole.OWNER);

        EventAccessCode accessCode = new EventAccessCode();
        accessCode.setEvent(event);
        accessCode.setCode("AB12CD34");
        accessCode.setActive(true);

        mockAuthenticatedUser(email);

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(organizerRepository.findByEventIdAndUserId(eventId, user.getId()))
                .thenReturn(Optional.of(organizer));
        when(accessCodeRepository.findByEventIdAndActiveTrue(eventId))
                .thenReturn(Optional.of(accessCode));

        EventShareResponse response = accessCodeService.getShareDetails(eventId);

        assertNotNull(response);
        assertEquals(eventId, response.eventId());
        assertEquals("http://localhost:3000/join/AB12CD34", response.shareUrl());
        assertEquals(accessCode.getExpiresAt(), response.expiresAt());
    }

    @Test
    void getShareDetailsShouldReturnShareResponseForAdmin() {
        Long eventId = 2L;
        String email = "admin@example.com";
        Event event = createEvent(eventId);
        AppUser user = createUser(20L, email);
        EventOrganiserEntity organizer = createOrganizer(event, user, OrganiserRole.ADMIN);

        EventAccessCode accessCode = new EventAccessCode();
        accessCode.setEvent(event);
        accessCode.setCode("XY98ZW76");
        accessCode.setActive(true);

        mockAuthenticatedUser(email);

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(organizerRepository.findByEventIdAndUserId(eventId, user.getId()))
                .thenReturn(Optional.of(organizer));
        when(accessCodeRepository.findByEventIdAndActiveTrue(eventId))
                .thenReturn(Optional.of(accessCode));

        EventShareResponse response = accessCodeService.getShareDetails(eventId);

        assertNotNull(response);
        assertEquals(eventId, response.eventId());
        assertEquals("http://localhost:3000/join/XY98ZW76", response.shareUrl());
        assertEquals(accessCode.getExpiresAt(), response.expiresAt());
    }

    @Test
    void getShareDetailsShouldThrowWhenEventNotFound() {
        Long eventId = 99L;
        when(eventRepository.findById(eventId)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> accessCodeService.getShareDetails(eventId)
        );

        assertEquals("Event not found with id: " + eventId, exception.getMessage());
        verifyNoInteractions(userRepository, organizerRepository, accessCodeRepository);
    }

    @Test
    void getShareDetailsShouldThrowWhenAuthenticatedUserNotFound() {
        Long eventId = 1L;
        String email = "missing@example.com";
        Event event = createEvent(eventId);

        mockAuthenticatedUser(email);

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(userRepository.findByEmail(email)).thenReturn(Optional.empty());

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> accessCodeService.getShareDetails(eventId)
        );

        assertEquals("User not found", exception.getMessage());
        verifyNoInteractions(organizerRepository, accessCodeRepository);
    }

    @Test
    void getShareDetailsShouldThrowWhenUserIsNotOrganizer() {
        Long eventId = 1L;
        String email = "user@example.com";
        Event event = createEvent(eventId);
        AppUser user = createUser(30L, email);

        mockAuthenticatedUser(email);

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(organizerRepository.findByEventIdAndUserId(eventId, user.getId()))
                .thenReturn(Optional.empty());

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> accessCodeService.getShareDetails(eventId)
        );

        assertEquals("You are not an organizer of this event", exception.getMessage());
        verifyNoInteractions(accessCodeRepository);
    }

    @Test
    void getShareDetailsShouldThrowWhenOrganizerIsNeitherOwnerNorAdmin() {
        Long eventId = 1L;
        String email = "staff@example.com";
        Event event = createEvent(eventId);
        AppUser user = createUser(40L, email);
        EventOrganiserEntity organizer = createOrganizer(event, user, OrganiserRole.CHECK_IN_STAFF);

        mockAuthenticatedUser(email);

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(organizerRepository.findByEventIdAndUserId(eventId, user.getId()))
                .thenReturn(Optional.of(organizer));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> accessCodeService.getShareDetails(eventId)
        );

        assertEquals("Only OWNER or ADMIN can access event sharing details", exception.getMessage());
        verifyNoInteractions(accessCodeRepository);
    }

    @Test
    void getShareDetailsShouldThrowWhenNoActiveAccessCodeExists() {
        Long eventId = 1L;
        String email = "owner@example.com";
        Event event = createEvent(eventId);
        AppUser user = createUser(10L, email);
        EventOrganiserEntity organizer = createOrganizer(event, user, OrganiserRole.OWNER);

        mockAuthenticatedUser(email);

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(organizerRepository.findByEventIdAndUserId(eventId, user.getId()))
                .thenReturn(Optional.of(organizer));
        when(accessCodeRepository.findByEventIdAndActiveTrue(eventId))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> accessCodeService.getShareDetails(eventId)
        );

        assertEquals("No active access code found for this event", exception.getMessage());
    }
}
