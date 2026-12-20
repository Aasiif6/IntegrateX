package com.integratex.service;

import java.util.List;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.integratex.dto.WebhookResponse;
import com.integratex.entity.WebhookEvent;
import com.integratex.entity.WebhookProcessingStatus;
import com.integratex.exception.BadRequestException;
import com.integratex.exception.DuplicateResourceException;
import com.integratex.repository.WebhookEventRepository;

import tools.jackson.databind.json.JsonMapper;

@Service
public class WebhookService {

    private final WebhookEventRepository webhookEventRepository;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public WebhookService(WebhookEventRepository webhookEventRepository) {
        this.webhookEventRepository = webhookEventRepository;
    }

    /**
     * Receives a raw JSON webhook body such as
     * {"eventId":"evt_2001","eventType":"order.created", ...}.
     * Not wrapped in a database transaction on purpose, so a duplicate-key
     * failure can be caught and turned into a clean 409 response.
     */
    public WebhookResponse receive(String rawBody) {
        if (rawBody == null || rawBody.isBlank()) {
            throw new BadRequestException("Webhook body is empty");
        }

        Map<?, ?> json;
        try {
            json = jsonMapper.readValue(rawBody, Map.class);
        } catch (RuntimeException e) {
            throw new BadRequestException("Webhook body is not a valid JSON object");
        }

        String eventId = textField(json, "eventId");
        String eventType = textField(json, "eventType");

        if (webhookEventRepository.existsByEventId(eventId)) {
            throw new DuplicateResourceException("Webhook event '" + eventId + "' was already received");
        }

        WebhookEvent event = new WebhookEvent();
        event.setEventId(eventId);
        event.setEventType(eventType);
        event.setPayload(rawBody.trim());
        event.setProcessingStatus(WebhookProcessingStatus.RECEIVED);

        try {
            event = webhookEventRepository.save(event);
        } catch (DataIntegrityViolationException e) {
            // Two identical events arrived at the same moment; the unique constraint caught it.
            throw new DuplicateResourceException("Webhook event '" + eventId + "' was already received");
        }

        // The event is stored and valid, so mark it processed.
        event.setProcessingStatus(WebhookProcessingStatus.PROCESSED);
        return WebhookResponse.from(webhookEventRepository.save(event));
    }

    public List<WebhookResponse> findAll() {
        return webhookEventRepository.findAllByOrderByReceivedAtDesc().stream()
                .map(WebhookResponse::from)
                .toList();
    }

    private String textField(Map<?, ?> json, String name) {
        Object value = json.get(name);
        if (value instanceof String text && !text.isBlank()) {
            return text.trim();
        }
        throw new BadRequestException("Webhook JSON must contain a non-empty text field '" + name + "'");
    }
}