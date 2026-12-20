package com.integratex.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.integratex.dto.WebhookResponse;
import com.integratex.service.WebhookService;

@RestController
@RequestMapping("/api/webhooks")
public class WebhookController {

    private final WebhookService webhookService;

    public WebhookController(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    /** The body is the raw JSON event. It must contain "eventId" and "eventType". */
    @PostMapping("/receive")
    public ResponseEntity<WebhookResponse> receive(@RequestBody(required = false) String body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(webhookService.receive(body));
    }

    @GetMapping
    public List<WebhookResponse> findAll() {
        return webhookService.findAll();
    }
}