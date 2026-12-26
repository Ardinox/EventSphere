package com.api.eventsphere.event.controllers;

import com.api.eventsphere.event.dto.request.AddEventOrganizerRequest;
import com.api.eventsphere.event.dto.request.UpdateOrganiserRoleRequest;
import com.api.eventsphere.event.dto.response.EventOrganizerResponse;
import com.api.eventsphere.event.enums.OrganiserRole;
import com.api.eventsphere.event.services.EventOrganizerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(EventOrganiserController.class)
@AutoConfigureMockMvc(addFilters = false) // Disables security filters for isolated controller testing
class EventOrganiserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper objectMapper;

    @MockitoBean // Use @MockBean if on Spring Boot < 3.4
    private EventOrganizerService organizerService;

    private final Long eventId = 1L;
    private final Long userId = 20L;
    private EventOrganizerResponse sampleResponse;

    @BeforeEach
    void setUp() {
        sampleResponse = new EventOrganizerResponse(
                100L,
                userId,
                "Target User",
                "target@example.com",
                OrganiserRole.ADMIN,
                LocalDateTime.now()
        );
    }

    @Nested
    @DisplayName("POST /api/v1/events/{eventId}/organisers")
    class AddOrganiserTests {

        @Test
        @DisplayName("Should return 201 Created and organizer response")
        void addOrganiser_success() throws Exception {
            AddEventOrganizerRequest request = new AddEventOrganizerRequest(userId, OrganiserRole.ADMIN);

            when(organizerService.addOrganizer(eq(eventId), any(AddEventOrganizerRequest.class)))
                    .thenReturn(sampleResponse);

            mockMvc.perform(post("/api/v1/events/{eventId}/organisers", eventId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.id").value(sampleResponse.id()))
                    .andExpect(jsonPath("$.userId").value(sampleResponse.userId()))
                    .andExpect(jsonPath("$.fullName").value(sampleResponse.fullName()))
                    .andExpect(jsonPath("$.email").value(sampleResponse.email()))
                    .andExpect(jsonPath("$.role").value(sampleResponse.role().name()));

            verify(organizerService).addOrganizer(eq(eventId), eq(request));
        }

        @Test
        @DisplayName("Should return 400 Bad Request when request body is invalid")
        void addOrganiser_invalidRequest() throws Exception {
            // Adjust if your DTO allows nulls (e.g., if @NotNull isn't present on fields)
            AddEventOrganizerRequest invalidRequest = new AddEventOrganizerRequest(null, null);

            mockMvc.perform(post("/api/v1/events/{eventId}/organisers", eventId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalidRequest)))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(organizerService);
        }
    }

    @Nested
    @DisplayName("GET /api/v1/events/{eventId}/organisers")
    class GetOrganizersTests {

        @Test
        @DisplayName("Should return 200 OK and list of organizers")
        void getOrganizers_success() throws Exception {
            EventOrganizerResponse secondResponse = new EventOrganizerResponse(
                    101L,
                    30L,
                    "Second User",
                    "second@example.com",
                    OrganiserRole.OWNER,
                    LocalDateTime.now()
            );

            when(organizerService.getEventOrganizers(eventId))
                    .thenReturn(List.of(sampleResponse, secondResponse));

            mockMvc.perform(get("/api/v1/events/{eventId}/organisers", eventId))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[0].id").value(sampleResponse.id()))
                    .andExpect(jsonPath("$[0].email").value(sampleResponse.email()))
                    .andExpect(jsonPath("$[1].id").value(secondResponse.id()))
                    .andExpect(jsonPath("$[1].role").value(secondResponse.role().name()));

            verify(organizerService).getEventOrganizers(eventId);
        }

        @Test
        @DisplayName("Should return 200 OK and empty list when no organizers exist")
        void getOrganizers_emptyList() throws Exception {
            when(organizerService.getEventOrganizers(eventId)).thenReturn(List.of());

            mockMvc.perform(get("/api/v1/events/{eventId}/organisers", eventId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(0));

            verify(organizerService).getEventOrganizers(eventId);
        }
    }

    @Nested
    @DisplayName("PUT /api/v1/events/{eventId}/organisers/{userId}")
    class UpdateOrganizerTests {

        @Test
        @DisplayName("Should return 200 OK and updated organizer response")
        void updateOrganizer_success() throws Exception {
            UpdateOrganiserRoleRequest request = new UpdateOrganiserRoleRequest(OrganiserRole.ADMIN);

            when(organizerService.updateOrganizer(eq(eventId), eq(userId), any(UpdateOrganiserRoleRequest.class)))
                    .thenReturn(sampleResponse);

            mockMvc.perform(put("/api/v1/events/{eventId}/organisers/{userId}", eventId, userId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.id").value(sampleResponse.id()))
                    .andExpect(jsonPath("$.role").value(OrganiserRole.ADMIN.name()));

            verify(organizerService).updateOrganizer(eq(eventId), eq(userId), eq(request));
        }

        @Test
        @DisplayName("Should return 400 Bad Request when role is missing")
        void updateOrganizer_invalidRequest() throws Exception {
            UpdateOrganiserRoleRequest invalidRequest = new UpdateOrganiserRoleRequest(null);

            mockMvc.perform(put("/api/v1/events/{eventId}/organisers/{userId}", eventId, userId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalidRequest)))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(organizerService);
        }
    }

    @Nested
    @DisplayName("DELETE /api/v1/events/{eventId}/organisers/{userId}")
    class DeleteOrganizerTests {

        @Test
        @DisplayName("Should return 204 No Content on successful deletion")
        void deleteOrganizer_success() throws Exception {
            doNothing().when(organizerService).removeOrganizer(eventId, userId);

            mockMvc.perform(delete("/api/v1/events/{eventId}/organisers/{userId}", eventId, userId))
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));

            verify(organizerService).removeOrganizer(eventId, userId);
        }
    }
}