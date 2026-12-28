package com.api.eventsphere.event.services;

import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.event.dto.response.EventAccessCodeResponse;
import com.api.eventsphere.event.dto.response.EventShareResponse;
import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventAccessCode;
import com.api.eventsphere.event.entity.EventOrganiserEntity;
import com.api.eventsphere.event.enums.OrganiserRole;
import com.api.eventsphere.event.repositories.EventAccessCodeRepository;
import com.api.eventsphere.event.repositories.EventOrganizerRepository;
import com.api.eventsphere.event.repositories.EventRepository;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
@Transactional(readOnly = true)
public class EventAccessCodeServiceImpl implements EventAccessCodeService {
    private static final String CHARACTERS =
            "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private static final int CODE_LENGTH = 8;

    private final SecureRandom secureRandom = new SecureRandom();

    private final EventAccessCodeRepository accessCodeRepository;
    private final EventRepository eventRepository;
    private final EventOrganizerRepository organizerRepository;
    private final UserRepository userRepository;
    private final String frontendBaseUrl;

    public EventAccessCodeServiceImpl(
            EventAccessCodeRepository accessCodeRepository,
            EventRepository eventRepository,
            EventOrganizerRepository organizerRepository,
            UserRepository userRepository,
            @Value("${app.frontend.base-url:http://localhost:3000}")
            String frontendBaseUrl) {

        this.accessCodeRepository = accessCodeRepository;
        this.eventRepository = eventRepository;
        this.organizerRepository = organizerRepository;
        this.userRepository = userRepository;
        this.frontendBaseUrl = frontendBaseUrl;
    }

    @Override
    @Transactional
    public EventAccessCodeResponse generateInitialCode(Event event){
        EventAccessCode accessCode = new EventAccessCode();
        accessCode.setEvent(event);
        accessCode.setCode(generateUniqueCode());

        EventAccessCode saved = accessCodeRepository.save(accessCode);
        return mapToResponse(accessCode);
    }

    @Override
    @Transactional
    public EventAccessCodeResponse regenerateCode(Long eventId){
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Event not found with id: " + eventId
                        )
                );

        verifyOrganizerPermission(eventId);

        accessCodeRepository.findByEventIdAndActiveTrue(eventId)
                .ifPresent(existing -> {
                    existing.setActive(false);
                    existing.setRevokedAt(LocalDateTime.now());
                    accessCodeRepository.save(existing);
                });

        EventAccessCode newCode = new EventAccessCode();
        newCode.setEvent(event);
        newCode.setCode(generateUniqueCode());

        EventAccessCode saved = accessCodeRepository.save(newCode);

        return mapToResponse(saved);
    }

    @Override
    public EventShareResponse getShareDetails(Long eventId){
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Event not found with id: " + eventId
                ));

        String email = SecurityContextHolder.getContext().getAuthentication().getName();

        AppUser currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new AccessDeniedException(
                        "User not found"
                ));

        EventOrganiserEntity organizer = organizerRepository
                .findByEventIdAndUserId(eventId, currentUser.getId())
                .orElseThrow(() -> new AccessDeniedException(
                        "You are not an organizer of this event"
                ));

        if (organizer.getRole() != OrganiserRole.OWNER
                && organizer.getRole() != OrganiserRole.ADMIN) {
            throw new AccessDeniedException(
                    "Only OWNER or ADMIN can access event sharing details"
            );
        }

        EventAccessCode accessCode = accessCodeRepository
                .findByEventIdAndActiveTrue(eventId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No active access code found for this event"
                ));

        return new EventShareResponse(
                event.getId(),
                accessCode.getCode(),
                frontendBaseUrl+"/join/"+accessCode.getCode(),
                accessCode.getExpiresAt()
        );

    }

    private String generateUniqueCode(){
        for(int attempt=0; attempt<10; attempt++){
            StringBuilder code = new StringBuilder(CODE_LENGTH);

            for(int i=0; i<CODE_LENGTH; i++){
                int index=secureRandom.nextInt(CHARACTERS.length());
                code.append(CHARACTERS.charAt(index));
            }
            String generatedCode = code.toString();

            if(!accessCodeRepository.existsByCode(generatedCode)){
                return generatedCode;
            }
        }
        throw new IllegalStateException(
                "Unable to generate a unique event access code"
        );
    }

    private void verifyOrganizerPermission(Long eventId){
        String email = SecurityContextHolder.getContext().getAuthentication().getName();

        AppUser currentUser = userRepository.findByEmail(email)
                .orElseThrow(()->
                        new ResourceNotFoundException(
                                "Authenticated User not found"
                        )
                );

        var organizer = organizerRepository
                .findByEventIdAndUserId(eventId, currentUser.getId())
                .orElseThrow(() ->
                        new AccessDeniedException(
                                "You are not an organizer of this event"
                        )
                );

        if (organizer.getRole() != OrganiserRole.OWNER &&
                organizer.getRole() != OrganiserRole.ADMIN) {

            throw new AccessDeniedException(
                    "Only OWNER or ADMIN can regenerate access codes"
            );
        }
    }
    private EventAccessCodeResponse mapToResponse(
            EventAccessCode accessCode
    ){
        return new EventAccessCodeResponse(
                accessCode.getEvent().getId(),
                accessCode.getCode(),
                frontendBaseUrl + "/join/" + accessCode.getCode(),
                accessCode.isActive(),
                accessCode.getExpiresAt()
        );
    }
}
