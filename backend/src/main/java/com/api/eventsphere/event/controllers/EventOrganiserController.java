package com.api.eventsphere.event.controllers;

import com.api.eventsphere.event.dto.request.AddEventOrganizerRequest;
import com.api.eventsphere.event.dto.request.UpdateOrganiserRoleRequest;
import com.api.eventsphere.event.dto.response.EventOrganizerResponse;
import com.api.eventsphere.event.services.EventOrganizerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/events/{eventId}/organisers")
public class EventOrganiserController {
    private final EventOrganizerService organizerService;

    public EventOrganiserController(EventOrganizerService organizerService) {
        this.organizerService = organizerService;
    }

    @PostMapping
    public ResponseEntity<EventOrganizerResponse> addOrganiser(
            @PathVariable Long eventId,
            @Valid @RequestBody AddEventOrganizerRequest request
    ){
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(organizerService.addOrganizer(eventId, request));
    }

    @GetMapping
    public ResponseEntity<List<EventOrganizerResponse>> getOrganizers(
            @PathVariable Long eventId
    ){
        return ResponseEntity.ok(
                organizerService.getEventOrganizers(eventId)
        );
    }

    @PutMapping("/{userId}")
    public ResponseEntity<EventOrganizerResponse> updateOrganizer(
            @PathVariable Long eventId,
            @PathVariable Long userId,
            @Valid @RequestBody UpdateOrganiserRoleRequest request
    ){
        return ResponseEntity.ok(
                organizerService.updateOrganizer(
                        eventId, userId, request
                )
        );
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<EventOrganizerResponse> deleteOrganizer(
            @PathVariable Long eventId,
            @PathVariable Long userId
    ){
        organizerService.removeOrganizer(eventId, userId);

        return ResponseEntity.noContent().build();
    }
}
