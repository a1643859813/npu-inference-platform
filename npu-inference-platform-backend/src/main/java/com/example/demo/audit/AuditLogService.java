package com.example.demo.audit;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.demo.exception.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogService.class);

    private final SysAuditLogMapper sysAuditLogMapper;

    public AuditLogService(SysAuditLogMapper sysAuditLogMapper) {
        this.sysAuditLogMapper = sysAuditLogMapper;
    }

    public void record(SysAuditLog entry) {
        if (entry == null) {
            return;
        }
        try {
            if (entry.getCreatedTime() == null) {
                entry.setCreatedTime(LocalDateTime.now());
            }
            sysAuditLogMapper.insert(entry);
        } catch (Exception e) {
            log.warn("Failed to persist audit log module={} action={}: {}",
                    entry.getModule(), entry.getAction(), e.getMessage());
        }
    }

    public Page<SysAuditLog> pageLogs(long pageNum,
                                      long pageSize,
                                      String module,
                                      String action,
                                      String status,
                                      Long operatorId,
                                      String keyword) {
        long safePageNum = Math.max(1L, pageNum);
        long safePageSize = pageSize <= 0 ? 15L : Math.min(100L, pageSize);

        LambdaQueryWrapper<SysAuditLog> wrapper = new LambdaQueryWrapper<>();
        if (module != null && !module.isBlank()) {
            wrapper.eq(SysAuditLog::getModule, module.trim().toUpperCase());
        }
        if (action != null && !action.isBlank()) {
            wrapper.eq(SysAuditLog::getAction, action.trim().toUpperCase());
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq(SysAuditLog::getStatus, status.trim().toUpperCase());
        }
        if (operatorId != null && operatorId > 0) {
            wrapper.eq(SysAuditLog::getOperatorId, operatorId);
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(SysAuditLog::getRequestUri, kw)
                    .or().like(SysAuditLog::getRequestSummary, kw)
                    .or().like(SysAuditLog::getErrorMessage, kw)
                    .or().like(SysAuditLog::getTraceId, kw));
        }
        wrapper.orderByDesc(SysAuditLog::getCreatedTime)
                .orderByDesc(SysAuditLog::getId);

        Page<SysAuditLog> page = new Page<>(safePageNum, safePageSize);
        return sysAuditLogMapper.selectPage(page, wrapper);
    }

    public AuditLogSummaryVO getSummary() {
        List<SysAuditLog> rows = sysAuditLogMapper.selectList(
                new LambdaQueryWrapper<SysAuditLog>()
                        .orderByDesc(SysAuditLog::getCreatedTime)
                        .last("LIMIT 5000")
        );
        LocalDate today = LocalDate.now();
        long total = rows.size();
        long success = 0;
        long denied = 0;
        long failed = 0;
        long todayCount = 0;
        Map<String, Long> moduleCounts = new LinkedHashMap<>();

        for (SysAuditLog row : rows) {
            String st = row.getStatus() == null ? "" : row.getStatus().toUpperCase();
            switch (st) {
                case "SUCCESS" -> success++;
                case "DENIED" -> denied++;
                case "FAILED" -> failed++;
                default -> { }
            }
            if (row.getCreatedTime() != null && row.getCreatedTime().toLocalDate().equals(today)) {
                todayCount++;
            }
            String mod = (row.getModule() == null || row.getModule().isBlank()) ? "OTHER" : row.getModule();
            moduleCounts.put(mod, moduleCounts.getOrDefault(mod, 0L) + 1L);
        }
        return new AuditLogSummaryVO(total, success, denied, failed, todayCount, moduleCounts);
    }
}
