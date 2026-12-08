package com.example.demo.audit;

import com.example.demo.exception.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Captures operation audit entries for methods annotated with {@link AuditLog}.
 * Ordered ahead of {@link com.example.demo.security.RoleAuthorizationAspect} so RBAC denials are also audited.
 */
@Aspect
@Component
@Order(1)
public class AuditLogAspect {

    private static final Pattern SENSITIVE_JSON_FIELD =
            Pattern.compile("(?i)\"(password|secret|token|apikey|api_key)\"\\s*:\\s*\"[^\"]*\"");

    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    public AuditLogAspect(AuditLogService auditLogService, ObjectMapper objectMapper) {
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
    }

    @Around("@annotation(auditLog)")
    public Object around(ProceedingJoinPoint pjp, AuditLog auditLog) throws Throwable {
        long startNs = System.nanoTime();
        String status = "SUCCESS";
        String errorMessage = null;

        HttpServletRequest request = currentRequest();
        Long operatorId = extractUserId(request);
        String operatorRole = extractUserRole(request);
        String method = request == null ? "INTERNAL" : request.getMethod();
        String uri = request == null ? pjp.getSignature().getName() : request.getRequestURI();
        String clientIp = extractClientIp(request);
        String traceId = MDC.get("traceId");
        String summary = buildRequestSummary(pjp.getArgs());

        try {
            return pjp.proceed();
        } catch (BusinessException be) {
            status = (be.getCode() != null && be.getCode() == 403) ? "DENIED" : "FAILED";
            errorMessage = truncate(be.getMessage(), 1000);
            throw be;
        } catch (Throwable ex) {
            status = "FAILED";
            errorMessage = truncate(ex.getMessage(), 1000);
            throw ex;
        } finally {
            long latencyMs = Math.max(0L, (System.nanoTime() - startNs) / 1_000_000L);
            SysAuditLog entry = new SysAuditLog();
            entry.setTraceId(traceId);
            entry.setOperatorId(operatorId);
            entry.setOperatorRole(operatorRole);
            entry.setModule(auditLog.module());
            entry.setAction(auditLog.action());
            entry.setHttpMethod(method);
            entry.setRequestUri(uri);
            entry.setClientIp(clientIp);
            entry.setRequestSummary(summary);
            entry.setStatus(status);
            entry.setErrorMessage(errorMessage);
            entry.setLatencyMs(latencyMs);
            entry.setCreatedTime(LocalDateTime.now());
            auditLogService.record(entry);
        }
    }

    private String buildRequestSummary(Object[] args) {
        if (args == null || args.length == 0) {
            return "[]";
        }
        List<Object> safeArgs = new ArrayList<>();
        for (Object arg : args) {
            if (arg == null
                    || arg instanceof HttpServletRequest
                    || arg instanceof HttpServletResponse
                    || arg instanceof BindingResult) {
                continue;
            }
            if (arg instanceof MultipartFile file) {
                safeArgs.add("MultipartFile(" + file.getOriginalFilename() + "," + file.getSize() + "B)");
                continue;
            }
            safeArgs.add(arg);
        }
        try {
            String json = objectMapper.writeValueAsString(safeArgs);
            String masked = SENSITIVE_JSON_FIELD.matcher(json).replaceAll("\"$1\":\"***\"");
            return truncate(masked, 1800);
        } catch (Exception e) {
            return truncate(safeArgs.toString(), 1800);
        }
    }

    private static HttpServletRequest currentRequest() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attrs == null ? null : attrs.getRequest();
    }

    private static Long extractUserId(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        Object attr = request.getAttribute("currentUserId");
        if (attr instanceof Number num) {
            return num.longValue();
        }
        return null;
    }

    private static String extractUserRole(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        Object attr = request.getAttribute("currentUserRole");
        return attr == null ? null : String.valueOf(attr).trim().toUpperCase();
    }

    private static String extractClientIp(HttpServletRequest request) {
        if (request == null) {
            return "127.0.0.1";
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return null;
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }
}
