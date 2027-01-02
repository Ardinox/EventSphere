package com.api.eventsphere.event;

import com.api.eventsphere.event.dto.response.*;
import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventOrganiserEntity;
import com.api.eventsphere.event.entity.EventRegistration;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.enums.EventVisibility;
import com.api.eventsphere.event.enums.OrganiserRole;
import com.api.eventsphere.event.enums.RegistrationStatus;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.RecordComponent;
import java.time.LocalDateTime;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EventRegistrationRoleAccessIntegrationTest {

    private static final String LIST_URL = "/api/v1/events/{eventId}/registrations";
    private static final String VERIFY_URL =
            "/api/v1/events/{eventId}/registrations/{registrationId}/verification";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private EventRepository eventRepository;
    @Autowired private EventOrganizerRepository organizerRepository;
    @Autowired private EventRegistrationRepository registrationRepository;

    private Long eventId;
    private Long pendingRegistrationId;

    private JwtRequestPostProcessor ownerJwt;
    private JwtRequestPostProcessor adminJwt;
    private JwtRequestPostProcessor regManagerJwt;
    private JwtRequestPostProcessor checkInStaffJwt;
    private JwtRequestPostProcessor unrelatedJwt;

    @BeforeEach
    void setup() {
        AppUser owner = createUser("role-owner@example.com", "Owner");
        AppUser admin = createUser("role-admin@example.com", "Admin");
        AppUser regManager = createUser("role-manager@example.com", "Reg Manager");
        AppUser checkInStaff = createUser("role-staff@example.com", "Check-in Staff");
        AppUser unrelated = createUser("role-unrelated@example.com", "Unrelated");
        AppUser attendee = createUser("role-attendee@example.com", "Attendee");

        ownerJwt = jwtFor(owner);
        adminJwt = jwtFor(admin);
        regManagerJwt = jwtFor(regManager);
        checkInStaffJwt = jwtFor(checkInStaff);
        unrelatedJwt = jwtFor(unrelated);

        Event event = new Event();
        event.setTitle("Role Access Event");
        event.setDescription("Testing role-based registration access");
        event.setStartDateTime(LocalDateTime.now().plusDays(3));
        event.setEndDateTime(LocalDateTime.now().plusDays(3).plusHours(2));
        event.setVenue("Main Hall");
        event.setCapacity(100);
        event.setStatus(EventStatus.PUBLISHED);
        event.setVisibility(EventVisibility.PUBLIC);
        event.setCreatedBy(owner);
        event = eventRepository.save(event);
        eventId = event.getId();

        addOrganiser(event, owner, OrganiserRole.OWNER);
        addOrganiser(event, admin, OrganiserRole.ADMIN);
        addOrganiser(event, regManager, OrganiserRole.REGISTRATION_MANAGER);
        addOrganiser(event, checkInStaff, OrganiserRole.CHECK_IN_STAFF);

        EventRegistration reg = new EventRegistration();
        reg.setEvent(event);
        reg.setUser(attendee);
        reg.setRegistrationStatus(RegistrationStatus.ACTIVE);
        reg.setVerificationStatus(VerificationStatus.PENDING);
        pendingRegistrationId = registrationRepository.save(reg).getId();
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

    private void addOrganiser(Event event, AppUser user, OrganiserRole role) {
        EventOrganiserEntity org = new EventOrganiserEntity();
        org.setEvent(event);
        org.setUser(user);
        org.setRole(role);
        organizerRepository.save(org);
    }

    // --- Listing Permissions ---

    @Test
    void ownerListsRegistrations_returns200() throws Exception {
        mockMvc.perform(get(LIST_URL, eventId).with(ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void adminListsRegistrations_returns200() throws Exception {
        mockMvc.perform(get(LIST_URL, eventId).with(adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void registrationManagerListsRegistrations_returns200() throws Exception {
        mockMvc.perform(get(LIST_URL, eventId).with(regManagerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void checkInStaffListsRegistrations_returns403() throws Exception {
        mockMvc.perform(get(LIST_URL, eventId).with(checkInStaffJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void unrelatedUserListsRegistrations_returns403() throws Exception {
        mockMvc.perform(get(LIST_URL, eventId).with(unrelatedJwt))
                .andExpect(status().isForbidden());
    }

    // --- Verification Permissions ---

    @Test
    void registrationManagerVerifiesRegistration_succeeds() throws Exception {
        mockMvc.perform(patch(VERIFY_URL, eventId, pendingRegistrationId)
                        .with(regManagerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationStatus": "VERIFIED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));
    }

    @Test
    void ownerVerifiesRegistration_succeeds() throws Exception {
        mockMvc.perform(patch(VERIFY_URL, eventId, pendingRegistrationId)
                        .with(ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationStatus": "VERIFIED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));
    }

    @Test
    void checkInStaffVerifiesRegistration_returns403() throws Exception {
        mockMvc.perform(patch(VERIFY_URL, eventId, pendingRegistrationId)
                        .with(checkInStaffJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationStatus": "VERIFIED"}
                                """))
                .andExpect(status().isForbidden());
    }

    // --- DTO Privacy Check ---

    @Test
    void checkInAttendeeResponse_doesNotContainEmailField() {
        boolean hasEmailField = Arrays.stream(CheckInAttendeeResponse.class.getRecordComponents())
                .map(RecordComponent::getName)
                .anyMatch(name -> name.toLowerCase().contains("email"));

        assertFalse(hasEmailField, "CheckInAttendeeResponse must not expose attendee email");
    }

    @Test
    void removedOrganiser_losesAccessImmediatelyAndReceives403() throws Exception {
        AppUser tempManager = createUser("removed-manager@example.com", "Removed Manager");
        JwtRequestPostProcessor tempManagerJwt = jwtFor(tempManager);

        Event event = eventRepository.findById(eventId).orElseThrow();
        EventOrganiserEntity managerEntity = new EventOrganiserEntity();
        managerEntity.setEvent(event);
        managerEntity.setUser(tempManager);
        managerEntity.setRole(OrganiserRole.REGISTRATION_MANAGER);
        managerEntity = organizerRepository.save(managerEntity);

        // 1. Confirm access works while assigned
        mockMvc.perform(get(LIST_URL, eventId).with(tempManagerJwt))
                .andExpect(status().isOk());

        // 2. Remove the organiser from the event
        organizerRepository.delete(managerEntity);
        organizerRepository.flush();

        // 3. Confirm listing registrations is immediately blocked
        mockMvc.perform(get(LIST_URL, eventId).with(tempManagerJwt))
                .andExpect(status().isForbidden());

        // 4. Confirm verifying a registration is immediately blocked
        mockMvc.perform(patch(VERIFY_URL, eventId, pendingRegistrationId)
                        .with(tempManagerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationStatus": "VERIFIED"}
                                """))
                .andExpect(status().isForbidden());
    }
}