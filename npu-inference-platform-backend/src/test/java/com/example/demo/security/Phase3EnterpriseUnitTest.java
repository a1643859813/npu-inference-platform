package com.example.demo.security;

import com.example.demo.dto.UpdateModelRequest;
import com.example.demo.entity.ModelAsset;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.ModelAssetMapper;
import com.example.demo.mapper.ModelVersionMapper;
import com.example.demo.service.ModelAssetService;
import com.example.demo.util.JwtUtil;
import com.example.demo.vo.ModelVO;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class Phase3EnterpriseUnitTest {

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void jwtEmbedsAndParsesRoleClaim() {
        String adminToken = JwtUtil.generateToken(10L, "alice", "ADMIN");
        Claims adminClaims = JwtUtil.parseToken(adminToken);
        assertEquals("10", adminClaims.getSubject());
        assertEquals("ADMIN", adminClaims.get("role", String.class));

        String defaultToken = JwtUtil.generateToken(11L, "bob");
        Claims defaultClaims = JwtUtil.parseToken(defaultToken);
        assertEquals("USER", defaultClaims.get("role", String.class));
    }

    @Test
    void roleAuthorizationAspectAllowsAdminAndRejectsUser() throws Exception {
        RoleAuthorizationAspect aspect = new RoleAuthorizationAspect();
        RequireRole requireAdmin = AdminEndpoint.class.getMethod("adminOnly").getAnnotation(RequireRole.class);

        MockHttpServletRequest adminReq = new MockHttpServletRequest();
        adminReq.setAttribute("currentUserRole", "ADMIN");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(adminReq));
        assertDoesNotThrow(() -> aspect.checkRole(requireAdmin));

        MockHttpServletRequest userReq = new MockHttpServletRequest();
        userReq.setAttribute("currentUserRole", "USER");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(userReq));
        assertThrows(BusinessException.class, () -> aspect.checkRole(requireAdmin));
    }

    @Test
    void modelAssetServiceCachesHitWritesNullSentinelAndEvictsOnUpdate() {
        ModelAssetMapper assetMapper = mock(ModelAssetMapper.class);
        ModelVersionMapper versionMapper = mock(ModelVersionMapper.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        ModelAssetService service = new ModelAssetService(assetMapper, versionMapper, redisTemplate);

        ModelAsset entity = new ModelAsset();
        entity.setId(5L);
        entity.setUserId(1L);
        entity.setName("sar-resnet18");
        entity.setTaskType("classification");
        entity.setDescription("v1");
        entity.setCreatedTime(LocalDateTime.now());
        entity.setUpdatedTime(LocalDateTime.now());

        when(valueOps.get("cache:model:detail:1:5")).thenReturn(null);
        when(assetMapper.selectById(5L)).thenReturn(entity);

        ModelVO vo = service.getModelDetail(1L, 5L);
        assertEquals("sar-resnet18", vo.getName());
        verify(valueOps).set(eq("cache:model:detail:1:5"), contains("sar-resnet18"), any(Duration.class));

        when(valueOps.get("cache:model:detail:1:999")).thenReturn("__NULL__");
        assertThrows(BusinessException.class, () -> service.getModelDetail(1L, 999L));
        verify(assetMapper, never()).selectById(999L);

        UpdateModelRequest updateReq = new UpdateModelRequest();
        updateReq.setName("sar-resnet18-v2");
        updateReq.setTaskType("classification");
        updateReq.setDescription("updated");
        service.updateModel(1L, 5L, updateReq);
        verify(redisTemplate).delete("cache:model:detail:1:5");
    }

    static class AdminEndpoint {
        @RequireRole({"ADMIN"})
        public void adminOnly() {
        }
    }
}
