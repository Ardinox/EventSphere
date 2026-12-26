package com.api.eventsphere.event.services;

import com.api.eventsphere.event.dto.request.AddEventOrganizerRequest;
import com.api.eventsphere.event.dto.request.UpdateOrganiserRoleRequest;
import com.api.eventsphere.event.dto.response.EventOrganizerResponse;

import java.util.List;

public interface EventOrganizerService {
    EventOrganizerResponse addOrganizer(
            Long eventId,
            AddEventOrganizerRequest request
    );

    List<EventOrganizerResponse> getEventOrganizers(Long eventId);

    EventOrganizerResponse updateOrganizer(
            Long eventId,
            Long userId,
            UpdateOrganiserRoleRequest request
    );

    void removeOrganizer(Long eventId, Long userId);
}
