package com.api.eventsphere.event.services;

import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.event.dto.response.EventJoinPreviewResponse;
import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventAccessCode;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.repositories.EventAccessCodeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class EventJoinServiceImpl implements EventJoinService {
    private final EventAccessCodeRepository accessCodeRepository;

    public EventJoinServiceImpl(
            EventAccessCodeRepository accessCodeRepository
    ){
        this.accessCodeRepository = accessCodeRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public EventJoinPreviewResponse getEventPreview(String code){
        if(code == null || code.isBlank()){
            throw new IllegalArgumentException("Access code must not be null or blank");
        }

        String normalizedCode = code.toUpperCase(Locale.ROOT);

        EventAccessCode accessCode = accessCodeRepository
                .findByCodeAndActiveTrue(normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Invalid or inactive event access code"
                ));
        if(accessCode.getExpiresAt()!=null
            && !accessCode.getExpiresAt().isAfter(LocalDateTime.now())){

            throw new ResourceNotFoundException(
                    "Event access code expired"
            );
        }

        Event event = accessCode.getEvent();

        if(event.getStatus()!= EventStatus.PUBLISHED){
            throw new IllegalStateException(
                    "This event is not currently available for joining"
            );
        }

        return new EventJoinPreviewResponse(
                event.getTitle(),
                event.getDescription(),
                event.getStartDateTime(),
                event.getEndDateTime(),
                event.getVenue(),
                event.getVisibility()
        );
    }
}
