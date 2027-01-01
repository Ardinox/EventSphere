package com.api.eventsphere.event.dto.request;

import com.api.eventsphere.event.enums.VerificationStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateRegistrationVerificationRequest (
        @NotNull(message = "Verification status is required")
        VerificationStatus verificationStatus
) {}
