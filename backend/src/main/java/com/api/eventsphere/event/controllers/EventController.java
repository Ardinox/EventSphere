package com.api.eventsphere.event.controllers;

import com.api.eventsphere.common.qr.service.QrCodeService;
import com.api.eventsphere.event.dto.request.CreateEventRequest;
import com.api.eventsphere.event.dto.request.UpdateEventRequest;
import com.api.eventsphere.event.dto.response.EventAccessCodeResponse;
import com.api.eventsphere.event.dto.response.EventJoinPreviewResponse;
import com.api.eventsphere.event.dto.response.EventResponse;
import com.api.eventsphere.event.dto.response.EventShareResponse;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.services.EventAccessCodeService;
import com.api.eventsphere.event.services.EventJoinService;
import com.api.eventsphere.event.services.EventService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/v1/events")
public class EventController {

    private final EventService eventService;
    private final EventAccessCodeService accessCodeService;
    private final QrCodeService qrCodeService;
    private final EventJoinService eventJoinService;

    public EventController(
            EventService eventService,
            EventAccessCodeService accessCodeService,
            QrCodeService qrCodeService,
            EventJoinService eventJoinService
    ) {
        this.eventService = eventService;
        this.accessCodeService = accessCodeService;
        this.qrCodeService = qrCodeService;
        this.eventJoinService = eventJoinService;
    }

    @PostMapping
    public ResponseEntity<EventResponse> createEvent(@Valid @RequestBody CreateEventRequest request) {
        EventResponse response = eventService.createEvent(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<Page<EventResponse>> getAllEvents(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) EventStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "startDateTime") String sortBy,
            @RequestParam(defaultValue = "asc") String direction
    ) {
        if(page < 0) {
            throw new IllegalArgumentException("page must be greater than or equal to 0");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page size must be between 1 and 100"
            );
        }
        List<String> allowedSortFields = List.of(
                "title",
                "startDateTime",
                "endDateTime",
                "createdAt",
                "updatedAt"
        );
        if (!allowedSortFields.contains(sortBy)) {
            throw new IllegalArgumentException(
                    "Invalid sort field: " + sortBy
            );
        }

        if(!Objects.equals(direction, "asc") && !Objects.equals(direction, "desc")) {
            throw new IllegalArgumentException(
                    "Invalid direction: " + direction
            );
        }

        Sort.Direction sortDirection = Sort.Direction.fromString(direction);
        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(sortDirection, sortBy)
        );

        return ResponseEntity.ok(
                eventService.searchEvents(title, status, pageable)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventResponse> getEvent(@PathVariable Long id) {
        return ResponseEntity.ok(eventService.getEventById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<EventResponse> updateEvent(@PathVariable Long id, @Valid @RequestBody UpdateEventRequest request) {
        return ResponseEntity.ok(eventService.updateEvent(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEvent(@PathVariable Long id) {
        eventService.deleteEvent(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<EventResponse> publishEvent(@PathVariable Long id){
        EventResponse response = eventService.publishEvent(id);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/access-code/regenerate")
    public ResponseEntity<EventAccessCodeResponse> regenerateAccessCode(@PathVariable Long id){
        return ResponseEntity.ok(
                accessCodeService.regenerateCode(id)
        );
    }

    @GetMapping("/{id}/share")
    public ResponseEntity<EventShareResponse> getShareDetails(
            @PathVariable Long id
    ){
        return ResponseEntity.ok(
                accessCodeService.getShareDetails(id)
        );
    }

    @GetMapping(
            value="/{id}/share/qr",
            produces= MediaType.IMAGE_PNG_VALUE
    )
    public ResponseEntity<byte[]> getShareQrCode(
            @PathVariable Long id
    ){
        EventShareResponse shareDetails = accessCodeService.getShareDetails(id);

        byte[] qrImage = qrCodeService.generateQrCode(
                shareDetails.shareUrl(),
                400,
                400
        );

        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noStore())
                .body(qrImage);
    }

    @GetMapping("/join/{code}")
    public ResponseEntity<EventJoinPreviewResponse> getEventPreview(
            @PathVariable String code
    ){
        return ResponseEntity.ok(
                eventJoinService.getEventPreview(code)
        );
    }
}
