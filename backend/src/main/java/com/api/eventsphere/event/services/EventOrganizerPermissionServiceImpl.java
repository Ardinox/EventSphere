package com.api.eventsphere.event.services;

import com.api.eventsphere.event.entity.EventOrganiserEntity;
import com.api.eventsphere.event.enums.OrganiserRole;
import com.api.eventsphere.event.repositories.EventOrganizerRepository;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;

@Service
@Transactional(readOnly = true)
public class EventOrganizerPermissionServiceImpl implements EventOrganiserPermissionService {

    private final EventOrganizerRepository organizerRepository;
    private final UserRepository userRepository;

    public EventOrganizerPermissionServiceImpl(
            EventOrganizerRepository organizerRepository,
            UserRepository userRepository) {

        this.organizerRepository = organizerRepository;
        this.userRepository = userRepository;
    }

    @Override
    public OrganiserRole getCurrentUserRole(Long eventId) {
        return resolveCurrentUserRole(eventId);
    }

    @Override
    public void requireAnyRole(Long eventId, OrganiserRole... allowedRoles) {
        validateAndGetRole(eventId, allowedRoles);
    }

    @Override
    public OrganiserRole requireAndGetRole(Long eventId, OrganiserRole... allowedRoles) {
        return validateAndGetRole(eventId, allowedRoles);
    }

    private OrganiserRole validateAndGetRole(Long eventId, OrganiserRole... allowedRoles) {
        OrganiserRole currentRole = resolveCurrentUserRole(eventId);

        if (!Arrays.asList(allowedRoles).contains(currentRole)) {
            throw new AccessDeniedException(
                    "You do not have permission to perform this action"
            );
        }

        return currentRole;
    }

    private OrganiserRole resolveCurrentUserRole(Long eventId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Authentication required");
        }

        AppUser user = userRepository.findByEmail(
                        authentication.getName().trim().toLowerCase())
                .orElseThrow(() -> new AccessDeniedException("User not found"));

        EventOrganiserEntity organiser = organizerRepository
                .findByEventIdAndUserId(eventId, user.getId())
                .orElseThrow(() ->
                        new AccessDeniedException("You are not an organiser of this event"));

        return organiser.getRole();
    }
}