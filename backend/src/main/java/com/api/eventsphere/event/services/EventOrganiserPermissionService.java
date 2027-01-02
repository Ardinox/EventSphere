package com.api.eventsphere.event.services;

import com.api.eventsphere.event.enums.OrganiserRole;

public interface EventOrganiserPermissionService {
    OrganiserRole getCurrentUserRole(Long eventId);

    void requireAnyRole(Long eventId,
                        OrganiserRole... allowedRoles);

    OrganiserRole requireAndGetRole(Long eventId, OrganiserRole... allowedRoles);
}
