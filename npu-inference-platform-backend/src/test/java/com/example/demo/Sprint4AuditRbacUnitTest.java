package com.example.demo;

import com.example.demo.audit.AuditLog;
import com.example.demo.audit.AuditLogAspect;
import com.example.demo.audit.AuditLogService;
import com.example.demo.audit.AuditLogSummaryVO;
import com.example.demo.audit.SysAuditLog;
import com.example.demo.audit.SysAuditLogMapper;
import com.example.demo.entity.User;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.UserMapper;
import com.example.demo.security.RequireRole;
import com.example.demo.security.RoleAuthorizationAspect;
import com.example.demo.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Sprint4AuditRbacUnitTest {

    @AfterEach
    void cleanupContexts() {
        RequestContextHolder.resetRequestAttributes();
        MDC.clear();
    }

    private void bindRequest(String method, String uri, Long userId, String role) {
        MockHttpServletRequest req = new MockHttpServletRequest(method, uri);
        req.setRemoteAddr("10.0.0.8");
        req.setAttribute("currentUserId", userId);
        req.setAttribute("currentUserRole", role);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
    }

    private AuditLog auditAnnotation(String module, String action) {
        AuditLog ann = mock(AuditLog.class);
        when(ann.module()).thenReturn(module);
        when(ann.action()).thenReturn(action);
        return ann;
    }

    private RequireRole requireRoleAnnotation(String... roles) {
        RequireRole ann = mock(RequireRole.class);
        when(ann.value()).thenReturn(roles);
        return ann;
    }

    @Test
    void auditLogAspectRecordsSuccessWithMaskedPasswordAndTraceId() throws Throwable {
        SysAuditLogMapper mapper = mock(SysAuditLogMapper.class);
        AuditLogService service = new AuditLogService(mapper);
        AuditLogAspect aspect = new AuditLogAspect(service, new ObjectMapper());

        bindRequest("POST", "/users", 10L, "ADMIN");
        MDC.put("traceId", "trace-s4-01");

        Map<String, String> reqBody = Map.of(
                "name", "ops_alice",
                "role", "OPS",
                "password", "SecretPass123!",
                "apiKey", "sk-secret-999"
        );

        ProceedingJoinPoint pjp = mock(ProceedingJoinPoint.class);
        when(pjp.getArgs()).thenReturn(new Object[]{reqBody});
        when(pjp.proceed()).thenReturn("ok");

        Object res = aspect.around(pjp, auditAnnotation("USER_RBAC", "CREATE_USER"));
        assertEquals("ok", res);

        ArgumentCaptor<SysAuditLog> captor = ArgumentCaptor.forClass(SysAuditLog.class);
        verify(mapper).insert(captor.capture());
        SysAuditLog saved = captor.getValue();
        assertEquals("SUCCESS", saved.getStatus());
        assertEquals("trace-s4-01", saved.getTraceId());
        assertEquals(10L, saved.getOperatorId());
        assertEquals("ADMIN", saved.getOperatorRole());
        assertTrue(saved.getRequestSummary().contains("***"));
        assertFalse(saved.getRequestSummary().contains("SecretPass123!"));
        assertFalse(saved.getRequestSummary().contains("sk-secret-999"));
    }

    @Test
    void auditLogAspectRecordsDeniedAndFailedOutcomes() throws Throwable {
        SysAuditLogMapper mapper = mock(SysAuditLogMapper.class);
        AuditLogService service = new AuditLogService(mapper);
        AuditLogAspect aspect = new AuditLogAspect(service, new ObjectMapper());

        bindRequest("DELETE", "/users/1", 7L, "USER");
        ProceedingJoinPoint deniedPjp = mock(ProceedingJoinPoint.class);
        when(deniedPjp.getArgs()).thenReturn(new Object[]{1L});
        when(deniedPjp.proceed()).thenThrow(new BusinessException(403, "权限不足，需要角色：ADMIN"));

        assertThrows(BusinessException.class,
                () -> aspect.around(deniedPjp, auditAnnotation("USER_RBAC", "DELETE_USER")));

        ProceedingJoinPoint errPjp = mock(ProceedingJoinPoint.class);
        Signature sig = mock(Signature.class);
        when(sig.getName()).thenReturn("replayDeadLetter");
        when(errPjp.getSignature()).thenReturn(sig);
        when(errPjp.getArgs()).thenReturn(new Object[]{99L});
        when(errPjp.proceed()).thenThrow(new RuntimeException("MQ connection lost"));

        assertThrows(RuntimeException.class,
                () -> aspect.around(errPjp, auditAnnotation("ASYNC_DLQ", "REPLAY_DLQ")));

        ArgumentCaptor<SysAuditLog> captor = ArgumentCaptor.forClass(SysAuditLog.class);
        verify(mapper, org.mockito.Mockito.times(2)).insert(captor.capture());
        List<SysAuditLog> entries = captor.getAllValues();
        assertEquals("DENIED", entries.get(0).getStatus());
        assertEquals("权限不足，需要角色：ADMIN", entries.get(0).getErrorMessage());
        assertEquals("FAILED", entries.get(1).getStatus());
        assertEquals("MQ connection lost", entries.get(1).getErrorMessage());
    }

    @Test
    void roleAuthorizationAspectEnforcesThreeTierRoles() {
        RoleAuthorizationAspect aspect = new RoleAuthorizationAspect();

        bindRequest("GET", "/audit-logs", 7L, "USER");
        BusinessException exUser = assertThrows(BusinessException.class,
                () -> aspect.checkRole(requireRoleAnnotation("ADMIN", "OPS")));
        assertEquals(403, exUser.getCode());

        bindRequest("GET", "/audit-logs", 8L, "OPS");
        aspect.checkRole(requireRoleAnnotation("ADMIN", "OPS"));

        BusinessException exOpsWrite = assertThrows(BusinessException.class,
                () -> aspect.checkRole(requireRoleAnnotation("ADMIN")));
        assertEquals(403, exOpsWrite.getCode());
    }

    @Test
    void userServiceUpdateUserRoleNormalizesAndRejectsInvalid() {
        UserMapper userMapper = mock(UserMapper.class);
        User user = new User();
        user.setId(4L);
        user.setName("wangwu");
        user.setRole("USER");
        when(userMapper.selectById(4L)).thenReturn(user);

        UserService service = new UserService(userMapper);
        User updated = service.updateUserRole(4L, " ops ");
        assertEquals("OPS", updated.getRole());
        verify(userMapper).updateById(user);

        assertThrows(BusinessException.class, () -> service.updateUserRole(4L, "SUPERUSER"));
    }

    @Test
    void auditLogServiceGetSummaryAggregatesCounts() {
        SysAuditLogMapper mapper = mock(SysAuditLogMapper.class);
        SysAuditLog a1 = new SysAuditLog();
        a1.setModule("USER_RBAC");
        a1.setStatus("SUCCESS");
        a1.setCreatedTime(LocalDateTime.now());
        SysAuditLog a2 = new SysAuditLog();
        a2.setModule("USER_RBAC");
        a2.setStatus("DENIED");
        a2.setCreatedTime(LocalDateTime.now());
        SysAuditLog a3 = new SysAuditLog();
        a3.setModule("USER_RBAC");
        a3.setStatus("SUCCESS");
        a3.setCreatedTime(LocalDateTime.now().minusDays(2));
        SysAuditLog a4 = new SysAuditLog();
        a4.setModule("ASYNC_DLQ");
        a4.setStatus("FAILED");
        a4.setCreatedTime(LocalDateTime.now());

        when(mapper.selectList(any())).thenReturn(List.of(a1, a2, a3, a4));

        AuditLogService service = new AuditLogService(mapper);
        AuditLogSummaryVO summary = service.getSummary();
        assertEquals(4L, summary.totalCount());
        assertEquals(2L, summary.successCount());
        assertEquals(1L, summary.deniedCount());
        assertEquals(1L, summary.failedCount());
        assertEquals(3L, summary.todayCount());
        assertEquals(3L, summary.moduleCounts().get("USER_RBAC"));
        assertEquals(1L, summary.moduleCounts().get("ASYNC_DLQ"));
    }
}
