
package com.api.eventsphere.event.controllers;

import com.api.eventsphere.common.exception.GlobalExceptionHandler;
import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.common.qr.service.QrCodeService;
import com.api.eventsphere.event.dto.request.CreateEventRequest;
import com.api.eventsphere.event.dto.request.UpdateEventRequest;
import com.api.eventsphere.event.dto.response.EventAccessCodeResponse;
import com.api.eventsphere.event.dto.response.EventJoinPreviewResponse;
import com.api.eventsphere.event.dto.response.EventResponse;
import com.api.eventsphere.event.dto.response.EventShareResponse;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.enums.EventVisibility;
import com.api.eventsphere.event.enums.RegistrationVerificationMode;
import com.api.eventsphere.event.services.EventAccessCodeService;
import com.api.eventsphere.event.services.EventJoinService;
import com.api.eventsphere.event.services.EventService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.*;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class EventControllerTest {

    @Mock
    private EventService eventService;

    @Mock EventAccessCodeService accessCodeService;

    @Mock
    private QrCodeService qrCodeService;

    @Mock
    private EventJoinService eventJoinService;

    @InjectMocks
    private EventController eventController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .standaloneSetup(eventController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    // Test : Create an event successfully
    @Test
    void createEvent_shouldReturnCreatedEvent() throws Exception {

        EventResponse response = createSampleResponse(1L, "Tech Conference");

        when(eventService.createEvent(any(CreateEventRequest.class)))
                .thenReturn(response);

        String requestBody = """
                {
                    "title": "Tech Conference",
                    "description": "A technology conference",
                    "startDateTime": "2027-08-15T10:00:00",
                    "endDateTime": "2027-08-15T17:00:00",
                    "venue": "Durgapur",
                    "capacity": 500
                }
                """;

        mockMvc.perform(post("/api/v1/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))

                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Tech Conference"))
                .andExpect(jsonPath("$.capacity").value(500))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.registrationVerificationMode").value("NONE"));;

        verify(eventService).createEvent(any(CreateEventRequest.class));
    }
    // Test : Reject invalid request data
    @Test
    void createEvent_shouldReturnBadRequestForInvalidData() throws Exception {

        String requestBody = """
                {
                    "title": "",
                    "description": "Invalid event",
                    "startDateTime": null,
                    "endDateTime": null,
                    "venue": "",
                    "capacity": -10
                }
                """;

        mockMvc.perform(post("/api/v1/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))

                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation Failed"))
                .andExpect(jsonPath("$.messages.title").exists())
                .andExpect(jsonPath("$.messages.startDateTime").exists())
                .andExpect(jsonPath("$.messages.capacity").exists());

        verifyNoInteractions(eventService);
    }
    // Test : Reject invalid visibility enum value
    @Test
    void createEvent_shouldReturnBadRequestForInvalidVisibility() throws Exception {
        String requestBody = """
                {
                    "title": "Tech Conference",
                    "description": "A technology conference",
                    "startDateTime": "2027-08-15T10:00:00",
                    "endDateTime": "2027-08-15T17:00:00",
                    "venue": "Durgapur",
                    "capacity": 500,
                    "visibility": "PUBLIC_ISH"
                }
                """;

        mockMvc.perform(post("/api/v1/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(eventService);
    }

    // Test : Reject invalid Verification Mode enum value
    @Test
    void createEvent_shouldReturnBadRequestForInvalidVerificationMode() throws Exception {
        String requestBody = """
                {
                    "title": "Tech Conference",
                    "description": "A technology conference",
                    "startDateTime": "2027-08-15T10:00:00",
                    "endDateTime": "2027-08-15T17:00:00",
                    "venue": "Durgapur",
                    "capacity": 500,
                    "registrationVerificationMode": "INVALID_MODE"
                }
                """;

        mockMvc.perform(post("/api/v1/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(eventService);
    }

    // Test : Reject invalid visibility enum value on update
    @Test
    void updateEvent_shouldReturnBadRequestForInvalidVisibility() throws Exception {
        String requestBody = """
                {
                    "title": "Updated Conference",
                    "description": "Updated conference details",
                    "startDateTime": "2027-08-15T10:00:00",
                    "endDateTime": "2027-08-15T18:00:00",
                    "venue": "Kolkata",
                    "capacity": 600,
                    "visibility": "INVALID"
                }
                """;

        mockMvc.perform(put("/api/v1/events/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(eventService);
    }

    // Test : Reject invalid Verification Mode enum value on update
    @Test
    void updateEvent_shouldReturnBadRequestForInvalidVerificationMode() throws Exception {
        String requestBody = """
                {
                    "title": "Updated Conference",
                    "description": "Updated conference details",
                    "startDateTime": "2027-08-15T10:00:00",
                    "endDateTime": "2027-08-15T18:00:00",
                    "venue": "Kolkata",
                    "capacity": 600,
                    "registrationVerificationMode": "INVALID_MODE"
                }
                """;

        mockMvc.perform(put("/api/v1/events/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(eventService);
    }

    // Test : Retrieve all events
    @Test
    void searchEvents_shouldApplyTitleAndStatusFilters() throws Exception {

        Pageable pageable = PageRequest.of(
                0,
                10,
                Sort.by(Sort.Direction.ASC, "startDateTime")
        );

        EventResponse event = createSampleResponse(
                1L,
                "Tech Conference"
        );

        Page<EventResponse> eventPage = new PageImpl<>(
                List.of(event),
                pageable,
                1
        );

        when(eventService.searchEvents(
                eq("tech"),
                eq(EventStatus.PUBLISHED),
                any(Pageable.class)
        )).thenReturn(eventPage);

        mockMvc.perform(get("/api/v1/events")
                        .param("title", "tech")
                        .param("status", "PUBLISHED"))

                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title")
                        .value("Tech Conference"));

        verify(eventService).searchEvents(
                eq("tech"),
                eq(EventStatus.PUBLISHED),
                any(Pageable.class)
        );
    }

    // Test : Retrieve an event by ID
    @Test
    void getEventById_shouldReturnEvent() throws Exception {

        EventResponse response = createSampleResponse(1L, "Tech Conference");

        when(eventService.getEventById(1L))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/events/1"))

                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Tech Conference"));

        verify(eventService).getEventById(1L);
    }

    // Test : Return 404 when event does not exist
    @Test
    void getEventById_shouldReturnNotFoundWhenEventDoesNotExist() throws Exception {

        when(eventService.getEventById(999L))
                .thenThrow(new ResourceNotFoundException("Event not found with ID: 999"));

        mockMvc.perform(get("/api/v1/events/999"))

                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message")
                        .value("Event not found with ID: 999"));

        verify(eventService).getEventById(999L);
    }

    // Test : Update an event
    @Test
    void updateEvent_shouldReturnUpdatedEvent() throws Exception {

        EventResponse response = createSampleResponse(1L, "Updated Conference");

        when(eventService.updateEvent(
                eq(1L),
                any(UpdateEventRequest.class)
        )).thenReturn(response);

        String requestBody = """
                {
                    "title": "Updated Conference",
                    "description": "Updated conference details",
                    "startDateTime": "2027-08-15T10:00:00",
                    "endDateTime": "2027-08-15T18:00:00",
                    "venue": "Kolkata",
                    "capacity": 600
                }
                """;

        mockMvc.perform(put("/api/v1/events/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))

                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Updated Conference"));

        verify(eventService).updateEvent(
                eq(1L),
                any(UpdateEventRequest.class)
        );
    }

    // Test : Delete an event
    @Test
    void deleteEvent_shouldReturnNoContent() throws Exception {

        doNothing().when(eventService).deleteEvent(1L);

        mockMvc.perform(delete("/api/v1/events/1"))

                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(eventService).deleteEvent(1L);
    }

    // Test : Publish an event
    @Test
    void publishEvent_shouldReturnPublishedEvent() throws Exception {
        EventResponse response =createSampleResponse(1L, "Developer Meetup", EventStatus.PUBLISHED);

        when(eventService.publishEvent(1L)).thenReturn(response);

        mockMvc.perform(post("/api/v1/events/1/publish"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Developer Meetup"))
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        verify(eventService).publishEvent(1L);
    }

    // Test : Returns 409 error when the event status is not 'DRAFT'
    @Test
    void publishEvent_shouldReturnConflictException() throws Exception {
        EventResponse response =createSampleResponse(1L, "Tech Conference", EventStatus.PUBLISHED);

        when(eventService.publishEvent(1L)).thenThrow(new IllegalStateException("Event is already published"));

        mockMvc.perform(post("/api/v1/events/1/publish"))
                .andExpect(status().isConflict());
        verify(eventService).publishEvent(1L);
    }

    @Test
    void regenerateAccessCodeShouldReturnOkWithNewAccessCode() throws Exception {
        Long eventId = 1L;
        EventAccessCodeResponse response = new EventAccessCodeResponse(
                eventId,
                "AB12CD34",
                "http://localhost:3000/join/AB12CD34",
                true,
                null
        );

        when(accessCodeService.regenerateCode(eventId)).thenReturn(response);

        mockMvc.perform(post("/api/v1/events/{id}/access-code/regenerate", eventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(eventId))
                .andExpect(jsonPath("$.code").value("AB12CD34"))
                .andExpect(jsonPath("$.shareUrl").value("http://localhost:3000/join/AB12CD34"))
                .andExpect(jsonPath("$.active").value(true));

        verify(accessCodeService).regenerateCode(eventId);
    }

    @Test
    void regenerateAccessCodeShouldReturnNotFoundWhenEventDoesNotExist() throws Exception {
        Long eventId = 99L;

        when(accessCodeService.regenerateCode(eventId))
                .thenThrow(new ResourceNotFoundException("Event not found with id: " + eventId));

        mockMvc.perform(post("/api/v1/events/{id}/access-code/regenerate", eventId))
                .andExpect(status().isNotFound());

        verify(accessCodeService).regenerateCode(eventId);
    }

    @Test
    void regenerateAccessCodeShouldReturnForbiddenWhenUserIsUnauthorized() throws Exception {
        Long eventId = 1L;

        when(accessCodeService.regenerateCode(eventId))
                .thenThrow(new AccessDeniedException("Only OWNER or ADMIN can regenerate access codes"));

        mockMvc.perform(post("/api/v1/events/{id}/access-code/regenerate", eventId))
                .andExpect(status().isForbidden());

        verify(accessCodeService).regenerateCode(eventId);
    }

    // Test : Retrieve share details successfully
    @Test
    void getShareDetails_shouldReturnOkWithShareResponse() throws Exception {
        Long eventId = 1L;
        EventShareResponse response = new EventShareResponse(
                eventId,
                "AB12CD34",
                "http://localhost:3000/join/AB12CD34",
                null
        );

        when(accessCodeService.getShareDetails(eventId)).thenReturn(response);

        mockMvc.perform(get("/api/v1/events/{id}/share", eventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(eventId))
                .andExpect(jsonPath("$.accessCode").value("AB12CD34"))
                .andExpect(jsonPath("$.shareUrl").value("http://localhost:3000/join/AB12CD34"));

        verify(accessCodeService).getShareDetails(eventId);
        verifyNoInteractions(qrCodeService);
    }

    // Test : Return 404 when event or active access code is not found for share details
    @Test
    void getShareDetails_shouldReturnNotFoundWhenEventDoesNotExist() throws Exception {
        Long eventId = 99L;

        when(accessCodeService.getShareDetails(eventId))
                .thenThrow(new ResourceNotFoundException("Event not found with id: " + eventId));

        mockMvc.perform(get("/api/v1/events/{id}/share", eventId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Event not found with id: " + eventId));

        verify(accessCodeService).getShareDetails(eventId);
        verifyNoInteractions(qrCodeService);
    }

    // Test : Return 403 when user is not OWNER or ADMIN for share details
    @Test
    void getShareDetails_shouldReturnForbiddenWhenUserIsUnauthorized() throws Exception {
        Long eventId = 1L;

        when(accessCodeService.getShareDetails(eventId))
                .thenThrow(new AccessDeniedException("Only OWNER or ADMIN can access event sharing details"));

        mockMvc.perform(get("/api/v1/events/{id}/share", eventId))
                .andExpect(status().isForbidden());

        verify(accessCodeService).getShareDetails(eventId);
        verifyNoInteractions(qrCodeService);
    }

    // Test : Retrieve QR code PNG successfully
    @Test
    void getShareQrCode_shouldReturnPngImageWithNoStoreCacheControl() throws Exception {
        Long eventId = 1L;
        String shareUrl = "http://localhost:3000/join/AB12CD34";
        EventShareResponse shareDetails = new EventShareResponse(
                eventId,
                "AB12CD34",
                shareUrl,
                null
        );
        byte[] fakePngBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47}; // PNG magic bytes

        when(accessCodeService.getShareDetails(eventId)).thenReturn(shareDetails);
        when(qrCodeService.generateQrCode(shareUrl, 400, 400)).thenReturn(fakePngBytes);

        mockMvc.perform(get("/api/v1/events/{id}/share/qr", eventId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue()))
                .andExpect(content().bytes(fakePngBytes));

        verify(accessCodeService).getShareDetails(eventId);
        verify(qrCodeService).generateQrCode(shareUrl, 400, 400);
    }

    // Test : Return 404 when event does not exist for QR code
    @Test
    void getShareQrCode_shouldReturnNotFoundWhenEventDoesNotExist() throws Exception {
        Long eventId = 99L;

        when(accessCodeService.getShareDetails(eventId))
                .thenThrow(new ResourceNotFoundException("Event not found with id: " + eventId));

        mockMvc.perform(get("/api/v1/events/{id}/share/qr", eventId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Event not found with id: " + eventId));

        verify(accessCodeService).getShareDetails(eventId);
        verifyNoInteractions(qrCodeService);
    }

    // Test : Return 403 when user is unauthorized for QR code
    @Test
    void getShareQrCode_shouldReturnForbiddenWhenUserIsUnauthorized() throws Exception {
        Long eventId = 1L;

        when(accessCodeService.getShareDetails(eventId))
                .thenThrow(new AccessDeniedException("Only OWNER or ADMIN can access event sharing details"));

        mockMvc.perform(get("/api/v1/events/{id}/share/qr", eventId))
                .andExpect(status().isForbidden());

        verify(accessCodeService).getShareDetails(eventId);
        verifyNoInteractions(qrCodeService);
    }

    // Helper method
    private EventResponse createSampleResponse(Long id, String title) {
        return new EventResponse(
                id,
                title,
                "Sample description",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 17, 0),
                "Durgapur",
                500,
                EventStatus.DRAFT,
                LocalDateTime.of(2026, 12, 19, 10, 0),
                LocalDateTime.of(2026, 12, 19, 10, 0),
                EventVisibility.PRIVATE,
                RegistrationVerificationMode.NONE
        );
    }

    private EventResponse createSampleResponse(Long id, String title, EventStatus status) {
        return new EventResponse(
                id,
                title,
                "A sample event",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 17, 0),
                "Auditorium",
                100,
                status,
                LocalDateTime.of(2026, 12, 19, 10, 0),
                LocalDateTime.of(2026, 12, 19, 10, 0),
                EventVisibility.PRIVATE,
                RegistrationVerificationMode.NONE
        );
    }

    // Test : Preview event by valid join code
    @Test
    void getEventPreview_shouldReturnEventPreview() throws Exception {
        EventJoinPreviewResponse response = new EventJoinPreviewResponse(
                "Tech Conference",
                "A technology conference",
                LocalDateTime.of(2027, 8, 15, 10, 0),
                LocalDateTime.of(2027, 8, 15, 17, 0),
                "Durgapur",
                EventVisibility.PRIVATE
        );

        when(eventJoinService.getEventPreview("JOIN123")).thenReturn(response);

        mockMvc.perform(get("/api/v1/events/join/JOIN123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Tech Conference"))
                .andExpect(jsonPath("$.description").value("A technology conference"))
                .andExpect(jsonPath("$.venue").value("Durgapur"))
                .andExpect(jsonPath("$.visibility").value("PRIVATE"));

        verify(eventJoinService).getEventPreview("JOIN123");
    }

    // Test : Propagate 404 when join code is invalid, inactive, or expired
    @Test
    void getEventPreview_shouldReturnNotFoundForInvalidOrExpiredCode() throws Exception {
        when(eventJoinService.getEventPreview("BADCODE"))
                .thenThrow(new ResourceNotFoundException("Invalid or inactive event access code"));

        mockMvc.perform(get("/api/v1/events/join/BADCODE"))
                .andExpect(status().isNotFound());

        verify(eventJoinService).getEventPreview("BADCODE");
    }

    // Test : Propagate 400 when join code is blank
    @Test
    void getEventPreview_shouldReturnBadRequestForBlankCode() throws Exception {
        when(eventJoinService.getEventPreview(" "))
                .thenThrow(new IllegalArgumentException("Access code must not be null or blank"));

        mockMvc.perform(get("/api/v1/events/join/{code}", " "))
                .andExpect(status().isBadRequest());

        verify(eventJoinService).getEventPreview(" ");
    }

    // Test : Propagate 409 when event is not published
    @Test
    void getEventPreview_shouldReturnConflictWhenEventNotPublished() throws Exception {
        when(eventJoinService.getEventPreview("DRAFTCODE"))
                .thenThrow(new IllegalStateException("This event is not currently available for joining"));

        mockMvc.perform(get("/api/v1/events/join/DRAFTCODE"))
                .andExpect(status().isConflict());

        verify(eventJoinService).getEventPreview("DRAFTCODE");
    }
}
