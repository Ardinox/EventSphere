package com.api.eventsphere.event.dto.request;

import jakarta.validation.constraints.Size;

public record RegisterForEventRequest(
        @Size(min=8, max=8, message = "Access code must have 8 characters")
        String accessCode
) {}
