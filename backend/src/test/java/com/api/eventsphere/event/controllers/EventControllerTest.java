
package com.api.eventsphere.event.controllers;

import com.api.eventsphere.common.exception.GlobalExceptionHandler;
import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.event.dto.request.CreateEventRequest;
import com.api.eventsphere.event.dto.request.UpdateEventRequest;
import com.api.eventsphere.event.dto.response.EventResponse;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.services.EventService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.MediaType;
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

    // Test 1: Create an event successfully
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
                .andExpect(jsonPath("$.status").value("DRAFT"));

        verify(eventService).createEvent(any(CreateEventRequest.class));
    }

    // Test 2: Retrieve all events
    @Test
    void getAllEvents_shouldReturnEventList() throws Exception {

        EventResponse event1 = createSampleResponse(1L, "Tech Conference");
        EventResponse event2 = createSampleResponse(2L, "Developer Meetup");

        when(eventService.getAllEvents())
                .thenReturn(List.of(event1, event2));

        mockMvc.perform(get("/api/v1/events"))

                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Tech Conference"))
                .andExpect(jsonPath("$[1].title").value("Developer Meetup"));

        verify(eventService).getAllEvents();
    }

    // Test 3: Retrieve an event by ID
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

    // Test 4: Return 404 when event does not exist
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

    // Test 5: Update an event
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

    // Test 6: Delete an event
    @Test
    void deleteEvent_shouldReturnNoContent() throws Exception {

        doNothing().when(eventService).deleteEvent(1L);

        mockMvc.perform(delete("/api/v1/events/1"))

                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(eventService).deleteEvent(1L);
    }

    // Test 7: Reject invalid request data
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
                LocalDateTime.of(2026, 12, 19, 10, 0)
        );
    }
}
