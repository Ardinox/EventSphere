package com.api.eventsphere.event.services;

import com.api.eventsphere.event.dto.response.EventJoinPreviewResponse;

public interface EventJoinService{
    EventJoinPreviewResponse getEventPreview(String code);
}
