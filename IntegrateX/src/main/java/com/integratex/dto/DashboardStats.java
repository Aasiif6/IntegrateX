package com.integratex.dto;

import java.util.List;

public record DashboardStats(
        long totalIntegrations,
        long activeIntegrations,
        long totalTransactions,
        long successfulTransactions,
        long failedTransactions,
        double successPercentage,
        List<TransactionResponse> recentTransactions
) {
}