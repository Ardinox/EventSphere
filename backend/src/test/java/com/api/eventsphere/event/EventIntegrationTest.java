package com.api.eventsphere.event;


import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.repositories.EventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class EventIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventRepository eventRepository;

    @Test
    void createAndRetrieveEvent_shouldWorkEndToEnd() throws Exception {
        String title="Integration Event "+ UUID.randomUUID();

        String requestBody= """
                {
                    "title": "%s",
                    "description": "Integration testing event",
                    "startDateTime": "2027-08-15T10:00:00",
                    "endDateTime": "2027-08-15T17:00:00",
                    "venue": "Durgapur",
                    "capacity": 500
                }
                """.formatted(title);
        mockMvc.perform(post("/api/v1/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.title").value(title))
        .andExpect(jsonPath("$.status").value("DRAFT"));

        Event savedEvent = eventRepository.findByTitle(title)
                .stream()
                .findFirst()
                .orElseThrow(()->new AssertionError("Event was not saved"));

        assertNotNull(savedEvent.getId());
        assertEquals(title, savedEvent.getTitle());
        assertEquals(500, savedEvent.getCapacity());

        mockMvc.perform(get("/api/v1/events/{id}", savedEvent.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(savedEvent.getId()))
                .andExpect(jsonPath("$.title").value(title))
                .andExpect(jsonPath("$.capacity").value(500));
    }

    @Test
    void searchEvents_shouldFilterByTitleAndStatus() throws Exception{
        Event event = new Event();

        event.setTitle("Tech Conference");
        event.setDescription("Technology event");
        event.setStartDateTime(
                java.time.LocalDateTime.of(2027, 8, 15, 10, 0)
        );
        event.setEndDateTime(
                java.time.LocalDateTime.of(2027, 8, 15, 17, 0)
        );
        event.setVenue("Durgapur");
        event.setCapacity(500);
        event.setStatus(EventStatus.PUBLISHED);

        eventRepository.save(event);

        mockMvc.perform(get("/api/v1/events")
                        .param("title", "TECH")
                        .param("status", "PUBLISHED"))

                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title")
                        .value("Tech Conference"))
                .andExpect(jsonPath("$.content[0].status")
                        .value("PUBLISHED"));
    }
}
