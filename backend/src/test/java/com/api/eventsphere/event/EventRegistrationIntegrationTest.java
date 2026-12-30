package com.api.eventsphere.event;

import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventAccessCode;
import com.api.eventsphere.event.entity.EventOrganiserEntity;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.enums.EventVisibility;
import com.api.eventsphere.event.enums.OrganiserRole;
import com.api.eventsphere.event.repositories.EventAccessCodeRepository;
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
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EventRegistrationIntegrationTest {

    private static final String REGISTRATIONS_URL = "/api/v1/events/{eventId}/registrations";
    private static final String VALID_PRIVATE_CODE = "VALTD423";
    private static final String EXPIRED_PRIVATE_CODE = "EXPRD$23";
    private static final String OTHER_EVENT_CODE = "PTHER423";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private EventRepository eventRepository;
    @Autowired private EventOrganizerRepository organizerRepository;
    @Autowired private EventAccessCodeRepository accessCodeRepository;

    private Long publicEventId;
    private Long privateEventId;
    private Long expiredPrivateEventId;

    private JwtRequestPostProcessor organiserJwt;
    private JwtRequestPostProcessor attendeeJwt;
    private JwtRequestPostProcessor unrelatedUserJwt;

    @BeforeEach
    void setup() {
        AppUser organiser = createUser("owner@example.com", "Owner");
        AppUser attendee = createUser("attendee@example.com", "Attendee");
        AppUser unrelatedUser = createUser("unrelated@example.com", "Unrelated");

        organiserJwt = jwtFor(organiser);
        attendeeJwt = jwtFor(attendee);
        unrelatedUserJwt = jwtFor(unrelatedUser);

        Event publicEvent = createPublishedEvent("Public Event", EventVisibility.PUBLIC, organiser);
        Event privateEvent = createPublishedEvent("Private Event", EventVisibility.PRIVATE, organiser);
        Event expiredPrivateEvent = createPublishedEvent("Expired Code Event", EventVisibility.PRIVATE, organiser);
        Event otherPrivateEvent = createPublishedEvent("Other Private Event", EventVisibility.PRIVATE, organiser);

        publicEventId = publicEvent.getId();
        privateEventId = privateEvent.getId();
        expiredPrivateEventId = expiredPrivateEvent.getId();

        saveAccessCode(privateEvent, VALID_PRIVATE_CODE, LocalDateTime.now().plusDays(1));
        saveAccessCode(expiredPrivateEvent, EXPIRED_PRIVATE_CODE, LocalDateTime.now().minusDays(1));
        saveAccessCode(otherPrivateEvent, OTHER_EVENT_CODE, LocalDateTime.now().plusDays(1));
    }

    // --- Helpers ---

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

    private Event createPublishedEvent(String title, EventVisibility visibility, AppUser owner) {
        Event event = new Event();
        event.setTitle(title);
        event.setDescription("Integration test event");
        event.setStartDateTime(LocalDateTime.now().plusDays(2));
        event.setEndDateTime(LocalDateTime.now().plusDays(2).plusHours(2));
        event.setVenue("Main Hall");
        event.setCapacity(100);
        event.setStatus(EventStatus.PUBLISHED);
        event.setVisibility(visibility);
        event.setCreatedBy(owner);
        Event saved = eventRepository.save(event);

        EventOrganiserEntity organizer = new EventOrganiserEntity();
        organizer.setEvent(saved);
        organizer.setUser(owner);
        organizer.setRole(OrganiserRole.OWNER);
        organizerRepository.save(organizer);

        return saved;
    }

    private void saveAccessCode(Event event, String code, LocalDateTime expiresAt) {
        EventAccessCode accessCode = new EventAccessCode();
        accessCode.setEvent(event);
        accessCode.setCode(code);
        accessCode.setActive(true);
        accessCode.setExpiresAt(expiresAt);
        accessCodeRepository.save(accessCode);
    }

    private ResultActions register(Long eventId, JwtRequestPostProcessor userJwt, String accessCode) throws Exception {
        String body = (accessCode == null)
                ? "{}"
                : "{\"accessCode\": \"%s\"}".formatted(accessCode);

        var request = post(REGISTRATIONS_URL, eventId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);

        if (userJwt != null) {
            request.with(userJwt);
        }

        return mockMvc.perform(request);
    }

    // --- Tests ---

    @Test
    void authenticatedUserRegistersForPublicEvent_returns201() throws Exception {
        register(publicEventId, attendeeJwt, null)
                .andExpect(status().isCreated());
    }

    @Test
    void validAccessCodeForPrivateEvent_returns201() throws Exception {
        register(privateEventId, attendeeJwt, VALID_PRIVATE_CODE)
                .andExpect(status().isCreated());
    }

    @Test
    void missingAccessCodeForPrivateEvent_returns403() throws Exception {
        register(privateEventId, attendeeJwt, null)
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidAccessCode_returns403() throws Exception {
        register(privateEventId, attendeeJwt, "BADCVDE2")
                .andExpect(status().isForbidden());
    }

    @Test
    void expiredAccessCode_returns403() throws Exception {
        register(expiredPrivateEventId, attendeeJwt, EXPIRED_PRIVATE_CODE)
                .andExpect(status().isForbidden());
    }

    @Test
    void codeBelongingToAnotherEvent_returns403() throws Exception {
        register(privateEventId, attendeeJwt, OTHER_EVENT_CODE)
                .andExpect(status().isForbidden());
    }

    @Test
    void unauthenticatedRegistration_returns401() throws Exception {
        register(publicEventId, null, null)
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userViewsTheirRegistration_returns200() throws Exception {
        register(publicEventId, attendeeJwt, null).andExpect(status().isCreated());

        mockMvc.perform(get(REGISTRATIONS_URL + "/me", publicEventId).with(attendeeJwt))
                .andExpect(status().isOk());
    }

    @Test
    void userCancelsTheirRegistration_returns200EmptyBody() throws Exception {
        register(publicEventId, attendeeJwt, null).andExpect(status().isCreated());

        mockMvc.perform(delete(REGISTRATIONS_URL + "/me", publicEventId).with(attendeeJwt))
                .andExpect(status().isOk())
                .andExpect(content().string(""));
    }

    @Test
    void unrelatedUserListsRegistrations_returns403() throws Exception {
        mockMvc.perform(get(REGISTRATIONS_URL, publicEventId).with(unrelatedUserJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void authorisedOrganiserListsRegistrations_returns200() throws Exception {
        mockMvc.perform(get(REGISTRATIONS_URL, publicEventId).with(organiserJwt))
                .andExpect(status().isOk());
    }
}