package com.api.eventsphere.event.services;

import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.event.dto.response.EventRegistrationResponse;
import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventAccessCode;
import com.api.eventsphere.event.entity.EventOrganiserEntity;
import com.api.eventsphere.event.entity.EventRegistration;
import com.api.eventsphere.event.enums.*;
import com.api.eventsphere.event.repositories.EventAccessCodeRepository;
import com.api.eventsphere.event.repositories.EventOrganizerRepository;
import com.api.eventsphere.event.repositories.EventRegistrationRepository;
import com.api.eventsphere.event.repositories.EventRepository;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventRegistrationServiceImplTest {

    // 8-char codes strictly from "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" (no I, O, 0, 1)
    private static final String VALID_CODE = "ABCDEF23";
    private static final String EXPIRED_CODE = "EXPRD234";
    private static final String OTHER_EVENT_CODE = "OTHER234";
    private static final String INVALID_CODE = "WRONG234";

    @Mock
    private EventRegistrationRepository registrationRepository;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EventOrganizerRepository organizerRepository;

    @Mock
    private EventAccessCodeRepository accessCodeRepository;

    @InjectMocks
    private EventRegistrationServiceImpl registrationService;

    private AppUser testUser;
    private Event publishedEvent;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user@example.com", null, List.of())
        );

        testUser = new AppUser();
        testUser.setId(10L);
        testUser.setEmail("user@example.com");
        testUser.setFullName("Test User");

        publishedEvent = new Event();
        publishedEvent.setId(1L);
        publishedEvent.setTitle("Tech Conference");
        publishedEvent.setStatus(EventStatus.PUBLISHED);
        publishedEvent.setVisibility(EventVisibility.PUBLIC);
        publishedEvent.setCapacity(100);
        publishedEvent.setRegistrationVerificationMode(RegistrationVerificationMode.NONE);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private EventRegistration createRegistration(Long id, RegistrationStatus status) {
        EventRegistration registration = new EventRegistration();
        registration.setId(id);
        registration.setEvent(publishedEvent);
        registration.setUser(testUser);
        registration.setRegistrationStatus(status);
        registration.setVerificationStatus(VerificationStatus.NOT_REQUIRED);
        registration.setRegisteredAt(LocalDateTime.of(2027, 8, 15, 10, 0));
        return registration;
    }

    private EventAccessCode createAccessCode(Event event, String code, LocalDateTime expiresAt) {
        EventAccessCode accessCode = new EventAccessCode();
        accessCode.setEvent(event);
        accessCode.setCode(code);
        accessCode.setActive(true);
        accessCode.setExpiresAt(expiresAt);
        return accessCode;
    }

    private void stubOrganiserRole(OrganiserRole role) {
        EventOrganiserEntity organiser = new EventOrganiserEntity();
        organiser.setEvent(publishedEvent);
        organiser.setUser(testUser);
        organiser.setRole(role);

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.findByEventIdAndUserId(1L, 10L))
                .thenReturn(Optional.of(organiser));
    }

    private EventRegistration createPendingRegistration(Long id) {
        EventRegistration registration = createRegistration(id, RegistrationStatus.ACTIVE);
        registration.setVerificationStatus(VerificationStatus.PENDING);
        return registration;
    }

    @Test
    void registerForEvent_shouldCreateActiveRegistrationForNewUser() {
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(publishedEvent));
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(false);
        when(registrationRepository.findByEventIdAndUserId(1L, 10L)).thenReturn(Optional.empty());
        when(registrationRepository.countByEventIdAndRegistrationStatus(1L, RegistrationStatus.ACTIVE))
                .thenReturn(0L);
        when(registrationRepository.save(any(EventRegistration.class))).thenAnswer(invocation -> {
            EventRegistration saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });

        EventRegistrationResponse response = registrationService.registerForEvent(1L, null);

        assertNotNull(response);
        assertEquals(100L, response.id());
        assertEquals(1L, response.eventId());
        assertEquals(10L, response.userId());
        assertEquals(RegistrationStatus.ACTIVE, response.registrationStatus());
        assertEquals(VerificationStatus.NOT_REQUIRED, response.verificationStatus());
        verify(eventRepository).findByIdForUpdate(1L);
        verify(eventRepository, never()).findById(anyLong());
        verify(registrationRepository).save(any(EventRegistration.class));
    }

    @Test
    void registerForEvent_shouldRegisterForPrivateEventWithValidCode() {
        publishedEvent.setVisibility(EventVisibility.PRIVATE);
        EventAccessCode accessCode = createAccessCode(publishedEvent, VALID_CODE, LocalDateTime.now().plusDays(1));

        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(publishedEvent));
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(false);
        when(accessCodeRepository.findByCodeAndActiveTrue(VALID_CODE)).thenReturn(Optional.of(accessCode));
        when(registrationRepository.findByEventIdAndUserId(1L, 10L)).thenReturn(Optional.empty());
        when(registrationRepository.countByEventIdAndRegistrationStatus(1L, RegistrationStatus.ACTIVE))
                .thenReturn(0L);
        when(registrationRepository.save(any(EventRegistration.class))).thenAnswer(invocation -> {
            EventRegistration saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });

        EventRegistrationResponse response = registrationService.registerForEvent(1L, VALID_CODE);

        assertNotNull(response);
        assertEquals(100L, response.id());
        assertEquals(RegistrationStatus.ACTIVE, response.registrationStatus());
        verify(accessCodeRepository).findByCodeAndActiveTrue(VALID_CODE);
    }

    @Test
    void registerForEvent_shouldThrowAccessDeniedWhenPrivateEventCodeMissing() {
        publishedEvent.setVisibility(EventVisibility.PRIVATE);

        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(publishedEvent));
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(false);

        AccessDeniedException ex = assertThrows(
                AccessDeniedException.class,
                () -> registrationService.registerForEvent(1L, null)
        );

        assertEquals("A valid event access code is required", ex.getMessage());
        verifyNoInteractions(registrationRepository);
    }

    @Test
    void registerForEvent_shouldThrowAccessDeniedWhenAccessCodeInvalid() {
        publishedEvent.setVisibility(EventVisibility.PRIVATE);

        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(publishedEvent));
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(false);
        when(accessCodeRepository.findByCodeAndActiveTrue(INVALID_CODE)).thenReturn(Optional.empty());

        AccessDeniedException ex = assertThrows(
                AccessDeniedException.class,
                () -> registrationService.registerForEvent(1L, INVALID_CODE)
        );

        assertEquals("Invalid event access code", ex.getMessage());
        verifyNoInteractions(registrationRepository);
    }

    @Test
    void registerForEvent_shouldThrowAccessDeniedWhenAccessCodeExpired() {
        publishedEvent.setVisibility(EventVisibility.PRIVATE);
        EventAccessCode expired = createAccessCode(publishedEvent, EXPIRED_CODE, LocalDateTime.now().minusDays(1));

        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(publishedEvent));
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(false);
        when(accessCodeRepository.findByCodeAndActiveTrue(EXPIRED_CODE)).thenReturn(Optional.of(expired));

        AccessDeniedException ex = assertThrows(
                AccessDeniedException.class,
                () -> registrationService.registerForEvent(1L, EXPIRED_CODE)
        );

        assertEquals("Event access code has expired", ex.getMessage());
        verifyNoInteractions(registrationRepository);
    }

    @Test
    void registerForEvent_shouldThrowAccessDeniedWhenCodeBelongsToAnotherEvent() {
        publishedEvent.setVisibility(EventVisibility.PRIVATE);
        Event otherEvent = new Event();
        otherEvent.setId(2L);
        EventAccessCode otherCode = createAccessCode(otherEvent, OTHER_EVENT_CODE, LocalDateTime.now().plusDays(1));

        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(publishedEvent));
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(false);
        when(accessCodeRepository.findByCodeAndActiveTrue(OTHER_EVENT_CODE)).thenReturn(Optional.of(otherCode));

        AccessDeniedException ex = assertThrows(
                AccessDeniedException.class,
                () -> registrationService.registerForEvent(1L, OTHER_EVENT_CODE)
        );

        assertEquals("Invalid event access code", ex.getMessage());
        verifyNoInteractions(registrationRepository);
    }

    @Test
    void registerForEvent_shouldThrowConflictWhenUserRegistersAgain() {
        EventRegistration existing = createRegistration(100L, RegistrationStatus.ACTIVE);

        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(publishedEvent));
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(false);
        when(registrationRepository.findByEventIdAndUserId(1L, 10L)).thenReturn(Optional.of(existing));

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> registrationService.registerForEvent(1L, null)
        );

        assertEquals("You are already registered for this event", ex.getMessage());
        verify(eventRepository).findByIdForUpdate(1L);
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void registerForEvent_shouldThrowConflictForDraftEvent() {
        publishedEvent.setStatus(EventStatus.DRAFT);
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(publishedEvent));

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> registrationService.registerForEvent(1L, null)
        );

        assertEquals("Only published events can accept registrations", ex.getMessage());
        verify(eventRepository).findByIdForUpdate(1L);
        verifyNoInteractions(registrationRepository);
    }

    @Test
    void registerForEvent_shouldThrowConflictForCancelledEvent() {
        publishedEvent.setStatus(EventStatus.CANCELLED);
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(publishedEvent));

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> registrationService.registerForEvent(1L, null)
        );

        assertEquals("Only published events can accept registrations", ex.getMessage());
        verify(eventRepository).findByIdForUpdate(1L);
        verifyNoInteractions(registrationRepository);
    }

    @Test
    void registerForEvent_shouldThrowConflictForFullEvent() {
        publishedEvent.setCapacity(2);

        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(publishedEvent));
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(false);
        when(registrationRepository.findByEventIdAndUserId(1L, 10L)).thenReturn(Optional.empty());
        when(registrationRepository.countByEventIdAndRegistrationStatus(1L, RegistrationStatus.ACTIVE))
                .thenReturn(2L);

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> registrationService.registerForEvent(1L, null)
        );

        assertEquals("Event capacity has been reached", ex.getMessage());
        verify(eventRepository).findByIdForUpdate(1L);
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void registerForEvent_shouldThrowConflictWhenOrganiserTriesToRegister() {
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(publishedEvent));
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(true);

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> registrationService.registerForEvent(1L, null)
        );

        assertEquals("Organisers cannot register for their own event", ex.getMessage());
        verify(eventRepository).findByIdForUpdate(1L);
        verifyNoInteractions(registrationRepository);
    }

    @Test
    void registerForEvent_shouldReactivateCancelledRegistration() {
        EventRegistration cancelled = createRegistration(100L, RegistrationStatus.CANCELLED);

        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(publishedEvent));
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(false);
        when(registrationRepository.findByEventIdAndUserId(1L, 10L)).thenReturn(Optional.of(cancelled));
        when(registrationRepository.countByEventIdAndRegistrationStatus(1L, RegistrationStatus.ACTIVE))
                .thenReturn(5L);
        when(registrationRepository.save(cancelled)).thenReturn(cancelled);

        EventRegistrationResponse response = registrationService.registerForEvent(1L, null);

        assertEquals(RegistrationStatus.ACTIVE, response.registrationStatus());
        assertEquals(RegistrationStatus.ACTIVE, cancelled.getRegistrationStatus());
        verify(eventRepository).findByIdForUpdate(1L);
        verify(registrationRepository).save(cancelled);
    }

    @Test
    void registerForEvent_shouldThrowNotFoundWhenEventDoesNotExist() {
        when(eventRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(
                ResourceNotFoundException.class,
                () -> registrationService.registerForEvent(99L, null)
        );

        assertEquals("Event not found", ex.getMessage());
        verify(eventRepository).findByIdForUpdate(99L);
        verifyNoInteractions(registrationRepository);
    }

    @Test
    void getMyRegistration_shouldReturnRegistration() {
        EventRegistration existing = createRegistration(100L, RegistrationStatus.ACTIVE);

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(registrationRepository.findByEventIdAndUserId(1L, 10L)).thenReturn(Optional.of(existing));

        EventRegistrationResponse response = registrationService.getMyRegistration(1L);

        assertNotNull(response);
        assertEquals(100L, response.id());
        assertEquals(1L, response.eventId());
        assertEquals(RegistrationStatus.ACTIVE, response.registrationStatus());
    }

    @Test
    void cancelRegistration_shouldSetStatusToCancelled() {
        EventRegistration existing = createRegistration(100L, RegistrationStatus.ACTIVE);

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(registrationRepository.findByEventIdAndUserId(1L, 10L)).thenReturn(Optional.of(existing));

        registrationService.cancelRegistration(1L);

        assertEquals(RegistrationStatus.CANCELLED, existing.getRegistrationStatus());
        verify(registrationRepository).save(existing);
    }

    @Test
    void cancelRegistration_shouldThrowConflictWhenCancellingTwice() {
        EventRegistration existing = createRegistration(100L, RegistrationStatus.CANCELLED);

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(registrationRepository.findByEventIdAndUserId(1L, 10L)).thenReturn(Optional.of(existing));

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> registrationService.cancelRegistration(1L)
        );

        assertEquals("Registration is already cancelled", ex.getMessage());
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void getMyRegistrations_shouldReturnListForOrganiser() {
        EventRegistration existing = createRegistration(100L, RegistrationStatus.ACTIVE);

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(true);
        when(registrationRepository.findByEventId(1L)).thenReturn(List.of(existing));

        List<EventRegistrationResponse> responses = registrationService.getMyRegistrations(1L);

        assertEquals(1, responses.size());
        assertEquals(100L, responses.get(0).id());
        verify(registrationRepository).findByEventId(1L);
    }

    @Test
    void getMyRegistrations_shouldThrowAccessDeniedForUnrelatedUser() {
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(false);

        AccessDeniedException ex = assertThrows(
                AccessDeniedException.class,
                () -> registrationService.getMyRegistrations(1L)
        );

        assertEquals("You are not an organiser of this event", ex.getMessage());
        verify(registrationRepository, never()).findByEventId(anyLong());
    }

    @Test
    void updateVerificationStatus_ownerVerifiesPending_succeedsAndRemainsActive() {
        EventRegistration pending = createPendingRegistration(100L);
        stubOrganiserRole(OrganiserRole.OWNER);
        when(registrationRepository.findById(100L)).thenReturn(Optional.of(pending));
        when(registrationRepository.save(pending)).thenReturn(pending);

        EventRegistrationResponse response = registrationService.updateVerificationStatus(
                1L, 100L, VerificationStatus.VERIFIED
        );

        assertEquals(VerificationStatus.VERIFIED, pending.getVerificationStatus());
        assertEquals(RegistrationStatus.ACTIVE, pending.getRegistrationStatus());
        assertEquals(VerificationStatus.VERIFIED, response.verificationStatus());
        assertEquals(RegistrationStatus.ACTIVE, response.registrationStatus());
        verify(registrationRepository).save(pending);
    }

    @Test
    void updateVerificationStatus_adminRejectsPending_succeedsAndRemainsActive() {
        EventRegistration pending = createPendingRegistration(100L);
        stubOrganiserRole(OrganiserRole.ADMIN);
        when(registrationRepository.findById(100L)).thenReturn(Optional.of(pending));
        when(registrationRepository.save(pending)).thenReturn(pending);

        EventRegistrationResponse response = registrationService.updateVerificationStatus(
                1L, 100L, VerificationStatus.REJECTED
        );

        assertEquals(VerificationStatus.REJECTED, pending.getVerificationStatus());
        assertEquals(RegistrationStatus.ACTIVE, pending.getRegistrationStatus());
        assertEquals(VerificationStatus.REJECTED, response.verificationStatus());
        assertEquals(RegistrationStatus.ACTIVE, response.registrationStatus());
        verify(registrationRepository).save(pending);
    }

    @Test
    void updateVerificationStatus_registrationManagerVerifiesPending_succeedsAndRemainsActive() {
        EventRegistration pending = createPendingRegistration(100L);
        stubOrganiserRole(OrganiserRole.REGISTRATION_MANAGER);
        when(registrationRepository.findById(100L)).thenReturn(Optional.of(pending));
        when(registrationRepository.save(pending)).thenReturn(pending);

        EventRegistrationResponse response = registrationService.updateVerificationStatus(
                1L, 100L, VerificationStatus.VERIFIED
        );

        assertEquals(VerificationStatus.VERIFIED, pending.getVerificationStatus());
        assertEquals(RegistrationStatus.ACTIVE, pending.getRegistrationStatus());
        assertEquals(VerificationStatus.VERIFIED, response.verificationStatus());
        assertEquals(RegistrationStatus.ACTIVE, response.registrationStatus());
        verify(registrationRepository).save(pending);
    }

    @Test
    void updateVerificationStatus_checkInStaff_throwsAccessDenied() {
        stubOrganiserRole(OrganiserRole.CHECK_IN_STAFF);

        assertThrows(AccessDeniedException.class, () ->
                registrationService.updateVerificationStatus(1L, 100L, VerificationStatus.VERIFIED)
        );
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void updateVerificationStatus_unrelatedUser_throwsAccessDenied() {
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.findByEventIdAndUserId(1L, 10L)).thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class, () ->
                registrationService.updateVerificationStatus(1L, 100L, VerificationStatus.VERIFIED)
        );
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void updateVerificationStatus_registrationBelongsToAnotherEvent_throwsNotFound() {
        Event otherEvent = new Event();
        otherEvent.setId(2L);
        EventRegistration pending = createPendingRegistration(100L);
        pending.setEvent(otherEvent);

        stubOrganiserRole(OrganiserRole.OWNER);
        when(registrationRepository.findById(100L)).thenReturn(Optional.of(pending));

        assertThrows(ResourceNotFoundException.class, () ->
                registrationService.updateVerificationStatus(1L, 100L, VerificationStatus.VERIFIED)
        );
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void updateVerificationStatus_cancelledRegistration_throwsConflict() {
        EventRegistration cancelled = createRegistration(100L, RegistrationStatus.CANCELLED);
        cancelled.setVerificationStatus(VerificationStatus.PENDING);

        stubOrganiserRole(OrganiserRole.OWNER);
        when(registrationRepository.findById(100L)).thenReturn(Optional.of(cancelled));

        assertThrows(IllegalStateException.class, () ->
                registrationService.updateVerificationStatus(1L, 100L, VerificationStatus.VERIFIED)
        );
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void updateVerificationStatus_alreadyVerifiedRegistration_throwsConflict() {
        EventRegistration verified = createRegistration(100L, RegistrationStatus.ACTIVE);
        verified.setVerificationStatus(VerificationStatus.VERIFIED);

        stubOrganiserRole(OrganiserRole.OWNER);
        when(registrationRepository.findById(100L)).thenReturn(Optional.of(verified));

        assertThrows(IllegalStateException.class, () ->
                registrationService.updateVerificationStatus(1L, 100L, VerificationStatus.REJECTED)
        );
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void updateVerificationStatus_notRequiredRegistration_throwsConflict() {
        EventRegistration notRequired = createRegistration(100L, RegistrationStatus.ACTIVE);

        stubOrganiserRole(OrganiserRole.OWNER);
        when(registrationRepository.findById(100L)).thenReturn(Optional.of(notRequired));

        assertThrows(IllegalStateException.class, () ->
                registrationService.updateVerificationStatus(1L, 100L, VerificationStatus.VERIFIED)
        );
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void updateVerificationStatus_invalidStatusPending_throwsBadRequest() {
        stubOrganiserRole(OrganiserRole.OWNER);

        assertThrows(IllegalArgumentException.class, () ->
                registrationService.updateVerificationStatus(1L, 100L, VerificationStatus.PENDING)
        );
        verifyNoInteractions(registrationRepository);
    }

    @Test
    void registerForEvent_shouldSetPendingForManualVerificationEvent() {
        publishedEvent.setRegistrationVerificationMode(RegistrationVerificationMode.MANUAL);

        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(publishedEvent));
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(false);
        when(registrationRepository.findByEventIdAndUserId(1L, 10L)).thenReturn(Optional.empty());
        when(registrationRepository.countByEventIdAndRegistrationStatus(1L, RegistrationStatus.ACTIVE))
                .thenReturn(0L);
        when(registrationRepository.save(any(EventRegistration.class))).thenAnswer(invocation -> {
            EventRegistration saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });

        EventRegistrationResponse response = registrationService.registerForEvent(1L, null);

        assertEquals(RegistrationStatus.ACTIVE, response.registrationStatus());
        assertEquals(VerificationStatus.PENDING, response.verificationStatus());
        verify(registrationRepository).save(any(EventRegistration.class));
    }

    @Test
    void registerForEvent_shouldSetPendingWhenReactivatingCancelledRegistrationForManualEvent() {
        publishedEvent.setRegistrationVerificationMode(RegistrationVerificationMode.MANUAL);
        EventRegistration cancelled = createRegistration(100L, RegistrationStatus.CANCELLED);
        cancelled.setVerificationStatus(VerificationStatus.NOT_REQUIRED);

        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(publishedEvent));
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(false);
        when(registrationRepository.findByEventIdAndUserId(1L, 10L)).thenReturn(Optional.of(cancelled));
        when(registrationRepository.countByEventIdAndRegistrationStatus(1L, RegistrationStatus.ACTIVE))
                .thenReturn(0L);
        when(registrationRepository.save(cancelled)).thenReturn(cancelled);

        EventRegistrationResponse response = registrationService.registerForEvent(1L, null);

        assertEquals(RegistrationStatus.ACTIVE, response.registrationStatus());
        assertEquals(VerificationStatus.PENDING, response.verificationStatus());
        assertEquals(VerificationStatus.PENDING, cancelled.getVerificationStatus());
        verify(registrationRepository).save(cancelled);
    }

    @Test
    void getEventRegistrations_shouldReturnPagedRegistrationsForOrganiser() {
        EventRegistration registration = createRegistration(100L, RegistrationStatus.ACTIVE);
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "registeredAt"));
        Page<EventRegistration> page = new PageImpl<>(List.of(registration), pageable, 1);

        when(eventRepository.existsById(1L)).thenReturn(true);
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(true);
        when(registrationRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);

        Page<EventRegistrationResponse> result = registrationService.getEventRegistrations(
                1L, RegistrationStatus.ACTIVE, VerificationStatus.PENDING, "test", pageable
        );

        assertEquals(1, result.getContent().size());
        assertEquals(1, result.getTotalElements());
        assertEquals(100L, result.getContent().getFirst().id());
        verify(registrationRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    void getEventRegistrations_shouldThrowNotFoundWhenEventDoesNotExist() {
        Pageable pageable = PageRequest.of(0, 10);
        when(eventRepository.existsById(99L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () ->
                registrationService.getEventRegistrations(99L, null, null, null, pageable)
        );
        verifyNoInteractions(registrationRepository);
    }

    @Test
    void getEventRegistrations_shouldThrowAccessDeniedForUnrelatedUser() {
        Pageable pageable = PageRequest.of(0, 10);
        when(eventRepository.existsById(1L)).thenReturn(true);
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(false);

        assertThrows(AccessDeniedException.class, () ->
                registrationService.getEventRegistrations(1L, null, null, null, pageable)
        );
        verify(registrationRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    void getEventRegistrations_shouldReturnEmptyPageWhenNoMatches() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<EventRegistration> emptyPage = Page.empty(pageable);

        when(eventRepository.existsById(1L)).thenReturn(true);
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(organizerRepository.existsByEventIdAndUserId(1L, 10L)).thenReturn(true);
        when(registrationRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(emptyPage);

        Page<EventRegistrationResponse> result = registrationService.getEventRegistrations(
                1L, RegistrationStatus.CANCELLED, VerificationStatus.REJECTED, "nobody", pageable
        );

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
    }
}