package com.integratex.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.integratex.dto.IntegrationRequest;
import com.integratex.dto.IntegrationResponse;
import com.integratex.dto.TransactionResponse;
import com.integratex.service.ExecutionService;
import com.integratex.service.IntegrationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/integrations")
public class IntegrationController {

    private final IntegrationService integrationService;
    private final ExecutionService executionService;

    public IntegrationController(IntegrationService integrationService,
                                 ExecutionService executionService) {
        this.integrationService = integrationService;
        this.executionService = executionService;
    }

    @PostMapping
    public ResponseEntity<IntegrationResponse> create(@Valid @RequestBody IntegrationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(integrationService.create(request));
    }

    @GetMapping
    public List<IntegrationResponse> findAll() {
        return integrationService.findAll();
    }

    @GetMapping("/{id}")
    public IntegrationResponse findById(@PathVariable Long id) {
        return integrationService.findById(id);
    }

    @PutMapping("/{id}")
    public IntegrationResponse update(@PathVariable Long id,
                                      @Valid @RequestBody IntegrationRequest request) {
        return integrationService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        integrationService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /** The body is the raw JSON payload to send to the target API. It may be empty. */
    @PostMapping("/{id}/execute")
    public TransactionResponse execute(@PathVariable Long id,
                                       @RequestBody(required = false) String payload) {
        return executionService.execute(id, payload);
    }
}