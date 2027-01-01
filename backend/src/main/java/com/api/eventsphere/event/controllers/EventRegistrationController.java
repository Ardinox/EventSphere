package com.api.eventsphere.event.controllers;

import com.api.eventsphere.event.dto.request.RegisterForEventRequest;
import com.api.eventsphere.event.dto.request.UpdateRegistrationVerificationRequest;
import com.api.eventsphere.event.dto.response.EventRegistrationResponse;
import com.api.eventsphere.event.enums.RegistrationStatus;
import com.api.eventsphere.event.enums.VerificationStatus;
import com.api.eventsphere.event.services.EventRegistrationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/events/{eventId}/registrations")
public class EventRegistrationController {

    private final EventRegistrationService registrationService;

    public EventRegistrationController(
            EventRegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    // Register the authenticated user
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EventRegistrationResponse register(
            @PathVariable Long eventId,
            @Valid @RequestBody RegisterForEventRequest request) {

        return registrationService.registerForEvent(
                eventId,
                request.accessCode()
        );
    }

    // Get the authenticated user's registration
    @GetMapping("/me")
    public EventRegistrationResponse getMyRegistration(
            @PathVariable Long eventId) {

        return registrationService.getMyRegistration(eventId);
    }

    // Cancel the authenticated user's registration
    @DeleteMapping("/me")
    public void cancelRegistration(
            @PathVariable Long eventId) {

        registrationService.cancelRegistration(eventId);
    }

    // Organiser view
    @GetMapping
    public Page<EventRegistrationResponse> getEventRegistrations(
            @PathVariable Long eventId,

            @RequestParam(required = false)
            RegistrationStatus registrationStatus,

            @RequestParam(required = false)
            VerificationStatus verificationStatus,

            @RequestParam(required = false)
            String search,

            @PageableDefault(
                    size = 10,
                    sort = "registeredAt",
                    direction = Sort.Direction.DESC
            ) Pageable pageable) {

        return registrationService.getEventRegistrations(
                eventId,
                registrationStatus,
                verificationStatus,
                search,
                pageable
        );
    }

    @PatchMapping("/{registrationId}/verification")
    public EventRegistrationResponse updateVerification(
            @PathVariable Long eventId,
            @PathVariable Long registrationId,
            @Valid @RequestBody UpdateRegistrationVerificationRequest request
    ){
        return registrationService.updateVerificationStatus(
                eventId,
                registrationId,
                request.verificationStatus()
        );
    }
}