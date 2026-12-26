package com.api.eventsphere.event.dto.request;

import com.api.eventsphere.event.enums.OrganiserRole;
import jakarta.validation.constraints.NotNull;

public record AddEventOrganizerRequest(
        @NotNull
        Long userId,

        @NotNull
        OrganiserRole role
) {
}
