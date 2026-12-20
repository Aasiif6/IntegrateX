package com.integratex.dto;

import java.time.LocalDateTime;

import com.integratex.entity.WebhookEvent;
import com.integratex.entity.WebhookProcessingStatus;

public record WebhookResponse(
        Long id,
        String eventId,
        String eventType,
        String payload,
        WebhookProcessingStatus processingStatus,
        LocalDateTime receivedAt
) {

    public static WebhookResponse from(WebhookEvent event) {
        return new WebhookResponse(
                event.getId(),
                event.getEventId(),
                event.getEventType(),
                event.getPayload(),
                event.getProcessingStatus(),
                event.getReceivedAt());
    }
}