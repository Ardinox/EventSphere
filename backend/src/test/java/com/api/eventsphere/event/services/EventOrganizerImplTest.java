package com.api.eventsphere.event.services;

import com.api.eventsphere.common.exception.OrganizerAlreadyExistsException;
import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.event.dto.request.AddEventOrganizerRequest;
import com.api.eventsphere.event.dto.request.UpdateOrganiserRoleRequest;
import com.api.eventsphere.event.dto.response.EventOrganizerResponse;
import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventOrganiserEntity;
import com.api.eventsphere.event.enums.OrganiserRole;
import com.api.eventsphere.event.repositories.EventOrganizerRepository;
import com.api.eventsphere.event.repositories.EventRepository;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventOrganizerImplTest {

    @Mock
    private EventOrganizerRepository organizerRepository;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EventOrganiserPermissionService permissionService;

    @InjectMocks
    private EventOrganizerImpl eventOrganizerService;

    private final Long eventId = 1L;
    private AppUser currentUser;
    private AppUser targetUser;
    private Event event;

    @BeforeEach
    void setUp() {
        currentUser = new AppUser();
        currentUser.setId(10L);
        currentUser.setFullName("Current User");
        currentUser.setEmail("current@example.com");

        targetUser = new AppUser();
        targetUser.setId(20L);
        targetUser.setFullName("Target User");
        targetUser.setEmail("target@example.com");

        event = new Event();
        event.setId(eventId);
    }

    private EventOrganiserEntity buildOrganizer(Long id, AppUser user, OrganiserRole role) {
        EventOrganiserEntity entity = new EventOrganiserEntity();
        entity.setId(id);
        entity.setEvent(event);
        entity.setUser(user);
        entity.setRole(role);
        entity.setCreatedAt(LocalDateTime.now());
        return entity;
    }

    @Nested
    @DisplayName("addOrganizer tests")
    class AddOrganizerTests {

        @Test
        @DisplayName("Should successfully add organizer when caller is OWNER")
        void addOrganizer_asOwner_success() {
            AddEventOrganizerRequest request = new AddEventOrganizerRequest(targetUser.getId(), OrganiserRole.ADMIN);
            EventOrganiserEntity savedOrg = buildOrganizer(101L, targetUser, OrganiserRole.ADMIN);

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
            when(permissionService.getCurrentUserRole(eventId)).thenReturn(OrganiserRole.OWNER);
            when(userRepository.findById(targetUser.getId())).thenReturn(Optional.of(targetUser));
            when(organizerRepository.existsByEventIdAndUserId(eventId, targetUser.getId())).thenReturn(false);
            when(organizerRepository.save(any(EventOrganiserEntity.class))).thenReturn(savedOrg);

            EventOrganizerResponse response = eventOrganizerService.addOrganizer(eventId, request);

            assertNotNull(response);
            assertEquals(savedOrg.getId(), response.id());
            assertEquals(targetUser.getId(), response.userId());
            assertEquals(targetUser.getEmail(), response.email());
            assertEquals(OrganiserRole.ADMIN, response.role());

            verify(permissionService).requireAnyRole(eventId, OrganiserRole.OWNER, OrganiserRole.ADMIN);

            ArgumentCaptor<EventOrganiserEntity> captor = ArgumentCaptor.forClass(EventOrganiserEntity.class);
            verify(organizerRepository).save(captor.capture());
            assertEquals(event, captor.getValue().getEvent());
            assertEquals(targetUser, captor.getValue().getUser());
            assertEquals(request.role(), captor.getValue().getRole());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when event not found")
        void addOrganizer_eventNotFound() {
            AddEventOrganizerRequest request = new AddEventOrganizerRequest(targetUser.getId(), OrganiserRole.ADMIN);

            when(eventRepository.findById(eventId)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class,
                    () -> eventOrganizerService.addOrganizer(eventId, request));
            verifyNoInteractions(permissionService, userRepository, organizerRepository);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when caller lacks required role")
        void addOrganizer_permissionDenied() {
            AddEventOrganizerRequest request = new AddEventOrganizerRequest(targetUser.getId(), OrganiserRole.ADMIN);

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
            doThrow(new AccessDeniedException("You do not have permission to perform this action"))
                    .when(permissionService)
                    .requireAnyRole(eventId, OrganiserRole.OWNER, OrganiserRole.ADMIN);

            assertThrows(AccessDeniedException.class,
                    () -> eventOrganizerService.addOrganizer(eventId, request));
            verifyNoInteractions(userRepository, organizerRepository);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when ADMIN tries to assign ADMIN role")
        void addOrganizer_adminAssigningAdmin_throwsAccessDenied() {
            AddEventOrganizerRequest request = new AddEventOrganizerRequest(targetUser.getId(), OrganiserRole.ADMIN);

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
            when(permissionService.getCurrentUserRole(eventId)).thenReturn(OrganiserRole.ADMIN);

            assertThrows(AccessDeniedException.class,
                    () -> eventOrganizerService.addOrganizer(eventId, request));
            verifyNoInteractions(userRepository, organizerRepository);
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when trying to assign OWNER role")
        void addOrganizer_assignOwnerRole_throwsIllegalArgument() {
            AddEventOrganizerRequest request = new AddEventOrganizerRequest(targetUser.getId(), OrganiserRole.OWNER);

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
            when(permissionService.getCurrentUserRole(eventId)).thenReturn(OrganiserRole.OWNER);

            assertThrows(IllegalArgumentException.class,
                    () -> eventOrganizerService.addOrganizer(eventId, request));
            verifyNoInteractions(userRepository, organizerRepository);
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when target user not found")
        void addOrganizer_targetUserNotFound() {
            AddEventOrganizerRequest request = new AddEventOrganizerRequest(targetUser.getId(), OrganiserRole.ADMIN);

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
            when(permissionService.getCurrentUserRole(eventId)).thenReturn(OrganiserRole.OWNER);
            when(userRepository.findById(targetUser.getId())).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class,
                    () -> eventOrganizerService.addOrganizer(eventId, request));
            verifyNoInteractions(organizerRepository);
        }

        @Test
        @DisplayName("Should throw OrganizerAlreadyExistsException when target is already an organizer")
        void addOrganizer_alreadyExists() {
            AddEventOrganizerRequest request = new AddEventOrganizerRequest(targetUser.getId(), OrganiserRole.ADMIN);

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
            when(permissionService.getCurrentUserRole(eventId)).thenReturn(OrganiserRole.OWNER);
            when(userRepository.findById(targetUser.getId())).thenReturn(Optional.of(targetUser));
            when(organizerRepository.existsByEventIdAndUserId(eventId, targetUser.getId())).thenReturn(true);

            assertThrows(OrganizerAlreadyExistsException.class,
                    () -> eventOrganizerService.addOrganizer(eventId, request));
            verify(organizerRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("getEventOrganizers tests")
    class GetEventOrganizersTests {

        @Test
        @DisplayName("Should return list of organizers when event exists")
        void getEventOrganizers_success() {
            EventOrganiserEntity org1 = buildOrganizer(100L, currentUser, OrganiserRole.OWNER);
            EventOrganiserEntity org2 = buildOrganizer(101L, targetUser, OrganiserRole.ADMIN);

            when(eventRepository.existsById(eventId)).thenReturn(true);
            when(organizerRepository.findByEventId(eventId)).thenReturn(List.of(org1, org2));

            List<EventOrganizerResponse> result = eventOrganizerService.getEventOrganizers(eventId);

            assertEquals(2, result.size());
            assertEquals(currentUser.getEmail(), result.get(0).email());
            assertEquals(targetUser.getEmail(), result.get(1).email());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when event does not exist")
        void getEventOrganizers_eventNotFound() {
            when(eventRepository.existsById(eventId)).thenReturn(false);

            assertThrows(ResourceNotFoundException.class,
                    () -> eventOrganizerService.getEventOrganizers(eventId));
            verify(organizerRepository, never()).findByEventId(any());
        }
    }

    @Nested
    @DisplayName("updateOrganizer tests")
    class UpdateOrganizerTests {

        @Test
        @DisplayName("Should update organizer role when caller is OWNER")
        void updateOrganizer_asOwner_success() {
            UpdateOrganiserRoleRequest request = new UpdateOrganiserRoleRequest(OrganiserRole.CHECK_IN_STAFF);
            EventOrganiserEntity targetOrg = buildOrganizer(101L, targetUser, OrganiserRole.ADMIN);

            when(permissionService.getCurrentUserRole(eventId)).thenReturn(OrganiserRole.OWNER);
            when(organizerRepository.findByEventIdAndUserId(eventId, targetUser.getId())).thenReturn(Optional.of(targetOrg));
            when(organizerRepository.save(targetOrg)).thenReturn(targetOrg);

            EventOrganizerResponse response = eventOrganizerService.updateOrganizer(eventId, targetUser.getId(), request);

            assertEquals(request.role(), response.role());
            verify(permissionService).requireAnyRole(eventId, OrganiserRole.OWNER, OrganiserRole.ADMIN);
            verify(organizerRepository).save(targetOrg);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when ADMIN tries to update another ADMIN")
        void updateOrganizer_adminUpdatingAdmin_throwsAccessDenied() {
            UpdateOrganiserRoleRequest request = new UpdateOrganiserRoleRequest(OrganiserRole.CHECK_IN_STAFF);
            EventOrganiserEntity targetOrg = buildOrganizer(101L, targetUser, OrganiserRole.ADMIN);

            when(permissionService.getCurrentUserRole(eventId)).thenReturn(OrganiserRole.ADMIN);
            when(organizerRepository.findByEventIdAndUserId(eventId, targetUser.getId())).thenReturn(Optional.of(targetOrg));

            assertThrows(AccessDeniedException.class,
                    () -> eventOrganizerService.updateOrganizer(eventId, targetUser.getId(), request));
            verify(organizerRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when trying to update target to OWNER")
        void updateOrganizer_toOwnerRole_throwsIllegalArgument() {
            UpdateOrganiserRoleRequest request = new UpdateOrganiserRoleRequest(OrganiserRole.OWNER);
            EventOrganiserEntity targetOrg = buildOrganizer(101L, targetUser, OrganiserRole.ADMIN);

            when(permissionService.getCurrentUserRole(eventId)).thenReturn(OrganiserRole.OWNER);
            when(organizerRepository.findByEventIdAndUserId(eventId, targetUser.getId())).thenReturn(Optional.of(targetOrg));

            assertThrows(IllegalArgumentException.class,
                    () -> eventOrganizerService.updateOrganizer(eventId, targetUser.getId(), request));
            verify(organizerRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when trying to modify an OWNER")
        void updateOrganizer_targetIsOwner_throwsIllegalArgument() {
            UpdateOrganiserRoleRequest request = new UpdateOrganiserRoleRequest(OrganiserRole.ADMIN);
            EventOrganiserEntity targetOrg = buildOrganizer(101L, targetUser, OrganiserRole.OWNER);

            when(permissionService.getCurrentUserRole(eventId)).thenReturn(OrganiserRole.OWNER);
            when(organizerRepository.findByEventIdAndUserId(eventId, targetUser.getId())).thenReturn(Optional.of(targetOrg));

            assertThrows(IllegalArgumentException.class,
                    () -> eventOrganizerService.updateOrganizer(eventId, targetUser.getId(), request));
            verify(organizerRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when permission denied")
        void updateOrganizer_permissionDenied_throwsAccessDenied() {
            UpdateOrganiserRoleRequest request = new UpdateOrganiserRoleRequest(OrganiserRole.ADMIN);

            doThrow(new AccessDeniedException("Authentication required"))
                    .when(permissionService)
                    .requireAnyRole(eventId, OrganiserRole.OWNER, OrganiserRole.ADMIN);

            assertThrows(AccessDeniedException.class,
                    () -> eventOrganizerService.updateOrganizer(eventId, targetUser.getId(), request));
            verifyNoInteractions(organizerRepository);
        }
    }

    @Nested
    @DisplayName("removeOrganizer tests")
    class RemoveOrganizerTests {

        @Test
        @DisplayName("Should remove organizer when caller has permission")
        void removeOrganizer_success() {
            EventOrganiserEntity targetOrg = buildOrganizer(101L, targetUser, OrganiserRole.ADMIN);

            when(permissionService.getCurrentUserRole(eventId)).thenReturn(OrganiserRole.OWNER);
            when(organizerRepository.findByEventIdAndUserId(eventId, targetUser.getId())).thenReturn(Optional.of(targetOrg));

            eventOrganizerService.removeOrganizer(eventId, targetUser.getId());

            verify(permissionService).requireAnyRole(eventId, OrganiserRole.OWNER, OrganiserRole.ADMIN);
            verify(organizerRepository).delete(targetOrg);
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when target organizer not found")
        void removeOrganizer_targetNotFound() {
            when(permissionService.getCurrentUserRole(eventId)).thenReturn(OrganiserRole.OWNER);
            when(organizerRepository.findByEventIdAndUserId(eventId, targetUser.getId())).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class,
                    () -> eventOrganizerService.removeOrganizer(eventId, targetUser.getId()));
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when permission denied")
        void removeOrganizer_permissionDenied() {
            doThrow(new AccessDeniedException("You do not have permission to perform this action"))
                    .when(permissionService)
                    .requireAnyRole(eventId, OrganiserRole.OWNER, OrganiserRole.ADMIN);

            assertThrows(AccessDeniedException.class,
                    () -> eventOrganizerService.removeOrganizer(eventId, targetUser.getId()));
            verifyNoInteractions(organizerRepository);
        }
    }
}