package com.api.eventsphere.event.services;

import com.api.eventsphere.common.exception.ResourceNotFoundException;
import com.api.eventsphere.event.dto.response.EventJoinPreviewResponse;
import com.api.eventsphere.event.entity.Event;
import com.api.eventsphere.event.entity.EventAccessCode;
import com.api.eventsphere.event.enums.EventStatus;
import com.api.eventsphere.event.enums.EventVisibility;
import com.api.eventsphere.event.repositories.EventAccessCodeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventJoinServiceImplTest {

    @Mock
    private EventAccessCodeRepository accessCodeRepository;

    @InjectMocks
    private EventJoinServiceImpl eventJoinService;

    private Event createEvent(EventStatus status, EventVisibility visibility) {
        Event event = new Event();
        event.setTitle("Tech Conference");
        event.setDescription("Annual developer conference");
        event.setStartDateTime(LocalDateTime.of(2027, 8, 15, 10, 0));
        event.setEndDateTime(LocalDateTime.of(2027, 8, 15, 17, 0));
        event.setVenue("Durgapur");
        event.setStatus(status);
        event.setVisibility(visibility);
        return event;
    }

    private EventAccessCode createAccessCode(String code, Event event, LocalDateTime expiresAt) {
        EventAccessCode accessCode = new EventAccessCode();
        accessCode.setCode(code);
        accessCode.setEvent(event);
        accessCode.setActive(true);
        accessCode.setExpiresAt(expiresAt);
        return accessCode;
    }

    @Test
    void getEventPreview_shouldReturnPreviewForValidPublicEventCode() {
        Event event = createEvent(EventStatus.PUBLISHED, EventVisibility.PUBLIC);
        EventAccessCode accessCode = createAccessCode("PUB123", event, LocalDateTime.now().plusDays(1));

        when(accessCodeRepository.findByCodeAndActiveTrue("PUB123"))
                .thenReturn(Optional.of(accessCode));

        EventJoinPreviewResponse response = eventJoinService.getEventPreview("PUB123");

        assertNotNull(response);
        assertEquals(event.getTitle(), response.title());
        assertEquals(event.getDescription(), response.description());
        assertEquals(event.getStartDateTime(), response.startDateTime());
        assertEquals(event.getEndDateTime(), response.endDateTime());
        assertEquals(event.getVenue(), response.venue());
        assertEquals(EventVisibility.PUBLIC, response.visibility());
        verify(accessCodeRepository).findByCodeAndActiveTrue("PUB123");
    }

    @Test
    void getEventPreview_shouldReturnPreviewForValidPrivateEventCode() {
        Event event = createEvent(EventStatus.PUBLISHED, EventVisibility.PRIVATE);
        EventAccessCode accessCode = createAccessCode("PRIV123", event, LocalDateTime.now().plusDays(1));

        when(accessCodeRepository.findByCodeAndActiveTrue("PRIV123"))
                .thenReturn(Optional.of(accessCode));

        EventJoinPreviewResponse response = eventJoinService.getEventPreview("PRIV123");

        assertNotNull(response);
        assertEquals(event.getTitle(), response.title());
        assertEquals(event.getDescription(), response.description());
        assertEquals(event.getStartDateTime(), response.startDateTime());
        assertEquals(event.getEndDateTime(), response.endDateTime());
        assertEquals(event.getVenue(), response.venue());
        assertEquals(EventVisibility.PRIVATE, response.visibility());
        verify(accessCodeRepository).findByCodeAndActiveTrue("PRIV123");
    }

    @Test
    void getEventPreview_shouldNormalizeLowercaseCode() {
        Event event = createEvent(EventStatus.PUBLISHED, EventVisibility.PUBLIC);
        EventAccessCode accessCode = createAccessCode("ABC123", event, null);

        when(accessCodeRepository.findByCodeAndActiveTrue("ABC123"))
                .thenReturn(Optional.of(accessCode));

        EventJoinPreviewResponse response = eventJoinService.getEventPreview("abc123");

        assertNotNull(response);
        assertEquals(event.getTitle(), response.title());
        verify(accessCodeRepository).findByCodeAndActiveTrue("ABC123");
    }

    @Test
    void getEventPreview_shouldThrowNotFoundForInvalidCode() {
        when(accessCodeRepository.findByCodeAndActiveTrue("INVALID"))
                .thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(
                ResourceNotFoundException.class,
                () -> eventJoinService.getEventPreview("INVALID")
        );

        assertEquals("Invalid or inactive event access code", ex.getMessage());
        verify(accessCodeRepository).findByCodeAndActiveTrue("INVALID");
    }

    @Test
    void getEventPreview_shouldThrowNotFoundForInactiveCode() {
        when(accessCodeRepository.findByCodeAndActiveTrue("INACTIVE"))
                .thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(
                ResourceNotFoundException.class,
                () -> eventJoinService.getEventPreview("INACTIVE")
        );

        assertEquals("Invalid or inactive event access code", ex.getMessage());
        verify(accessCodeRepository).findByCodeAndActiveTrue("INACTIVE");
    }

    @Test
    void getEventPreview_shouldThrowNotFoundForExpiredCode() {
        Event event = createEvent(EventStatus.PUBLISHED, EventVisibility.PUBLIC);
        EventAccessCode accessCode = createAccessCode("EXPIRED", event, LocalDateTime.now().minusMinutes(1));

        when(accessCodeRepository.findByCodeAndActiveTrue("EXPIRED"))
                .thenReturn(Optional.of(accessCode));

        ResourceNotFoundException ex = assertThrows(
                ResourceNotFoundException.class,
                () -> eventJoinService.getEventPreview("EXPIRED")
        );

        assertEquals("Event access code expired", ex.getMessage());
        verify(accessCodeRepository).findByCodeAndActiveTrue("EXPIRED");
    }

    @Test
    void getEventPreview_shouldThrowIllegalArgumentForNullCode() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> eventJoinService.getEventPreview(null)
        );

        assertEquals("Access code must not be null or blank", ex.getMessage());
        verifyNoInteractions(accessCodeRepository);
    }

    @Test
    void getEventPreview_shouldThrowIllegalArgumentForBlankCode() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> eventJoinService.getEventPreview("   ")
        );

        assertEquals("Access code must not be null or blank", ex.getMessage());
        verifyNoInteractions(accessCodeRepository);
    }

    @Test
    void getEventPreview_shouldThrowIllegalStateForDraftEvent() {
        Event event = createEvent(EventStatus.DRAFT, EventVisibility.PUBLIC);
        EventAccessCode accessCode = createAccessCode("DRAFT1", event, LocalDateTime.now().plusDays(1));

        when(accessCodeRepository.findByCodeAndActiveTrue("DRAFT1"))
                .thenReturn(Optional.of(accessCode));

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> eventJoinService.getEventPreview("DRAFT1")
        );

        assertEquals("This event is not currently available for joining", ex.getMessage());
    }

    @Test
    void getEventPreview_shouldThrowIllegalStateForCancelledEvent() {
        Event event = createEvent(EventStatus.CANCELLED, EventVisibility.PUBLIC);
        EventAccessCode accessCode = createAccessCode("CANCEL1", event, LocalDateTime.now().plusDays(1));

        when(accessCodeRepository.findByCodeAndActiveTrue("CANCEL1"))
                .thenReturn(Optional.of(accessCode));

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> eventJoinService.getEventPreview("CANCEL1")
        );

        assertEquals("This event is not currently available for joining", ex.getMessage());
    }

    @Test
    void getEventPreview_shouldThrowIllegalStateForCompletedEvent() {
        Event event = createEvent(EventStatus.COMPLETED, EventVisibility.PUBLIC);
        EventAccessCode accessCode = createAccessCode("DONE1", event, LocalDateTime.now().plusDays(1));

        when(accessCodeRepository.findByCodeAndActiveTrue("DONE1"))
                .thenReturn(Optional.of(accessCode));

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> eventJoinService.getEventPreview("DONE1")
        );

        assertEquals("This event is not currently available for joining", ex.getMessage());
    }
}
