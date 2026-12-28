package com.api.eventsphere.event.services;

import com.api.eventsphere.event.dto.response.EventAccessCodeResponse;
import com.api.eventsphere.event.dto.response.EventShareResponse;
import com.api.eventsphere.event.entity.Event;

public interface EventAccessCodeService {
    EventAccessCodeResponse generateInitialCode(Event event);

    EventAccessCodeResponse regenerateCode(Long eventId);

    EventShareResponse getShareDetails(Long eventId);
}
