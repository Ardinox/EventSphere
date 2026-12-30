package com.api.eventsphere.event;

import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventAccessCode;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.enums.EventVisibility;
import com.api.eventsphere.event.repositories.EventAccessCodeRepository;
import com.api.eventsphere.event.repositories.EventRepository;
import com.api.eventsphere.user.entities.AppUser;
import com.api.eventsphere.user.repositories.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class EventIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EventAccessCodeRepository accessCodeRepository;

    private AppUser testUser;

    @BeforeEach
    void setup() {
        testUser = new AppUser();
        testUser.setEmail("owner@example.com");
        testUser.setPasswordHash("password");
        testUser.setFullName("Owner");
        testUser = userRepository.save(testUser);
    }

    @Test
    void createAndRetrieveEvent_shouldWorkEndToEnd() throws Exception {
        String title = "Integration Event " + UUID.randomUUID();

        String requestBody = """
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
                        .with(user("owner@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value(title))
                .andExpect(jsonPath("$.status").value("DRAFT"));

        Event savedEvent = eventRepository.findByTitle(title)
                .stream()
                .findFirst()
                .orElseThrow(() -> new AssertionError("Event was not saved"));

        assertNotNull(savedEvent.getId());
        assertEquals(title, savedEvent.getTitle());
        assertEquals(500, savedEvent.getCapacity());

        // Event defaults to PRIVATE, so retrieve it as the owner
        mockMvc.perform(get("/api/v1/events/{id}", savedEvent.getId())
                        .with(user("owner@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(savedEvent.getId()))
                .andExpect(jsonPath("$.title").value(title))
                .andExpect(jsonPath("$.capacity").value(500));
    }

    @Test
    void getEventById_anonymousRequestToPrivateEvent_shouldReturn403Forbidden() throws Exception {
        Event privateEvent = new Event();
        privateEvent.setTitle("Private Integration Event");
        privateEvent.setDescription("Invite only");
        privateEvent.setStartDateTime(LocalDateTime.of(2027, 8, 15, 10, 0));
        privateEvent.setEndDateTime(LocalDateTime.of(2027, 8, 15, 17, 0));
        privateEvent.setVenue("Durgapur");
        privateEvent.setCapacity(50);
        privateEvent.setStatus(EventStatus.DRAFT);
        privateEvent.setVisibility(EventVisibility.PRIVATE);
        privateEvent.setCreatedBy(testUser);
        privateEvent = eventRepository.save(privateEvent);

        mockMvc.perform(get("/api/v1/events/{id}", privateEvent.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    void getAllEvents_shouldReturnOnlyPublicEvents() throws Exception {
        Event publicEvent = new Event();
        publicEvent.setTitle("Open Conference");
        publicEvent.setDescription("Open to everyone");
        publicEvent.setStartDateTime(LocalDateTime.of(2027, 8, 15, 10, 0));
        publicEvent.setEndDateTime(LocalDateTime.of(2027, 8, 15, 17, 0));
        publicEvent.setVenue("Durgapur");
        publicEvent.setCapacity(500);
        publicEvent.setStatus(EventStatus.PUBLISHED);
        publicEvent.setVisibility(EventVisibility.PUBLIC);
        publicEvent.setCreatedBy(testUser);
        eventRepository.save(publicEvent);

        Event privateEvent = new Event();
        privateEvent.setTitle("Secret Meetup");
        privateEvent.setDescription("Private event");
        privateEvent.setStartDateTime(LocalDateTime.of(2027, 8, 16, 10, 0));
        privateEvent.setEndDateTime(LocalDateTime.of(2027, 8, 16, 17, 0));
        privateEvent.setVenue("Durgapur");
        privateEvent.setCapacity(20);
        privateEvent.setStatus(EventStatus.DRAFT);
        privateEvent.setVisibility(EventVisibility.PRIVATE);
        privateEvent.setCreatedBy(testUser);
        eventRepository.save(privateEvent);

        mockMvc.perform(get("/api/v1/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.title == 'Open Conference')]").exists())
                .andExpect(jsonPath("$.content[?(@.title == 'Secret Meetup')]").doesNotExist());
    }

    @Test
    void searchEvents_shouldFilterByTitleAndStatus() throws Exception {
        Event event = new Event();
        event.setTitle("Tech Conference");
        event.setDescription("Technology event");
        event.setStartDateTime(LocalDateTime.of(2027, 8, 15, 10, 0));
        event.setEndDateTime(LocalDateTime.of(2027, 8, 15, 17, 0));
        event.setVenue("Durgapur");
        event.setCapacity(500);
        event.setStatus(EventStatus.PUBLISHED);
        event.setVisibility(EventVisibility.PUBLIC);
        event.setCreatedBy(testUser);

        eventRepository.save(event);

        mockMvc.perform(get("/api/v1/events")
                        .param("title", "TECH")
                        .param("status", "PUBLISHED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Tech Conference"))
                .andExpect(jsonPath("$.content[0].status").value("PUBLISHED"));
    }
    @Test
    void getShareDetailsAndQrCode_shouldWorkEndToEndForOwner() throws Exception {
        String title = "Shareable Event " + UUID.randomUUID();

        String requestBody = """
                {
                    "title": "%s",
                    "description": "Event with share link and QR",
                    "startDateTime": "2027-08-15T10:00:00",
                    "endDateTime": "2027-08-15T17:00:00",
                    "venue": "Durgapur",
                    "capacity": 200
                }
                """.formatted(title);

        mockMvc.perform(post("/api/v1/events")
                        .with(user("owner@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated());

        Event savedEvent = eventRepository.findByTitle(title)
                .stream()
                .findFirst()
                .orElseThrow(() -> new AssertionError("Event was not saved"));

        // 1. Verify share details endpoint
        mockMvc.perform(get("/api/v1/events/{id}/share", savedEvent.getId())
                        .with(user("owner@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(savedEvent.getId()))
                .andExpect(jsonPath("$.shareUrl").exists());

        // 2. Verify QR code PNG endpoint
        mockMvc.perform(get("/api/v1/events/{id}/share/qr", savedEvent.getId())
                        .with(user("owner@example.com")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue()))
                .andExpect(result -> {
                    byte[] body = result.getResponse().getContentAsByteArray();
                    // Verify non-empty PNG magic bytes (0x89 0x50 0x4E 0x47)
                    assertEquals((byte) 0x89, body[0]);
                    assertEquals((byte) 0x50, body[1]);
                    assertEquals((byte) 0x4E, body[2]);
                    assertEquals((byte) 0x47, body[3]);
                });
    }

    @Test
    void anonymousUser_canPreviewPublishedPrivateEventByCode_butNotById() throws Exception {
        Event privateEvent = new Event();
        privateEvent.setTitle("Published Private Event");
        privateEvent.setDescription("Accessible only via valid join code");
        privateEvent.setStartDateTime(LocalDateTime.of(2027, 8, 15, 10, 0));
        privateEvent.setEndDateTime(LocalDateTime.of(2027, 8, 15, 17, 0));
        privateEvent.setVenue("Durgapur");
        privateEvent.setCapacity(50);
        privateEvent.setStatus(EventStatus.PUBLISHED);
        privateEvent.setVisibility(EventVisibility.PRIVATE);
        privateEvent.setCreatedBy(testUser);
        privateEvent = eventRepository.save(privateEvent);

        EventAccessCode accessCode = new EventAccessCode();
        accessCode.setCode("P8RVJ46K");
        accessCode.setEvent(privateEvent);
        accessCode.setActive(true);
        accessCode.setExpiresAt(LocalDateTime.now().plusDays(1));
        accessCodeRepository.save(accessCode);

        // 1. Anonymous user CAN preview the published private event using its valid code
        mockMvc.perform(get("/api/v1/events/join/{code}", "P8RVJ46K"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Published Private Event"))
                .andExpect(jsonPath("$.description").value("Accessible only via valid join code"))
                .andExpect(jsonPath("$.venue").value("Durgapur"))
                .andExpect(jsonPath("$.visibility").value("PRIVATE"));

        // 2. Same anonymous user CANNOT retrieve it via the ordinary event-by-ID endpoint
        mockMvc.perform(get("/api/v1/events/{id}", privateEvent.getId()))
                .andExpect(status().isForbidden());
    }
}