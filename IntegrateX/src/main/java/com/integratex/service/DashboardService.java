package com.integratex.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.integratex.dto.DashboardStats;
import com.integratex.dto.TransactionResponse;
import com.integratex.entity.TransactionStatus;
import com.integratex.repository.IntegrationRepository;
import com.integratex.repository.TransactionRepository;

@Service
public class DashboardService {

    private final IntegrationRepository integrationRepository;
    private final TransactionRepository transactionRepository;

    public DashboardService(IntegrationRepository integrationRepository,
                            TransactionRepository transactionRepository) {
        this.integrationRepository = integrationRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public DashboardStats getStats() {
        long totalIntegrations = integrationRepository.count();
        long activeIntegrations = integrationRepository.countByActive(true);

        long totalTransactions = transactionRepository.count();
        long successful = transactionRepository.countByStatus(TransactionStatus.SUCCESS);
        long failed = transactionRepository.countByStatus(TransactionStatus.FAILED);

        double successPercentage = totalTransactions == 0
                ? 0.0
                : Math.round(successful * 1000.0 / totalTransactions) / 10.0;

        List<TransactionResponse> recent = transactionRepository.findTop10ByOrderByCreatedAtDesc()
                .stream()
                .map(TransactionResponse::from)
                .toList();

        return new DashboardStats(
                totalIntegrations,
                activeIntegrations,
                totalTransactions,
                successful,
                failed,
                successPercentage,
                recent);
    }
}