package com.integratex.dto;

import java.time.LocalDateTime;

import com.integratex.entity.Transaction;
import com.integratex.entity.TransactionStatus;

public record TransactionResponse(
        Long id,
        Long integrationId,
        String integrationName,
        String requestPayload,
        String responsePayload,
        TransactionStatus status,
        Integer httpStatusCode,
        String errorMessage,
        int retryCount,
        Long executionTime,
        LocalDateTime createdAt
) {

    /** The transaction's integration must already be loaded (the repositories fetch it). */
    public static TransactionResponse from(Transaction tx) {
        return new TransactionResponse(
                tx.getId(),
                tx.getIntegration().getId(),
                tx.getIntegration().getName(),
                tx.getRequestPayload(),
                tx.getResponsePayload(),
                tx.getStatus(),
                tx.getHttpStatusCode(),
                tx.getErrorMessage(),
                tx.getRetryCount(),
                tx.getExecutionTime(),
                tx.getCreatedAt());
    }
}