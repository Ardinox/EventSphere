package com.api.eventsphere.event.controllers;

import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.config.SecurityConfig;
import com.api.eventsphere.event.dto.response.EventRegistrationResponse;
import com.api.eventsphere.event.enums.RegistrationStatus;
import com.api.eventsphere.event.enums.VerificationStatus;
import com.api.eventsphere.event.services.EventRegistrationService;
import com.api.eventsphere.user.security.AppUserDetailsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(EventRegistrationController.class)
@Import(SecurityConfig.class)
class EventRegistrationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EventRegistrationService registrationService;

    @MockitoBean
    private AppUserDetailsService userDetailsService;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private static final Long EVENT_ID = 1L;
    private static final Long REGISTRATION_ID = 10L;

    @Test
    void register_authenticatedPublicEvent_returns201() throws Exception {
        EventRegistrationResponse response = mock(EventRegistrationResponse.class);
        when(registrationService.registerForEvent(EVENT_ID, null)).thenReturn(response);

        mockMvc.perform(post("/api/v1/events/{eventId}/registrations", EVENT_ID)
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated());
    }

    @Test
    void register_validAccessCode_returns201() throws Exception {
        EventRegistrationResponse response = mock(EventRegistrationResponse.class);
        when(registrationService.registerForEvent(EVENT_ID, "ABCDEF23")).thenReturn(response);

        mockMvc.perform(post("/api/v1/events/{eventId}/registrations", EVENT_ID)
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accessCode": "ABCDEF23"}
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void register_missingAccessCodeForPrivateEvent_returns403() throws Exception {
        when(registrationService.registerForEvent(EVENT_ID, null))
                .thenThrow(new AccessDeniedException("Access code required"));

        mockMvc.perform(post("/api/v1/events/{eventId}/registrations", EVENT_ID)
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void register_invalidOrExpiredAccessCode_returns403() throws Exception {
        when(registrationService.registerForEvent(EVENT_ID, "EXPRD234"))
                .thenThrow(new AccessDeniedException("Invalid or expired access code"));

        mockMvc.perform(post("/api/v1/events/{eventId}/registrations", EVENT_ID)
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accessCode": "EXPRD234"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void register_codeBelongingToAnotherEvent_returns403() throws Exception {
        when(registrationService.registerForEvent(EVENT_ID, "EVENT234"))
                .thenThrow(new AccessDeniedException("Access code does not belong to this event"));

        mockMvc.perform(post("/api/v1/events/{eventId}/registrations", EVENT_ID)
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accessCode": "EVENT234"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void register_unauthenticated_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/events/{eventId}/registrations", EVENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(registrationService);
    }

    @Test
    void getMyRegistration_authenticated_returns200() throws Exception {
        EventRegistrationResponse response = mock(EventRegistrationResponse.class);
        when(registrationService.getMyRegistration(EVENT_ID)).thenReturn(response);

        mockMvc.perform(get("/api/v1/events/{eventId}/registrations/me", EVENT_ID)
                        .with(jwt()))
                .andExpect(status().isOk());
    }

    @Test
    void cancelRegistration_authenticated_returns200EmptyBody() throws Exception {
        mockMvc.perform(delete("/api/v1/events/{eventId}/registrations/me", EVENT_ID)
                        .with(jwt()))
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        verify(registrationService).cancelRegistration(EVENT_ID);
    }

    @Test
    void getEventRegistrations_unrelatedUser_returns403() throws Exception {
        when(registrationService.getEventRegistrations(
                eq(EVENT_ID), isNull(), isNull(), isNull(), any(Pageable.class)
        )).thenThrow(new AccessDeniedException("You are not authorised to view registrations"));

        mockMvc.perform(get("/api/v1/events/{eventId}/registrations", EVENT_ID)
                        .with(jwt()))
                .andExpect(status().isForbidden());
    }

    @Test
    void getEventRegistrations_nonExistentEvent_returns404() throws Exception {
        when(registrationService.getEventRegistrations(
                eq(999L), isNull(), isNull(), isNull(), any(Pageable.class)
        )).thenThrow(new ResourceNotFoundException("Event not found"));

        mockMvc.perform(get("/api/v1/events/{eventId}/registrations", 999L)
                        .with(jwt()))
                .andExpect(status().isNotFound());
    }

    @Test
    void getEventRegistrations_authorisedOrganiser_returns200WithFiltersAndPagination() throws Exception {
        when(registrationService.getEventRegistrations(
                eq(EVENT_ID),
                eq(RegistrationStatus.ACTIVE),
                eq(VerificationStatus.PENDING),
                eq("joy"),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        mockMvc.perform(get("/api/v1/events/{eventId}/registrations", EVENT_ID)
                        .with(jwt())
                        .param("registrationStatus", "ACTIVE")
                        .param("verificationStatus", "PENDING")
                        .param("search", "joy")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "registeredAt,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(0));

        verify(registrationService).getEventRegistrations(
                eq(EVENT_ID),
                eq(RegistrationStatus.ACTIVE),
                eq(VerificationStatus.PENDING),
                eq("joy"),
                any(Pageable.class)
        );
    }

    @Test
    void getEventRegistrations_authorisedOrganiser_returns200() throws Exception {
        when(registrationService.getMyRegistrations(EVENT_ID))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/v1/events/{eventId}/registrations", EVENT_ID)
                        .with(jwt()))
                .andExpect(status().isOk());
    }

    @Test
    void getEventRegistrations_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/events/{eventId}/registrations", EVENT_ID))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(registrationService);
    }

    @Test
    void updateVerification_validVerifiedStatus_returns200() throws Exception {
        EventRegistrationResponse response = mock(EventRegistrationResponse.class);
        when(registrationService.updateVerificationStatus(
                EVENT_ID, REGISTRATION_ID, VerificationStatus.VERIFIED
        )).thenReturn(response);

        mockMvc.perform(patch("/api/v1/events/{eventId}/registrations/{registrationId}/verification",
                        EVENT_ID, REGISTRATION_ID)
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationStatus": "VERIFIED"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void updateVerification_validRejectedStatus_returns200() throws Exception {
        EventRegistrationResponse response = mock(EventRegistrationResponse.class);
        when(registrationService.updateVerificationStatus(
                EVENT_ID, REGISTRATION_ID, VerificationStatus.REJECTED
        )).thenReturn(response);

        mockMvc.perform(patch("/api/v1/events/{eventId}/registrations/{registrationId}/verification",
                        EVENT_ID, REGISTRATION_ID)
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationStatus": "REJECTED"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void updateVerification_unauthorizedRoleOrUnrelatedUser_returns403() throws Exception {
        when(registrationService.updateVerificationStatus(
                EVENT_ID, REGISTRATION_ID, VerificationStatus.VERIFIED
        )).thenThrow(new AccessDeniedException("Not authorised to verify registrations"));

        mockMvc.perform(patch("/api/v1/events/{eventId}/registrations/{registrationId}/verification",
                        EVENT_ID, REGISTRATION_ID)
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationStatus": "VERIFIED"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateVerification_registrationBelongsToAnotherEvent_returns404() throws Exception {
        when(registrationService.updateVerificationStatus(
                EVENT_ID, REGISTRATION_ID, VerificationStatus.VERIFIED
        )).thenThrow(new ResourceNotFoundException("Registration not found for this event"));

        mockMvc.perform(patch("/api/v1/events/{eventId}/registrations/{registrationId}/verification",
                        EVENT_ID, REGISTRATION_ID)
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationStatus": "VERIFIED"}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateVerification_invalidRegistrationState_returns409() throws Exception {
        when(registrationService.updateVerificationStatus(
                EVENT_ID, REGISTRATION_ID, VerificationStatus.VERIFIED
        )).thenThrow(new IllegalStateException("Only Pending registrations can be reviewed"));

        mockMvc.perform(patch("/api/v1/events/{eventId}/registrations/{registrationId}/verification",
                        EVENT_ID, REGISTRATION_ID)
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationStatus": "VERIFIED"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void updateVerification_invalidStatusPending_returns400() throws Exception {
        when(registrationService.updateVerificationStatus(
                EVENT_ID, REGISTRATION_ID, VerificationStatus.PENDING
        )).thenThrow(new IllegalArgumentException("Verification status must be VERIFIED or REJECTED"));

        mockMvc.perform(patch("/api/v1/events/{eventId}/registrations/{registrationId}/verification",
                        EVENT_ID, REGISTRATION_ID)
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationStatus": "PENDING"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateVerification_unauthenticated_returns401() throws Exception {
        mockMvc.perform(patch("/api/v1/events/{eventId}/registrations/{registrationId}/verification",
                        EVENT_ID, REGISTRATION_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationStatus": "VERIFIED"}
                                """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(registrationService);
    }
}