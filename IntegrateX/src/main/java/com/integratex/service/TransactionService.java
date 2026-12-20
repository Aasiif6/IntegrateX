package com.integratex.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.integratex.dto.TransactionResponse;
import com.integratex.entity.Transaction;
import com.integratex.entity.TransactionStatus;
import com.integratex.exception.BadRequestException;
import com.integratex.exception.ResourceNotFoundException;
import com.integratex.repository.TransactionRepository;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;

    public TransactionService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    /**
     * Lists transactions, newest first. Both filters are optional:
     * status = SUCCESS or FAILED, search = text matched against the
     * integration name, error message and transaction id.
     */
    @Transactional(readOnly = true)
    public List<TransactionResponse> list(String status, String search) {
        TransactionStatus statusFilter = parseStatus(status);
        boolean hasSearch = search != null && !search.isBlank();

        List<Transaction> result;
        if (hasSearch) {
            String pattern = "%" + search.trim().toLowerCase() + "%";
            result = (statusFilter == null)
                    ? transactionRepository.search(pattern)
                    : transactionRepository.searchByStatus(statusFilter, pattern);
        } else {
            result = (statusFilter == null)
                    ? transactionRepository.findAllByOrderByCreatedAtDesc()
                    : transactionRepository.findByStatusOrderByCreatedAtDesc(statusFilter);
        }

        return result.stream().map(TransactionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public TransactionResponse findById(Long id) {
        Transaction tx = transactionRepository.findWithIntegrationById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found with id " + id));
        return TransactionResponse.from(tx);
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> findFailed() {
        return transactionRepository.findByStatusOrderByCreatedAtDesc(TransactionStatus.FAILED)
                .stream()
                .map(TransactionResponse::from)
                .toList();
    }

    private TransactionStatus parseStatus(String status) {
        if (status == null || status.isBlank() || status.equalsIgnoreCase("ALL")) {
            return null;
        }
        try {
            return TransactionStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid status '" + status + "'. Use SUCCESS, FAILED or ALL.");
        }
    }
}