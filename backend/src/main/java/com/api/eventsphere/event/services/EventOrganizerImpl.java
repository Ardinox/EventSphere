package com.api.eventsphere.event.services;

import com.api.eventsphere.common.exception.OrganizerAlreadyExistsException;
import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.event.dto.request.AddEventOrganizerRequest;
import com.api.eventsphere.event.dto.request.UpdateOrganiserRoleRequest;
import com.api.eventsphere.event.dto.response.EventOrganizerResponse;
import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventOrganiserEntity;
import com.api.eventsphere.event.enums.OrganiserRole;
import com.api.eventsphere.event.repositories.EventOrganizerRepository;
import com.api.eventsphere.event.repositories.EventRepository;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class EventOrganizerImpl implements EventOrganizerService
{
    private final EventOrganizerRepository organizerRepository;
    private final UserRepository userRepository;
    private final EventRepository eventRepository;

    public EventOrganizerImpl(
            EventOrganizerRepository organizerRepository,
            EventRepository eventRepository,
            UserRepository userRepository
    ){
        this.organizerRepository = organizerRepository;
        this.userRepository = userRepository;
        this.eventRepository = eventRepository;
    }

    @Override
    @Transactional
    public EventOrganizerResponse addOrganizer(
            Long eventId,
            AddEventOrganizerRequest request
    ){
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        AppUser currentUser = userRepository.findByEmail(email)
                .orElseThrow(()->
                        new ResourceNotFoundException(
                                "Authenticated user not found"
                        )
                );

        Event event = eventRepository.findById(eventId)
                .orElseThrow(()->
                        new ResourceNotFoundException(
                                "Event not found with id: " + eventId
                        )
                );

        EventOrganiserEntity currentOrganizer =
                organizerRepository.findByEventIdAndUserId(
                        eventId, currentUser.getId()
                ).orElseThrow(()->
                        new AccessDeniedException(
                                "You are not an organiser of this event"
                        )
                );

        if(currentOrganizer.getRole() != OrganiserRole.OWNER &&
                currentOrganizer.getRole() != OrganiserRole.ADMIN){
            throw new AccessDeniedException("Only Owner or Admins can add organisers");
        }

        if (currentOrganizer.getRole() == OrganiserRole.ADMIN &&
                request.role() == OrganiserRole.ADMIN) {

            throw new AccessDeniedException(
                    "ADMIN cannot assign the ADMIN role"
            );
        }

        if(request.role() == OrganiserRole.OWNER){
            throw new IllegalArgumentException(
                    "OWNER role cannot be assigned"
            );
        }

        AppUser targetUser = userRepository.findById(request.userId())
                .orElseThrow(()->
                        new ResourceNotFoundException(
                                "User not found with id: " + request.userId()
                        )
                );

        if(organizerRepository.existsByEventIdAndUserId(eventId, targetUser.getId())){
            throw new OrganizerAlreadyExistsException(
                    "User is already an organiser of this event"
            );
        }

        EventOrganiserEntity organiser = new EventOrganiserEntity();
        organiser.setEvent(event);
        organiser.setUser(targetUser);
        organiser.setRole(request.role());

        EventOrganiserEntity saved = organizerRepository.save(organiser);

        return mapToResponse(saved);
    }

    @Override
    public List<EventOrganizerResponse> getEventOrganizers(Long eventId){
        if(!eventRepository.existsById(eventId)){
            throw new ResourceNotFoundException(
                    "Event not found with id: "+eventId
            );
        }

        return organizerRepository.findByEventId(eventId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional
    public EventOrganizerResponse updateOrganizer(
            Long eventId,
            Long userId,
            UpdateOrganiserRoleRequest request
    ){
        AppUser currentUser = getCurrentUser();

        EventOrganiserEntity currentOrganizer = getOrganizer(eventId, currentUser.getId());

        EventOrganiserEntity targetOrganizer = getOrganizer(eventId, userId);

        validateManagementPermission(currentOrganizer, targetOrganizer);

        if(request.role() == OrganiserRole.OWNER){
            throw new IllegalArgumentException(
                    "Owner role cannot be assigned"
            );
        }
        targetOrganizer.setRole(request.role());
        EventOrganiserEntity saved = organizerRepository.save(targetOrganizer);
        return mapToResponse(saved);
    }

    private EventOrganizerResponse mapToResponse(EventOrganiserEntity organiser){
        AppUser user = organiser.getUser();

        return new EventOrganizerResponse(
                organiser.getId(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                organiser.getRole(),
                organiser.getCreatedAt()
        );
    }

    @Override
    @Transactional
    public void removeOrganizer(Long eventId, Long userId) {
        AppUser currentUser = getCurrentUser();
        EventOrganiserEntity currentOrganizer = getOrganizer(eventId, currentUser.getId());
        EventOrganiserEntity targetOrganizer = getOrganizer(eventId, userId);
        validateManagementPermission(currentOrganizer, targetOrganizer);
        organizerRepository.delete(targetOrganizer);
    }

    private AppUser getCurrentUser() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null ||
                !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Authentication required");
        }

        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Authenticated user not found"
                        )
                );
    }

    private EventOrganiserEntity getOrganizer(Long eventId, Long userId) {

        return organizerRepository.findByEventIdAndUserId(eventId, userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Organizer not found for this event"
                        )
                );
    }

    private void validateManagementPermission(EventOrganiserEntity currentOrganizer, EventOrganiserEntity targetOrganizer){
        OrganiserRole currentRole = currentOrganizer.getRole();
        OrganiserRole targetRole = targetOrganizer.getRole();

        if(currentRole!=OrganiserRole.ADMIN &&
                currentRole!=OrganiserRole.OWNER){
            throw new AccessDeniedException("Insufficient permissions");
        }

        if (currentRole == OrganiserRole.ADMIN &&
                (targetRole == OrganiserRole.OWNER ||
                        targetRole == OrganiserRole.ADMIN)){
            throw new AccessDeniedException("Insufficient permissions");
        }
        if(targetRole == OrganiserRole.OWNER){
            throw new IllegalArgumentException(
                    "OWNER cannot be modified or removed through this endpoint"
            );
        }
    }
}
