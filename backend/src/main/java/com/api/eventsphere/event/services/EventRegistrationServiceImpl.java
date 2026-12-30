package com.api.eventsphere.event.services;

import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.event.dto.response.EventRegistrationResponse;
import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventAccessCode;
import com.api.eventsphere.event.entity.EventRegistration;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.enums.EventVisibility;
import com.api.eventsphere.event.enums.RegistrationStatus;
import com.api.eventsphere.event.enums.VerificationStatus;
import com.api.eventsphere.event.repositories.EventAccessCodeRepository;
import com.api.eventsphere.event.repositories.EventOrganizerRepository;
import com.api.eventsphere.event.repositories.EventRegistrationRepository;
import com.api.eventsphere.event.repositories.EventRepository;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class EventRegistrationServiceImpl implements EventRegistrationService{

    private final EventRegistrationRepository registrationRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final EventOrganizerRepository organizerRepository;
    private final EventAccessCodeRepository  accessCodeRepository;

    public EventRegistrationServiceImpl(
            EventRegistrationRepository registrationRepository,
            EventRepository eventRepository,
            UserRepository userRepository,
            EventOrganizerRepository organizerRepository,
            EventAccessCodeRepository  accessCodeRepository
    ) {
        this.registrationRepository = registrationRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.organizerRepository = organizerRepository;
        this.accessCodeRepository = accessCodeRepository;
    }

    @Override
    @Transactional
    public EventRegistrationResponse registerForEvent(Long eventId, String accessCode){
        Event event = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Event not found"
                ));
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new IllegalStateException(
                    "Only published events can accept registrations"
            );
        }

        AppUser user = getCurrentUser();

        if(organizerRepository.existsByEventIdAndUserId(
                eventId, user.getId()
        )){
            throw new IllegalStateException(
                    "Organisers cannot register for their own event"
            );
        }

        if (event.getVisibility() == EventVisibility.PRIVATE) {
            if (accessCode == null || accessCode.isBlank()) {
                throw new AccessDeniedException("A valid event access code is required");
            }

            EventAccessCode validCode = accessCodeRepository
                    .findByCodeAndActiveTrue(accessCode.trim().toUpperCase())
                    .orElseThrow(() -> new AccessDeniedException("Invalid event access code"));

            if (!validCode.getEvent().getId().equals(eventId)) {
                throw new AccessDeniedException("Invalid event access code");
            }

            if (validCode.getExpiresAt() != null &&
                    validCode.getExpiresAt().isBefore(LocalDateTime.now())) {
                throw new AccessDeniedException("Event access code has expired");
            }
        }

        EventRegistration registration =
                registrationRepository
                        .findByEventIdAndUserId(eventId, user.getId())
                        .orElse(null);

        if(registration != null && registration.getRegistrationStatus()== RegistrationStatus.ACTIVE){
            throw new IllegalStateException(
                    "You are already registered for this event"
            );
        }
        long activeRegistrations =
                registrationRepository.countByEventIdAndRegistrationStatus(
                        eventId,
                        RegistrationStatus.ACTIVE
                );

        if(activeRegistrations >= event.getCapacity()){
            throw new IllegalStateException(
                    "Event capacity has been reached"
            );
        }

        if(registration==null){
            registration = new EventRegistration();
            registration.setEvent(event);
            registration.setUser(user);
        }

        registration.setRegistrationStatus(RegistrationStatus.ACTIVE);
        registration.setVerificationStatus(VerificationStatus.NOT_REQUIRED);

        EventRegistration saved = registrationRepository.save(registration);

        return mapToResponse(saved);
    }

    @Override
    public EventRegistrationResponse getMyRegistration(Long eventId){
        AppUser user = getCurrentUser();

        EventRegistration registration = registrationRepository
                .findByEventIdAndUserId(eventId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Registration not found"
                ));

        return mapToResponse(registration);
    }

    @Override
    @Transactional
    public void cancelRegistration(Long eventId){
        AppUser user = getCurrentUser();

        EventRegistration registration=registrationRepository
                .findByEventIdAndUserId(eventId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Registration not found"
                ));

        if(registration.getRegistrationStatus()== RegistrationStatus.CANCELED){
            throw new IllegalStateException(
                    "Registration is already cancelled"
            );
        }
        registration.setRegistrationStatus(RegistrationStatus.CANCELED);
        registrationRepository.save(registration);
    }

    @Override
    @Transactional
    public List<EventRegistrationResponse> getMyRegistrations(
            Long eventId
    ){
        AppUser user = getCurrentUser();

        if(!organizerRepository.existsByEventIdAndUserId(eventId, user.getId())){
            throw new AccessDeniedException(
                    "You are not an organiser of this event"
            );
        }

        return registrationRepository.findByEventId(eventId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private AppUser getCurrentUser() {

        String email = SecurityContextHolder.getContext()
                .getAuthentication()
                .getName();

        return userRepository.findByEmail(email)
                .orElseThrow(() -> new AccessDeniedException(
                        "Authenticated user not found"
                ));
    }

    private EventRegistrationResponse mapToResponse(
            EventRegistration registration
    ) {

        return new EventRegistrationResponse(
                registration.getId(),
                registration.getEvent().getId(),
                registration.getEvent().getTitle(),
                registration.getUser().getId(),
                registration.getUser().getFullName(),
                registration.getUser().getEmail(),
                registration.getRegistrationStatus(),
                registration.getVerificationStatus(),
                registration.getRegisteredAt()
        );
    }
}
