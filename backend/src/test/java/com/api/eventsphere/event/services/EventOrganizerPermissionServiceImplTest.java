package com.api.eventsphere.event.services;

import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventOrganiserEntity;
import com.api.eventsphere.event.enums.OrganiserRole;
import com.api.eventsphere.event.repositories.EventOrganizerRepository;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventOrganizerPermissionServiceImplTest {

    @Mock
    private EventOrganizerRepository organizerRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private EventOrganizerPermissionServiceImpl permissionService;

    private static final Long EVENT_ID = 1L;
    private static final Long USER_ID = 10L;
    private static final String USER_EMAIL = "owner@example.com";

    private AppUser user;
    private Event event;

    @BeforeEach
    void setUp() {
        user = new AppUser();
        user.setId(USER_ID);
        user.setEmail(USER_EMAIL);

        event = new Event();
        event.setId(EVENT_ID);

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("  OWNER@Example.com  ", null, List.of())
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void stubRole(OrganiserRole role) {
        EventOrganiserEntity organiser = new EventOrganiserEntity();
        organiser.setEvent(event);
        organiser.setUser(user);
        organiser.setRole(role);

        when(userRepository.findByEmail(USER_EMAIL)).thenReturn(Optional.of(user));
        when(organizerRepository.findByEventIdAndUserId(EVENT_ID, USER_ID))
                .thenReturn(Optional.of(organiser));
    }

    @Test
    void getCurrentUserRole_returnsRoleAndNormalizesEmail() {
        stubRole(OrganiserRole.REGISTRATION_MANAGER);

        OrganiserRole role = permissionService.getCurrentUserRole(EVENT_ID);

        assertEquals(OrganiserRole.REGISTRATION_MANAGER, role);
        verify(userRepository).findByEmail(USER_EMAIL);
    }

    @Test
    void getCurrentUserRole_unauthenticated_throwsAccessDenied() {
        SecurityContextHolder.clearContext();

        assertThrows(AccessDeniedException.class,
                () -> permissionService.getCurrentUserRole(EVENT_ID));
        verifyNoInteractions(userRepository, organizerRepository);
    }

    @Test
    void getCurrentUserRole_userNotFound_throwsAccessDenied() {
        when(userRepository.findByEmail(USER_EMAIL)).thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class,
                () -> permissionService.getCurrentUserRole(EVENT_ID));
        verifyNoInteractions(organizerRepository);
    }

    @Test
    void getCurrentUserRole_notAnOrganiser_throwsAccessDenied() {
        when(userRepository.findByEmail(USER_EMAIL)).thenReturn(Optional.of(user));
        when(organizerRepository.findByEventIdAndUserId(EVENT_ID, USER_ID))
                .thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class,
                () -> permissionService.getCurrentUserRole(EVENT_ID));
    }

    @Test
    void requireAnyRole_allowedRole_doesNotThrow() {
        stubRole(OrganiserRole.ADMIN);

        assertDoesNotThrow(() -> permissionService.requireAnyRole(
                EVENT_ID,
                OrganiserRole.OWNER,
                OrganiserRole.ADMIN,
                OrganiserRole.REGISTRATION_MANAGER
        ));
    }

    @Test
    void requireAnyRole_disallowedRole_throwsAccessDenied() {
        stubRole(OrganiserRole.CHECK_IN_STAFF);

        assertThrows(AccessDeniedException.class, () -> permissionService.requireAnyRole(
                EVENT_ID,
                OrganiserRole.OWNER,
                OrganiserRole.ADMIN,
                OrganiserRole.REGISTRATION_MANAGER
        ));
    }
}