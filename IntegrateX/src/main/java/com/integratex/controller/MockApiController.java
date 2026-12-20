package com.integratex.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Local demonstration APIs. Deterministic and side-effect free:
 * nothing is stored and nothing leaves this machine.
 */
@RestController
@RequestMapping("/mock-api")
public class MockApiController {

    private static final double PAYMENT_LIMIT = 100000.0;

    private static final List<Map<String, Object>> CUSTOMERS = List.of(
            customer("CUST-001", "Asha Raman", "asha.raman@example.com", "GOLD"),
            customer("CUST-002", "Vikram Nair", "vikram.nair@example.com", "SILVER"),
            customer("CUST-003", "Meena Iyer", "meena.iyer@example.com", "BRONZE"));

    // ---------------------------------------------------------------- payments

    @PostMapping("/payments")
    public ResponseEntity<Map<String, Object>> createPayment(
            @RequestBody(required = false) Map<String, Object> body) {

        if (body == null) {
            return error(HttpStatus.BAD_REQUEST, "Request body is required");
        }
        if ("FAIL".equalsIgnoreCase(String.valueOf(body.get("simulate")))) {
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Payment gateway error (simulated)");
        }
        if (!(body.get("amount") instanceof Number number) || number.doubleValue() <= 0) {
            return error(HttpStatus.BAD_REQUEST, "A positive numeric 'amount' is required");
        }

        double amount = number.doubleValue();
        String orderId = String.valueOf(body.getOrDefault("orderId", "UNKNOWN"));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderId", orderId);
        result.put("amount", amount);

        if (amount > PAYMENT_LIMIT) {
            result.put("status", "DECLINED");
            result.put("reason", "Amount exceeds limit");
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(result);
        }

        result.put("status", "APPROVED");
        result.put("paymentId", "PAY-" + (90000 + Math.abs(orderId.hashCode() % 10000)));
        return ResponseEntity.ok(result);
    }

    // --------------------------------------------------------------- customers

    @GetMapping("/customers")
    public ResponseEntity<?> getCustomers(@RequestParam(required = false) String id) {
        if (id == null || id.isBlank()) {
            return ResponseEntity.ok(CUSTOMERS);
        }
        return CUSTOMERS.stream()
                .filter(c -> c.get("customerId").equals(id.trim()))
                .findFirst()
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> error(HttpStatus.NOT_FOUND, "Customer not found: " + id));
    }

    // ------------------------------------------------------------------ orders

    @PostMapping("/orders")
    public ResponseEntity<Map<String, Object>> createOrder(
            @RequestBody(required = false) Map<String, Object> body) {

        if (body == null) {
            return error(HttpStatus.BAD_REQUEST, "Request body is required");
        }

        String customerId = textOrNull(body.get("customerId"));
        String item = textOrNull(body.get("item"));
        if (customerId == null || item == null) {
            return error(HttpStatus.BAD_REQUEST, "'customerId' and 'item' are required");
        }
        if (!(body.get("quantity") instanceof Number quantity) || quantity.intValue() <= 0) {
            return error(HttpStatus.BAD_REQUEST, "'quantity' must be a number greater than 0");
        }
        if ("CUST-404".equals(customerId)) {
            return error(HttpStatus.NOT_FOUND, "Customer not found: " + customerId);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderId", "ORD-" + (5000 + Math.abs((customerId + item).hashCode() % 1000)));
        result.put("customerId", customerId);
        result.put("item", item);
        result.put("quantity", quantity.intValue());
        result.put("status", "CREATED");
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    // ----------------------------------------------------------------- helpers

    private static Map<String, Object> customer(String id, String name, String email, String tier) {
        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("customerId", id);
        customer.put("name", name);
        customer.put("email", email);
        customer.put("tier", tier);
        return customer;
    }

    private static String textOrNull(Object value) {
        return (value instanceof String text && !text.isBlank()) ? text.trim() : null;
    }

    private static <T> ResponseEntity<T> error(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "ERROR");
        body.put("message", message);
        @SuppressWarnings("unchecked")
        T typed = (T) body;
        return ResponseEntity.status(status).body(typed);
    }
}