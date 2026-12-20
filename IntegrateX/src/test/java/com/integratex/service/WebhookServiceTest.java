package com.integratex.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.integratex.dto.WebhookResponse;
import com.integratex.entity.WebhookEvent;
import com.integratex.entity.WebhookProcessingStatus;
import com.integratex.exception.BadRequestException;
import com.integratex.exception.DuplicateResourceException;
import com.integratex.repository.WebhookEventRepository;

@ExtendWith(MockitoExtension.class)
class WebhookServiceTest {

    private static final String VALID_BODY =
            "{\"eventId\":\"evt_2001\",\"eventType\":\"order.created\",\"data\":{\"orderId\":\"ORD-1\"}}";

    @Mock
    private WebhookEventRepository webhookEventRepository;

    @InjectMocks
    private WebhookService service;

    @Test
    void receive_validEvent_isStoredAndMarkedProcessed() {
        when(webhookEventRepository.existsByEventId("evt_2001")).thenReturn(false);
        when(webhookEventRepository.save(any(WebhookEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        WebhookResponse response = service.receive(VALID_BODY);

        assertEquals("evt_2001", response.eventId());
        assertEquals("order.created", response.eventType());
        assertEquals(VALID_BODY, response.payload());
        assertEquals(WebhookProcessingStatus.PROCESSED, response.processingStatus());

        // Saved twice: once as RECEIVED, then again as PROCESSED.
        ArgumentCaptor<WebhookEvent> captor = ArgumentCaptor.forClass(WebhookEvent.class);
        verify(webhookEventRepository, times(2)).save(captor.capture());
        assertEquals("evt_2001", captor.getAllValues().get(0).getEventId());
    }

    @Test
    void receive_duplicateEventId_isRejectedAndNotSaved() {
        when(webhookEventRepository.existsByEventId("evt_2001")).thenReturn(true);

        DuplicateResourceException ex = assertThrows(DuplicateResourceException.class,
                () -> service.receive(VALID_BODY));

        assertEquals("Webhook event 'evt_2001' was already received", ex.getMessage());
        verify(webhookEventRepository, never()).save(any(WebhookEvent.class));
    }

    @Test
    void receive_uniqueConstraintViolation_isReportedAsDuplicate() {
        // The existence check passes, but another request wins the race to insert.
        when(webhookEventRepository.existsByEventId("evt_2001")).thenReturn(false);
        when(webhookEventRepository.save(any(WebhookEvent.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry 'evt_2001'"));

        assertThrows(DuplicateResourceException.class, () -> service.receive(VALID_BODY));
    }

    @Test
    void receive_missingEventId_isRejected() {
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.receive("{\"eventType\":\"order.created\"}"));

        assertEquals("Webhook JSON must contain a non-empty text field 'eventId'", ex.getMessage());
        verify(webhookEventRepository, never()).save(any(WebhookEvent.class));
    }

    @Test
    void receive_missingEventType_isRejected() {
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.receive("{\"eventId\":\"evt_2002\"}"));

        assertEquals("Webhook JSON must contain a non-empty text field 'eventType'", ex.getMessage());
    }

    @Test
    void receive_invalidJson_isRejected() {
        assertThrows(BadRequestException.class, () -> service.receive("this is not json"));

        verify(webhookEventRepository, never()).save(any(WebhookEvent.class));
    }

    @Test
    void receive_emptyBody_isRejected() {
        assertThrows(BadRequestException.class, () -> service.receive("   "));
        assertThrows(BadRequestException.class, () -> service.receive(null));
    }
}