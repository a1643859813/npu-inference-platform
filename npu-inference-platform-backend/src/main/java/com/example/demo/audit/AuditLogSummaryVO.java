package com.example.demo.audit;

import java.util.Map;

public record AuditLogSummaryVO(
        long totalCount,
        long successCount,
        long deniedCount,
        long failedCount,
        long todayCount,
        Map<String, Long> moduleCounts
) {
}
