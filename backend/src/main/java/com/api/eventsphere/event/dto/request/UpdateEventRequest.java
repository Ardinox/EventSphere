package com.api.eventsphere.event.dto.request;

import com.api.eventsphere.event.enums.EventVisibility;
import com.api.eventsphere.event.enums.RegistrationVerificationMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record UpdateEventRequest(
        @NotBlank(message = "Event title is required")
        @Size(max = 200, message = "Title cannot exceed 200 characters")
        String title,

        String description,

        @NotNull(message = "Start date and time are required")
        LocalDateTime startDateTime,

        @NotNull(message = "End date and time are required")
        LocalDateTime endDateTime,

        @NotBlank(message = "Venue is required")
        @Size(max=255, message = "Venue cannot exceed 255 characters")
        String venue,

        @NotNull(message = "Capacity is required")
        @Positive(message="capacity must be greater than zero")
        Integer capacity,

        EventVisibility visibility,

        RegistrationVerificationMode registrationVerificationMode
) {}
