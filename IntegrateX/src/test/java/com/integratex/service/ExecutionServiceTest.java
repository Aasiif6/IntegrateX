package com.integratex.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.integratex.dto.TransactionResponse;
import com.integratex.entity.HttpMethodType;
import com.integratex.entity.Integration;
import com.integratex.entity.Transaction;
import com.integratex.entity.TransactionStatus;
import com.integratex.exception.BadRequestException;
import com.integratex.exception.ResourceNotFoundException;
import com.integratex.repository.TransactionRepository;

@ExtendWith(MockitoExtension.class)
class ExecutionServiceTest {

    private static final String PAYMENT_URL = "http://localhost:8080/mock-api/payments";

    @Mock
    private IntegrationService integrationService;

    @Mock
    private TransactionRepository transactionRepository;

    private MockRestServiceServer server;
    private ExecutionService service;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        service = new ExecutionService(builder.build(), integrationService, transactionRepository);
    }

    private Integration paymentIntegration(boolean active) {
        Integration integration = new Integration();
        integration.setId(1L);
        integration.setName("Payment Gateway");
        integration.setEndpointUrl(PAYMENT_URL);
        integration.setHttpMethod(HttpMethodType.POST);
        integration.setActive(active);
        return integration;
    }

    private Transaction failedTransaction(Integration integration, int retryCount) {
        Transaction tx = new Transaction();
        tx.setId(50L);
        tx.setIntegration(integration);
        tx.setRequestPayload("{\"orderId\":\"ORD-9\",\"amount\":500}");
        tx.setStatus(TransactionStatus.FAILED);
        tx.setHttpStatusCode(500);
        tx.setErrorMessage("HTTP 500: gateway error");
        tx.setRetryCount(retryCount);
        return tx;
    }

    // --------------------------------------------------------------- execute

    @Test
    void execute_successfulCall_savesSuccessTransaction() {
        when(integrationService.getEntity(1L)).thenReturn(paymentIntegration(true));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        server.expect(requestTo(PAYMENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string("{\"orderId\":\"ORD-1\",\"amount\":2500}"))
                .andRespond(withSuccess("{\"status\":\"APPROVED\"}", MediaType.APPLICATION_JSON));

        TransactionResponse result = service.execute(1L, "{\"orderId\":\"ORD-1\",\"amount\":2500}");

        assertEquals(TransactionStatus.SUCCESS, result.status());
        assertEquals(200, result.httpStatusCode());
        assertEquals("{\"status\":\"APPROVED\"}", result.responsePayload());
        assertEquals("{\"orderId\":\"ORD-1\",\"amount\":2500}", result.requestPayload());
        assertNull(result.errorMessage());
        assertEquals(0, result.retryCount());
        assertNotNull(result.executionTime());
        server.verify();
    }

    @Test
    void execute_httpErrorResponse_savesFailedTransactionWithStatusCode() {
        when(integrationService.getEntity(1L)).thenReturn(paymentIntegration(true));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        server.expect(requestTo(PAYMENT_URL))
                .andRespond(withStatus(HttpStatusCode.valueOf(422))
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"status\":\"DECLINED\",\"reason\":\"Amount exceeds limit\"}"));

        TransactionResponse result = service.execute(1L, "{\"amount\":999999}");

        assertEquals(TransactionStatus.FAILED, result.status());
        assertEquals(422, result.httpStatusCode());
        assertTrue(result.errorMessage().startsWith("HTTP 422"));
        assertTrue(result.responsePayload().contains("DECLINED"));
        server.verify();
    }

    @Test
    void execute_networkFailure_savesFailedTransactionWithoutStatusCode() {
        when(integrationService.getEntity(1L)).thenReturn(paymentIntegration(true));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        server.expect(requestTo(PAYMENT_URL))
                .andRespond(request -> {
                    throw new IOException("Connection refused");
                });

        TransactionResponse result = service.execute(1L, "{}");

        assertEquals(TransactionStatus.FAILED, result.status());
        assertNull(result.httpStatusCode());
        assertNull(result.responsePayload());
        assertTrue(result.errorMessage().contains("Connection refused"));
    }

    @Test
    void execute_inactiveIntegration_isRejectedWithoutCallingApi() {
        when(integrationService.getEntity(1L)).thenReturn(paymentIntegration(false));

        assertThrows(BadRequestException.class, () -> service.execute(1L, "{}"));

        verify(transactionRepository, never()).save(any(Transaction.class));
        server.verify(); // no request was expected, and none was made
    }

    // ----------------------------------------------------------------- retry

    @Test
    void retry_failedTransaction_reusesOriginalPayloadAndUpdatesSameRecord() {
        Integration integration = paymentIntegration(true);
        Transaction failed = failedTransaction(integration, 1);
        when(transactionRepository.findWithIntegrationById(50L)).thenReturn(Optional.of(failed));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        server.expect(requestTo(PAYMENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string("{\"orderId\":\"ORD-9\",\"amount\":500}"))
                .andRespond(withSuccess("{\"status\":\"APPROVED\"}", MediaType.APPLICATION_JSON));

        TransactionResponse result = service.retry(50L);

        assertEquals(50L, result.id());                       // same record, not a new one
        assertEquals(TransactionStatus.SUCCESS, result.status());
        assertEquals(200, result.httpStatusCode());
        assertEquals(2, result.retryCount());                 // 1 -> 2
        assertNull(result.errorMessage());                    // error cleared on success
        server.verify();
    }

    @Test
    void retry_stillFailing_incrementsRetryCountAndStaysFailed() {
        Transaction failed = failedTransaction(paymentIntegration(true), 0);
        when(transactionRepository.findWithIntegrationById(50L)).thenReturn(Optional.of(failed));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        server.expect(requestTo(PAYMENT_URL))
                .andRespond(withStatus(HttpStatusCode.valueOf(500)).body("gateway error"));

        TransactionResponse result = service.retry(50L);

        assertEquals(TransactionStatus.FAILED, result.status());
        assertEquals(500, result.httpStatusCode());
        assertEquals(1, result.retryCount());
    }

    @Test
    void retry_successTransaction_isRejected() {
        Transaction success = failedTransaction(paymentIntegration(true), 0);
        success.setStatus(TransactionStatus.SUCCESS);
        when(transactionRepository.findWithIntegrationById(50L)).thenReturn(Optional.of(success));

        assertThrows(BadRequestException.class, () -> service.retry(50L));

        verify(transactionRepository, never()).save(any(Transaction.class));
    }

    @Test
    void retry_unknownTransaction_throwsNotFound() {
        when(transactionRepository.findWithIntegrationById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.retry(404L));
    }
}