package com.integratex.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.integratex.dto.TransactionResponse;
import com.integratex.service.ExecutionService;
import com.integratex.service.TransactionService;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;
    private final ExecutionService executionService;

    public TransactionController(TransactionService transactionService,
                                 ExecutionService executionService) {
        this.transactionService = transactionService;
        this.executionService = executionService;
    }

    @GetMapping
    public List<TransactionResponse> list(@RequestParam(required = false) String status,
                                          @RequestParam(required = false) String search) {
        return transactionService.list(status, search);
    }

    // Declared before "/{id}" for clarity; Spring prefers the literal path anyway.
    @GetMapping("/failed")
    public List<TransactionResponse> findFailed() {
        return transactionService.findFailed();
    }

    @GetMapping("/{id}")
    public TransactionResponse findById(@PathVariable Long id) {
        return transactionService.findById(id);
    }

    @PostMapping("/{id}/retry")
    public TransactionResponse retry(@PathVariable Long id) {
        return executionService.retry(id);
    }
}