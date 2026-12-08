package com.example.demo.audit;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.demo.common.Result;
import com.example.demo.security.RequireRole;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/audit-logs")
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @GetMapping
    @RequireRole({"ADMIN", "OPS"})
    public Result<Page<SysAuditLog>> page(
            @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
            @RequestParam(value = "pageSize", defaultValue = "15") long pageSize,
            @RequestParam(value = "module", required = false) String module,
            @RequestParam(value = "action", required = false) String action,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "operatorId", required = false) Long operatorId,
            @RequestParam(value = "keyword", required = false) String keyword) {
        return Result.success(auditLogService.pageLogs(pageNum, pageSize, module, action, status, operatorId, keyword));
    }

    @GetMapping("/summary")
    @RequireRole({"ADMIN", "OPS"})
    public Result<AuditLogSummaryVO> summary() {
        return Result.success(auditLogService.getSummary());
    }
}
