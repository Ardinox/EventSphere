package com.api.eventsphere.event;

import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventOrganiserEntity;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.enums.OrganiserRole;
import com.api.eventsphere.event.repositories.EventOrganizerRepository;
import com.api.eventsphere.event.repositories.EventRepository;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class EventOrganiserIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private EventOrganizerRepository organizerRepository;

    @Autowired
    private UserRepository userRepository;

    private AppUser owner;
    private AppUser admin;
    private AppUser targetUser;
    private Event event;

    @BeforeEach
    void setup() {
        owner = createUser("owner@example.com", "Owner User");
        admin = createUser("admin@example.com", "Admin User");
        targetUser = createUser("target@example.com", "Target User");

        event = new Event();
        event.setTitle("Organiser Integration Event");
        event.setDescription("Testing organiser flows end to end");
        event.setStartDateTime(LocalDateTime.of(2027, 8, 15, 10, 0));
        event.setEndDateTime(LocalDateTime.of(2027, 8, 15, 17, 0));
        event.setVenue("Durgapur");
        event.setCapacity(200);
        event.setStatus(EventStatus.PUBLISHED);
        event.setCreatedBy(owner);
        event = eventRepository.save(event);

        // Link owner to the event
        linkOrganizer(event, owner, OrganiserRole.OWNER);
    }

    @Test
    void fullOrganiserLifecycle_shouldWorkEndToEnd() throws Exception {
        String addBody = """
                {
                    "userId": %d,
                    "role": "ADMIN"
                }
                """.formatted(targetUser.getId());

        // 1. OWNER adds targetUser as ADMIN (201)
        mockMvc.perform(post("/api/v1/events/{eventId}/organisers", event.getId())
                        .with(user(owner.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(targetUser.getId()))
                .andExpect(jsonPath("$.email").value(targetUser.getEmail()));

        // 2. GET lists both OWNER and newly added organizer (200)
        mockMvc.perform(get("/api/v1/events/{eventId}/organisers", event.getId())
                        .with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        String updateBody = """
                {
                    "role": "CHECK_IN_STAFF"
                }
                """;

        mockMvc.perform(put("/api/v1/events/{eventId}/organisers/{userId}", event.getId(), targetUser.getId())
                        .with(user(owner.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CHECK_IN_STAFF"));

        // Verify persisted in DB
        EventOrganiserEntity updated = organizerRepository
                .findByEventIdAndUserId(event.getId(), targetUser.getId())
                .orElseThrow();
        assertEquals(OrganiserRole.CHECK_IN_STAFF, updated.getRole());

        mockMvc.perform(delete("/api/v1/events/{eventId}/organisers/{userId}", event.getId(), targetUser.getId())
                        .with(user(owner.getEmail())))
                .andExpect(status().isNoContent());

        assertFalse(organizerRepository.existsByEventIdAndUserId(event.getId(), targetUser.getId()));
    }

    @Test
    void addOrganizer_whenAlreadyExists_shouldReturnConflict() throws Exception {
        linkOrganizer(event, targetUser, OrganiserRole.ADMIN);

        String addBody = """
                {
                    "userId": %d,
                    "role": "ADMIN"
                }
                """.formatted(targetUser.getId());

        mockMvc.perform(post("/api/v1/events/{eventId}/organisers", event.getId())
                        .with(user(owner.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addBody))
                .andExpect(status().isConflict());
    }

    @Test
    void addOrganizer_whenAdminTriesToAddAdmin_shouldReturnForbidden() throws Exception {
        linkOrganizer(event, admin, OrganiserRole.ADMIN);

        String addBody = """
                {
                    "userId": %d,
                    "role": "ADMIN"
                }
                """.formatted(targetUser.getId());

        mockMvc.perform(post("/api/v1/events/{eventId}/organisers", event.getId())
                        .with(user(admin.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addBody))
                .andExpect(status().isForbidden());
    }

    @Test
    void addOrganizer_whenUnauthenticated_shouldReturnUnauthorized() throws Exception {
        String addBody = """
                {
                    "userId": %d,
                    "role": "ADMIN"
                }
                """.formatted(targetUser.getId());

        mockMvc.perform(post("/api/v1/events/{eventId}/organisers", event.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addBody))
                .andExpect(status().isUnauthorized());
    }

    private AppUser createUser(String email, String fullName) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setPasswordHash("password");
        user.setFullName(fullName);
        return userRepository.save(user);
    }

    private EventOrganiserEntity linkOrganizer(Event event, AppUser user, OrganiserRole role) {
        EventOrganiserEntity entity = new EventOrganiserEntity();
        entity.setEvent(event);
        entity.setUser(user);
        entity.setRole(role);
        return organizerRepository.save(entity);
    }
}
