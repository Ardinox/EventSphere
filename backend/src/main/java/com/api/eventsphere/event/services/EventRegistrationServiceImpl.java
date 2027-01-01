package com.api.eventsphere.event.services;

import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.event.dto.response.EventRegistrationResponse;
import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventAccessCode;
import com.api.eventsphere.event.entity.EventOrganiserEntity;
import com.api.eventsphere.event.entity.EventRegistration;
import com.api.eventsphere.event.enums.*;
import com.api.eventsphere.event.repositories.EventAccessCodeRepository;
import com.api.eventsphere.event.repositories.EventOrganizerRepository;
import com.api.eventsphere.event.repositories.EventRegistrationRepository;
import com.api.eventsphere.event.repositories.EventRepository;
import com.api.eventsphere.event.repositories.specifications.EventRegistrationSpecification;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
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
        if (event.getRegistrationVerificationMode()
                == RegistrationVerificationMode.MANUAL) {

            registration.setVerificationStatus(
                    VerificationStatus.PENDING
            );

        } else {

            registration.setVerificationStatus(
                    VerificationStatus.NOT_REQUIRED
            );
        }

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

        if(registration.getRegistrationStatus()== RegistrationStatus.CANCELLED){
            throw new IllegalStateException(
                    "Registration is already cancelled"
            );
        }
        registration.setRegistrationStatus(RegistrationStatus.CANCELLED);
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

    @Override
    @Transactional
    public EventRegistrationResponse updateVerificationStatus(Long eventId, Long registrationId, VerificationStatus status){
        AppUser user = getCurrentUser();
        EventOrganiserEntity organiser = organizerRepository
                .findByEventIdAndUserId(eventId, user.getId())
                .orElseThrow(() -> new AccessDeniedException(
                        "You are not an organiser of this event"
                ));

        if (organiser.getRole() == OrganiserRole.CHECK_IN_STAFF) {
            throw new AccessDeniedException(
                    "You do not have permission to verify registrations"
            );
        }

        if(status != VerificationStatus.VERIFIED &&
                status != VerificationStatus.REJECTED){
            throw new IllegalArgumentException(
                    "Verification status must be VERIFIED or REJECTED"
            );
        }

        EventRegistration registration = registrationRepository
                .findById(registrationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Registration not found"
                        )
                );

        if(!registration.getEvent().getId().equals(eventId)){
            throw new ResourceNotFoundException(
                    "Registration not found for this event"
            );
        }

        if(registration.getRegistrationStatus()!=RegistrationStatus.ACTIVE){
            throw new IllegalStateException(
                    "Cancelled registrations cannot be verified"
            );
        }

        if (registration.getVerificationStatus() == VerificationStatus.NOT_REQUIRED) {
            throw new IllegalStateException(
                    "Verification is not required for this registration"
            );
        }

        if(registration.getVerificationStatus() != VerificationStatus.PENDING){
            throw new IllegalStateException(
                    "Only Pending registrations can be reviewed"
            );
        }

        registration.setVerificationStatus(status);

        return mapToResponse(registrationRepository.save(registration));
    }

    @Override
    public Page<EventRegistrationResponse> getEventRegistrations(
            Long eventId,
            RegistrationStatus registrationStatus,
            VerificationStatus verificationStatus,
            String search,
            Pageable pageable){
        if(!eventRepository.existsById(eventId)){
            throw new ResourceNotFoundException("Event not found");
        }

        AppUser currentUser = getCurrentUser();

        boolean isOrganiser = organizerRepository.existsByEventIdAndUserId(eventId, currentUser.getId());

        if(!isOrganiser){
            throw new AccessDeniedException(
                    "You are not authorised to view registrations"
            );
        }
        Specification<EventRegistration> specification =
                Specification
                        .where(EventRegistrationSpecification.belongsToEvent(eventId))
                        .and(EventRegistrationSpecification.hasRegistrationStatus(
                                registrationStatus))
                        .and(EventRegistrationSpecification.hasVerificationStatus(
                                verificationStatus))
                        .and(EventRegistrationSpecification.searchAttendee(search));

        return registrationRepository.findAll(specification, pageable)
                .map(this::mapToResponse);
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
