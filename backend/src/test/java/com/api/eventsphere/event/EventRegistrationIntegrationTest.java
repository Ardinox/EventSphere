package com.api.eventsphere.event;

import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventOrganiserEntity;
import com.api.eventsphere.event.entity.EventRegistration;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.enums.EventVisibility;
import com.api.eventsphere.event.enums.OrganiserRole;
import com.api.eventsphere.event.enums.RegistrationStatus;
import com.api.eventsphere.event.enums.RegistrationVerificationMode;
import com.api.eventsphere.event.enums.VerificationStatus;
import com.api.eventsphere.event.repositories.EventOrganizerRepository;
import com.api.eventsphere.event.repositories.EventRegistrationRepository;
import com.api.eventsphere.event.repositories.EventRepository;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EventRegistrationIntegrationTest {

    private static final String EVENTS_URL = "/api/v1/events";
    private static final String REGISTRATIONS_URL = "/api/v1/events/{eventId}/registrations";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private EventRepository eventRepository;
    @Autowired
    private EventOrganizerRepository organizerRepository;
    @Autowired
    private EventRegistrationRepository registrationRepository;

    private AppUser owner;
    private AppUser attendee;
    private JwtRequestPostProcessor ownerJwt;
    private JwtRequestPostProcessor attendeeJwt;

    @BeforeEach
    void setup() {
        owner = createUser("mode-owner@example.com", "Owner");
        attendee = createUser("mode-attendee@example.com", "Attendee");
        ownerJwt = jwtFor(owner);
        attendeeJwt = jwtFor(attendee);
    }

    private AppUser createUser(String email, String fullName) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setPasswordHash("password");
        user.setFullName(fullName);
        return userRepository.save(user);
    }

    private JwtRequestPostProcessor jwtFor(AppUser user) {
        String email = user.getEmail();
        return jwt().jwt(j -> j.subject(email));
    }

    private Event createPublishedEvent(RegistrationVerificationMode mode) {
        Event event = new Event();
        event.setTitle("Mode Test Event");
        event.setDescription("Testing verification mode");
        event.setStartDateTime(LocalDateTime.now().plusDays(2));
        event.setEndDateTime(LocalDateTime.now().plusDays(2).plusHours(2));
        event.setVenue("Main Hall");
        event.setCapacity(100);
        event.setStatus(EventStatus.PUBLISHED);
        event.setVisibility(EventVisibility.PUBLIC);
        event.setRegistrationVerificationMode(mode);
        event.setCreatedBy(owner);
        Event saved = eventRepository.save(event);

        EventOrganiserEntity organiser = new EventOrganiserEntity();
        organiser.setEvent(saved);
        organiser.setUser(owner);
        organiser.setRole(OrganiserRole.OWNER);
        organizerRepository.save(organiser);

        return saved;
    }

    // --- Event Create & Update Mode Tests ---

    @Test
    void createEventWithoutMode_defaultsToNoneAndReturnsInResponse() throws Exception {
        String start = LocalDateTime.now().plusDays(3).withNano(0).toString();
        String end = LocalDateTime.now().plusDays(3).plusHours(2).withNano(0).toString();

        mockMvc.perform(post(EVENTS_URL)
                        .with(ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Default Mode Event",
                                  "description": "No mode passed",
                                  "startDateTime": "%s",
                                  "endDateTime": "%s",
                                  "venue": "Room A",
                                  "capacity": 50,
                                  "visibility": "PUBLIC"
                                }
                                """.formatted(start, end)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.registrationVerificationMode").value("NONE"));
    }

    @Test
    void createEventWithManualMode_savesManualAndReturnsInResponse() throws Exception {
        String start = LocalDateTime.now().plusDays(3).withNano(0).toString();
        String end = LocalDateTime.now().plusDays(3).plusHours(2).withNano(0).toString();

        mockMvc.perform(post(EVENTS_URL)
                        .with(ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Manual Mode Event",
                                  "description": "Manual approval required",
                                  "startDateTime": "%s",
                                  "endDateTime": "%s",
                                  "venue": "Room B",
                                  "capacity": 50,
                                  "visibility": "PUBLIC",
                                  "registrationVerificationMode": "MANUAL"
                                }
                                """.formatted(start, end)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.registrationVerificationMode").value("MANUAL"));
    }

    @Test
    void updateEventModeToManual_updatesModeAndReturnsInResponse() throws Exception {
        Event event = createPublishedEvent(RegistrationVerificationMode.NONE);
        String start = LocalDateTime.now().plusDays(3).withNano(0).toString();
        String end = LocalDateTime.now().plusDays(3).plusHours(2).withNano(0).toString();

        mockMvc.perform(put(EVENTS_URL + "/{eventId}", event.getId())
                        .with(ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Mode Test Event",
                                  "description": "Testing verification mode",
                                  "startDateTime": "%s",
                                  "endDateTime": "%s",
                                  "venue": "Main Hall",
                                  "capacity": 100,
                                  "registrationVerificationMode": "MANUAL"
                                }
                                """.formatted(start, end)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registrationVerificationMode").value("MANUAL"));

        Event updated = eventRepository.findById(event.getId()).orElseThrow();
        assertEquals(RegistrationVerificationMode.MANUAL, updated.getRegistrationVerificationMode());
    }

    @Test
    void updateEventWithNullMode_retainsExistingMode() throws Exception {
        Event event = createPublishedEvent(RegistrationVerificationMode.MANUAL);
        String start = LocalDateTime.now().plusDays(3).withNano(0).toString();
        String end = LocalDateTime.now().plusDays(3).plusHours(2).withNano(0).toString();

        mockMvc.perform(put(EVENTS_URL + "/{eventId}", event.getId())
                        .with(ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Renamed Event",
                                  "description": "Testing verification mode",
                                  "startDateTime": "%s",
                                  "endDateTime": "%s",
                                  "venue": "Main Hall",
                                  "capacity": 100,
                                  "registrationVerificationMode": null
                                }
                                """.formatted(start, end)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registrationVerificationMode").value("MANUAL"));

        Event updated = eventRepository.findById(event.getId()).orElseThrow();
        assertEquals(RegistrationVerificationMode.MANUAL, updated.getRegistrationVerificationMode());
    }

    // --- Registration Mode Tests ---

    @Test
    void registerForNoneEvent_setsNotRequired() throws Exception {
        Event event = createPublishedEvent(RegistrationVerificationMode.NONE);

        mockMvc.perform(post(REGISTRATIONS_URL, event.getId())
                        .with(attendeeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.registrationStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.verificationStatus").value("NOT_REQUIRED"));
    }

    @Test
    void registerForManualEvent_setsPending() throws Exception {
        Event event = createPublishedEvent(RegistrationVerificationMode.MANUAL);

        mockMvc.perform(post(REGISTRATIONS_URL, event.getId())
                        .with(attendeeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.registrationStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"));
    }

    @Test
    void reactivateCancelledRegistrationForManualEvent_setsPending() throws Exception {
        Event event = createPublishedEvent(RegistrationVerificationMode.NONE);

        // Register initially under NONE -> NOT_REQUIRED
        mockMvc.perform(post(REGISTRATIONS_URL, event.getId())
                        .with(attendeeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("NOT_REQUIRED"));

        // Cancel
        mockMvc.perform(delete(REGISTRATIONS_URL + "/me", event.getId())
                        .with(attendeeJwt))
                .andExpect(status().isOk());

        // Switch event mode to MANUAL
        event.setRegistrationVerificationMode(RegistrationVerificationMode.MANUAL);
        eventRepository.save(event);

        // Re-register -> should reactivate as ACTIVE + PENDING
        mockMvc.perform(post(REGISTRATIONS_URL, event.getId())
                        .with(attendeeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.registrationStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"));
    }

    @Test
    void changeEventMode_existingRegistrationsRemainUnchanged() throws Exception {
        Event event = createPublishedEvent(RegistrationVerificationMode.NONE);
        String start = LocalDateTime.now().plusDays(3).withNano(0).toString();
        String end = LocalDateTime.now().plusDays(3).plusHours(2).withNano(0).toString();

        // Register attendee under NONE -> NOT_REQUIRED
        mockMvc.perform(post(REGISTRATIONS_URL, event.getId())
                        .with(attendeeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("NOT_REQUIRED"));

        // Change event mode from NONE to MANUAL
        mockMvc.perform(put(EVENTS_URL + "/{eventId}", event.getId())
                        .with(ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Mode Test Event",
                                  "description": "Testing verification mode",
                                  "startDateTime": "%s",
                                  "endDateTime": "%s",
                                  "venue": "Main Hall",
                                  "capacity": 100,
                                  "registrationVerificationMode": "MANUAL"
                                }
                                """.formatted(start, end)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registrationVerificationMode").value("MANUAL"));

        // Existing registration must remain NOT_REQUIRED
        EventRegistration existing = registrationRepository
                .findByEventIdAndUserId(event.getId(), attendee.getId())
                .orElseThrow();
        assertEquals(RegistrationStatus.ACTIVE, existing.getRegistrationStatus());
        assertEquals(VerificationStatus.NOT_REQUIRED, existing.getVerificationStatus());
    }
}