package com.integratex.config;

import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.integratex.entity.HttpMethodType;
import com.integratex.entity.Integration;
import com.integratex.entity.Transaction;
import com.integratex.entity.TransactionStatus;
import com.integratex.entity.WebhookEvent;
import com.integratex.entity.WebhookProcessingStatus;
import com.integratex.repository.IntegrationRepository;
import com.integratex.repository.TransactionRepository;
import com.integratex.repository.WebhookEventRepository;

/**
 * Inserts demo data on first start only. If any integration already exists,
 * nothing is inserted, so restarting the app never creates duplicates.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final IntegrationRepository integrationRepository;
    private final TransactionRepository transactionRepository;
    private final WebhookEventRepository webhookEventRepository;

    public DataSeeder(IntegrationRepository integrationRepository,
                      TransactionRepository transactionRepository,
                      WebhookEventRepository webhookEventRepository) {
        this.integrationRepository = integrationRepository;
        this.transactionRepository = transactionRepository;
        this.webhookEventRepository = webhookEventRepository;
    }

    @Override
    public void run(String... args) {
        if (integrationRepository.count() > 0) {
            log.info("Sample data already present, skipping seeding.");
            return;
        }

        Integration payments = integrationRepository.save(newIntegration(
                "Payment Gateway", "http://localhost:8080/mock-api/payments",
                HttpMethodType.POST, "Processes customer payments (mock API).", true));
        Integration customers = integrationRepository.save(newIntegration(
                "Customer Directory", "http://localhost:8080/mock-api/customers",
                HttpMethodType.GET, "Fetches customer information (mock API).", true));
        Integration orders = integrationRepository.save(newIntegration(
                "Order Service", "http://localhost:8080/mock-api/orders",
                HttpMethodType.POST, "Creates customer orders (mock API).", true));
        integrationRepository.save(newIntegration(
                "Legacy Inventory Sync", "http://localhost:8080/mock-api/customers",
                HttpMethodType.GET, "Deactivated legacy integration kept for history.", false));

        transactionRepository.save(newTransaction(payments,
                "{\"orderId\":\"ORD-1001\",\"amount\":2500.00,\"currency\":\"INR\"}",
                "{\"status\":\"APPROVED\",\"paymentId\":\"PAY-90001\"}",
                TransactionStatus.SUCCESS, 200, null, 0, 142L, 120));
        transactionRepository.save(newTransaction(payments,
                "{\"orderId\":\"ORD-1002\",\"amount\":999999.00,\"currency\":\"INR\"}",
                "{\"status\":\"DECLINED\",\"reason\":\"Amount exceeds limit\"}",
                TransactionStatus.FAILED, 422, "HTTP 422: Amount exceeds limit", 1, 118L, 95));
        transactionRepository.save(newTransaction(customers,
                null,
                "{\"customerId\":\"CUST-001\",\"name\":\"Asha Raman\",\"tier\":\"GOLD\"}",
                TransactionStatus.SUCCESS, 200, null, 0, 64L, 70));
        transactionRepository.save(newTransaction(orders,
                "{\"customerId\":\"CUST-001\",\"item\":\"Keyboard\",\"quantity\":2}",
                "{\"orderId\":\"ORD-5001\",\"status\":\"CREATED\"}",
                TransactionStatus.SUCCESS, 201, null, 0, 98L, 45));
        transactionRepository.save(newTransaction(orders,
                "{\"customerId\":\"CUST-404\",\"item\":\"Monitor\",\"quantity\":1}",
                null,
                TransactionStatus.FAILED, null, "Connection timed out after 10000 ms", 2, 10003L, 20));

        WebhookEvent event = new WebhookEvent();
        event.setEventId("evt_1001");
        event.setEventType("payment.completed");
        event.setPayload("{\"eventId\":\"evt_1001\",\"type\":\"payment.completed\",\"paymentId\":\"PAY-90001\"}");
        event.setProcessingStatus(WebhookProcessingStatus.PROCESSED);
        event.setReceivedAt(LocalDateTime.now().minusMinutes(60));
        webhookEventRepository.save(event);

        log.info("Sample data inserted: 4 integrations, 5 transactions, 1 webhook event.");
    }

    private Integration newIntegration(String name, String url, HttpMethodType method,
                                       String description, boolean active) {
        Integration integration = new Integration();
        integration.setName(name);
        integration.setEndpointUrl(url);
        integration.setHttpMethod(method);
        integration.setDescription(description);
        integration.setActive(active);
        return integration;
    }

    private Transaction newTransaction(Integration integration, String request, String response,
                                       TransactionStatus status, Integer httpStatus, String error,
                                       int retryCount, long executionMillis, int minutesAgo) {
        Transaction tx = new Transaction();
        tx.setIntegration(integration);
        tx.setRequestPayload(request);
        tx.setResponsePayload(response);
        tx.setStatus(status);
        tx.setHttpStatusCode(httpStatus);
        tx.setErrorMessage(error);
        tx.setRetryCount(retryCount);
        tx.setExecutionTime(executionMillis);
        tx.setCreatedAt(LocalDateTime.now().minusMinutes(minutesAgo));
        return tx;
    }
}