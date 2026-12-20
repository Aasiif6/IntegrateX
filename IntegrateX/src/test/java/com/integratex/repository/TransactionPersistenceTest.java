package com.integratex.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import com.integratex.entity.HttpMethodType;
import com.integratex.entity.Integration;
import com.integratex.entity.Transaction;
import com.integratex.entity.TransactionStatus;
import com.integratex.entity.WebhookEvent;

import jakarta.persistence.EntityManager;

@DataJpaTest
class TransactionPersistenceTest {

    @Autowired
    private IntegrationRepository integrationRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private WebhookEventRepository webhookEventRepository;

    @Autowired
    private EntityManager entityManager;

    private Integration payments;
    private Integration orders;

    @BeforeEach
    void setUp() {
        payments = integrationRepository.save(newIntegration("Payment Gateway"));
        orders = integrationRepository.save(newIntegration("Order Service"));
    }

    private Integration newIntegration(String name) {
        Integration integration = new Integration();
        integration.setName(name);
        integration.setEndpointUrl("http://localhost:8080/mock-api/test");
        integration.setHttpMethod(HttpMethodType.POST);
        integration.setActive(true);
        return integration;
    }

    private Transaction newTransaction(Integration integration, TransactionStatus status,
                                       String error, LocalDateTime createdAt) {
        Transaction tx = new Transaction();
        tx.setIntegration(integration);
        tx.setRequestPayload("{\"amount\":100}");
        tx.setResponsePayload("{\"result\":\"x\"}");
        tx.setStatus(status);
        tx.setHttpStatusCode(status == TransactionStatus.SUCCESS ? 200 : 500);
        tx.setErrorMessage(error);
        tx.setExecutionTime(120L);
        tx.setCreatedAt(createdAt);
        return tx;
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void saveAndReadBack_persistsEveryField() {
        String longPayload = "{\"data\":\"" + "x".repeat(5000) + "\"}";
        Transaction tx = newTransaction(payments, TransactionStatus.FAILED, "HTTP 500: boom", null);
        tx.setRequestPayload(longPayload);
        tx.setRetryCount(2);
        Long id = transactionRepository.save(tx).getId();
        flushAndClear();

        Transaction loaded = transactionRepository.findWithIntegrationById(id).orElseThrow();

        assertEquals(TransactionStatus.FAILED, loaded.getStatus());
        assertEquals(500, loaded.getHttpStatusCode());
        assertEquals("HTTP 500: boom", loaded.getErrorMessage());
        assertEquals(2, loaded.getRetryCount());
        assertEquals(120L, loaded.getExecutionTime());
        assertEquals(longPayload, loaded.getRequestPayload());   // long text survives the round trip
        assertEquals("Payment Gateway", loaded.getIntegration().getName());
    }

    @Test
    void save_setsCreatedAtAutomatically() {
        Transaction saved = transactionRepository.save(
                newTransaction(payments, TransactionStatus.SUCCESS, null, null));

        assertNotNull(saved.getCreatedAt());
        assertNotNull(payments.getCreatedAt());
    }

    @Test
    void countByStatus_countsEachStatusSeparately() {
        LocalDateTime now = LocalDateTime.now();
        transactionRepository.save(newTransaction(payments, TransactionStatus.SUCCESS, null, now));
        transactionRepository.save(newTransaction(payments, TransactionStatus.SUCCESS, null, now));
        transactionRepository.save(newTransaction(orders, TransactionStatus.FAILED, "err", now));

        assertEquals(2, transactionRepository.countByStatus(TransactionStatus.SUCCESS));
        assertEquals(1, transactionRepository.countByStatus(TransactionStatus.FAILED));
    }

    @Test
    void findAllByOrderByCreatedAtDesc_returnsNewestFirst() {
        LocalDateTime now = LocalDateTime.now();
        Transaction oldest = transactionRepository.save(
                newTransaction(payments, TransactionStatus.SUCCESS, null, now.minusHours(3)));
        Transaction newest = transactionRepository.save(
                newTransaction(payments, TransactionStatus.SUCCESS, null, now.minusHours(1)));
        Transaction middle = transactionRepository.save(
                newTransaction(payments, TransactionStatus.SUCCESS, null, now.minusHours(2)));
        flushAndClear();

        List<Transaction> result = transactionRepository.findAllByOrderByCreatedAtDesc();

        assertEquals(List.of(newest.getId(), middle.getId(), oldest.getId()),
                result.stream().map(Transaction::getId).toList());
    }

    @Test
    void search_matchesIntegrationNameErrorTextAndId() {
        LocalDateTime now = LocalDateTime.now();
        Transaction paymentTx = transactionRepository.save(
                newTransaction(payments, TransactionStatus.FAILED, "Amount exceeds limit", now));
        transactionRepository.save(
                newTransaction(orders, TransactionStatus.SUCCESS, null, now.minusMinutes(5)));
        flushAndClear();

        // by integration name (pattern is lower-case and wrapped in wildcards by the service)
        assertEquals(1, transactionRepository.search("%payment%").size());
        // by error text
        assertEquals(1, transactionRepository.search("%exceeds%").size());
        // by transaction id
        List<Transaction> byId = transactionRepository.search("%" + paymentTx.getId() + "%");
        assertTrue(byId.stream().anyMatch(t -> t.getId().equals(paymentTx.getId())));
        // no match
        assertEquals(0, transactionRepository.search("%nothing-matches-this%").size());
    }

    @Test
    void searchByStatus_appliesBothFilters() {
        LocalDateTime now = LocalDateTime.now();
        transactionRepository.save(newTransaction(payments, TransactionStatus.FAILED, "err", now));
        transactionRepository.save(newTransaction(payments, TransactionStatus.SUCCESS, null, now));
        flushAndClear();

        List<Transaction> failedOnly =
                transactionRepository.searchByStatus(TransactionStatus.FAILED, "%payment%");

        assertEquals(1, failedOnly.size());
        assertEquals(TransactionStatus.FAILED, failedOnly.get(0).getStatus());
    }

    @Test
    void deleteByIntegrationId_removesOnlyThatIntegrationsTransactions() {
        LocalDateTime now = LocalDateTime.now();
        transactionRepository.save(newTransaction(payments, TransactionStatus.SUCCESS, null, now));
        transactionRepository.save(newTransaction(payments, TransactionStatus.FAILED, "err", now));
        transactionRepository.save(newTransaction(orders, TransactionStatus.SUCCESS, null, now));
        flushAndClear();

        int deleted = transactionRepository.deleteByIntegrationId(payments.getId());
        flushAndClear();

        assertEquals(2, deleted);
        assertEquals(0, transactionRepository.countByIntegrationId(payments.getId()));
        assertEquals(1, transactionRepository.countByIntegrationId(orders.getId()));
    }

    @Test
    void webhookEvent_databaseRejectsDuplicateEventId() {
        webhookEventRepository.saveAndFlush(newWebhook("evt_1"));

        assertThrows(DataIntegrityViolationException.class,
                () -> webhookEventRepository.saveAndFlush(newWebhook("evt_1")));
    }

    private WebhookEvent newWebhook(String eventId) {
        WebhookEvent event = new WebhookEvent();
        event.setEventId(eventId);
        event.setEventType("payment.completed");
        event.setPayload("{\"eventId\":\"" + eventId + "\"}");
        return event;
    }
}