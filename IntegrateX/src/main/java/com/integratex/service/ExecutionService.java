package com.integratex.service;

import java.net.URI;
import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.integratex.dto.TransactionResponse;
import com.integratex.entity.HttpMethodType;
import com.integratex.entity.Integration;
import com.integratex.entity.Transaction;
import com.integratex.entity.TransactionStatus;
import com.integratex.exception.BadRequestException;
import com.integratex.exception.ResourceNotFoundException;
import com.integratex.repository.TransactionRepository;

/**
 * Executes outgoing API calls and records every attempt as a Transaction.
 * The HTTP call is deliberately NOT inside a database transaction, so no
 * database connection is held open while waiting on a slow remote API.
 */
@Service
public class ExecutionService {

    private static final int MAX_ERROR_LENGTH = 1900;

    private final RestClient restClient;
    private final IntegrationService integrationService;
    private final TransactionRepository transactionRepository;

    public ExecutionService(RestClient restClient,
                            IntegrationService integrationService,
                            TransactionRepository transactionRepository) {
        this.restClient = restClient;
        this.integrationService = integrationService;
        this.transactionRepository = transactionRepository;
    }

    /** Runs the integration once and saves the outcome as a new transaction. */
    public TransactionResponse execute(Long integrationId, String payload) {
        Integration integration = integrationService.getEntity(integrationId);
        ensureActive(integration);

        String requestBody = normalisePayload(integration, payload);
        Outcome outcome = call(integration, requestBody);

        Transaction tx = new Transaction();
        tx.setIntegration(integration);
        tx.setRequestPayload(requestBody);
        tx.setRetryCount(0);
        apply(tx, outcome);

        return TransactionResponse.from(transactionRepository.save(tx));
    }

    /** Re-runs a FAILED transaction with its original payload and updates the same record. */
    public TransactionResponse retry(Long transactionId) {
        Transaction tx = transactionRepository.findWithIntegrationById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Transaction not found with id " + transactionId));

        if (tx.getStatus() != TransactionStatus.FAILED) {
            throw new BadRequestException("Only FAILED transactions can be retried");
        }
        Integration integration = tx.getIntegration();
        ensureActive(integration);

        Outcome outcome = call(integration, tx.getRequestPayload());

        tx.setRetryCount(tx.getRetryCount() + 1);
        apply(tx, outcome);

        return TransactionResponse.from(transactionRepository.save(tx));
    }

    // ------------------------------------------------------------------ helpers

    private void ensureActive(Integration integration) {
        if (!integration.isActive()) {
            throw new BadRequestException(
                    "Integration '" + integration.getName() + "' is inactive. Activate it before executing.");
        }
    }

    /** GET requests carry no body. POST requests default to an empty JSON object. */
    private String normalisePayload(Integration integration, String payload) {
        if (integration.getHttpMethod() == HttpMethodType.GET) {
            return null;
        }
        return (payload == null || payload.isBlank()) ? "{}" : payload.trim();
    }

    private void apply(Transaction tx, Outcome outcome) {
        tx.setStatus(outcome.status());
        tx.setHttpStatusCode(outcome.httpStatusCode());
        tx.setResponsePayload(outcome.responseBody());
        tx.setErrorMessage(outcome.errorMessage());
        tx.setExecutionTime(outcome.millis());
    }

    private Outcome call(Integration integration, String requestBody) {
        long start = System.nanoTime();
        try {
            RestClient.RequestBodySpec spec = restClient
                    .method(HttpMethod.valueOf(integration.getHttpMethod().name()))
                    .uri(URI.create(integration.getEndpointUrl()))
                    .accept(MediaType.APPLICATION_JSON);

            if (requestBody != null) {
                spec = spec.contentType(MediaType.APPLICATION_JSON).body(requestBody);
            }

            // exchange() hands back every response, including 4xx/5xx, without throwing.
            RawResponse raw = spec.exchange((request, response) -> new RawResponse(
                    response.getStatusCode().value(),
                    new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8)));

            long millis = elapsedMillis(start);
            boolean ok = raw.statusCode() >= 200 && raw.statusCode() < 300;
            return new Outcome(
                    ok ? TransactionStatus.SUCCESS : TransactionStatus.FAILED,
                    raw.statusCode(),
                    raw.body(),
                    ok ? null : truncate("HTTP " + raw.statusCode() + ": " + raw.body()),
                    millis);

        } catch (RuntimeException e) {
            // Timeouts, connection refused, bad URL, etc.
            return new Outcome(
                    TransactionStatus.FAILED,
                    null,
                    null,
                    truncate(e.getClass().getSimpleName() + ": " + e.getMessage()),
                    elapsedMillis(start));
        }
    }

    private long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    private String truncate(String text) {
        if (text == null) {
            return null;
        }
        return text.length() <= MAX_ERROR_LENGTH ? text : text.substring(0, MAX_ERROR_LENGTH);
    }

    private record RawResponse(int statusCode, String body) {
    }

    private record Outcome(TransactionStatus status, Integer httpStatusCode,
                           String responseBody, String errorMessage, long millis) {
    }
}