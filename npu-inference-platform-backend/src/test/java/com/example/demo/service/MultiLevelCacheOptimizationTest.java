package com.example.demo.service;

import com.example.demo.dto.UpdateModelRequest;
import com.example.demo.entity.ModelAsset;
import com.example.demo.exception.BusinessException;
import com.example.demo.interceptor.LoginInterceptor;
import com.example.demo.mapper.ModelAssetMapper;
import com.example.demo.mapper.ModelVersionMapper;
import com.example.demo.util.JwtUtil;
import com.example.demo.vo.ModelVO;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MultiLevelCacheOptimizationTest {

    @Test
    @SuppressWarnings("unchecked")
    void modelAssetServiceUsesL1CaffeineAndEvictsBothLayersOnUpdate() {
        ModelAssetMapper modelAssetMapper = mock(ModelAssetMapper.class);
        ModelVersionMapper modelVersionMapper = mock(ModelVersionMapper.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("cache:model:detail:7:101")).thenReturn(null);

        ModelAsset entity = new ModelAsset();
        entity.setId(101L);
        entity.setUserId(7L);
        entity.setName("sar-resnet18");
        entity.setTaskType("SAR_DETECTION");
        entity.setDescription("v1");
        entity.setCreatedTime(LocalDateTime.now());
        entity.setUpdatedTime(LocalDateTime.now());
        when(modelAssetMapper.selectById(101L)).thenReturn(entity);

        ModelAssetService service = new ModelAssetService(modelAssetMapper, modelVersionMapper, redisTemplate);

        // First call misses L1 & L2, loads DB, populates L1 + L2
        ModelVO first = service.getModelDetail(7L, 101L);
        assertEquals("sar-resnet18", first.getName());

        // Subsequent calls must hit L1 Caffeine (no extra Redis GET or DB selectById)
        for (int i = 0; i < 10; i++) {
            assertEquals("sar-resnet18", service.getModelDetail(7L, 101L).getName());
        }
        verify(modelAssetMapper, times(1)).selectById(101L);
        verify(valueOps, times(1)).get("cache:model:detail:7:101");

        // Update invalidates L1 & L2
        UpdateModelRequest updateReq = new UpdateModelRequest();
        updateReq.setName("sar-resnet18-v2");
        updateReq.setTaskType("SAR_DETECTION");
        updateReq.setDescription("v2");
        when(valueOps.get("cache:model:detail:7:101")).thenReturn(null);

        ModelVO updated = service.updateModel(7L, 101L, updateReq);
        assertEquals("sar-resnet18-v2", updated.getName());
        verify(redisTemplate, times(1)).delete("cache:model:detail:7:101");

        // Next read after update must reload updated entity instead of stale L1 (1st read + update ownership check + post-evict read = 3)
        ModelVO afterUpdate = service.getModelDetail(7L, 101L);
        assertEquals("sar-resnet18-v2", afterUpdate.getName());
        verify(modelAssetMapper, times(3)).selectById(101L);
        verify(valueOps, times(2)).get("cache:model:detail:7:101");
    }

    @Test
    @SuppressWarnings("unchecked")
    void modelAssetServiceCachesMissingIdSentinelInL1() {
        ModelAssetMapper modelAssetMapper = mock(ModelAssetMapper.class);
        ModelVersionMapper modelVersionMapper = mock(ModelVersionMapper.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("cache:model:detail:7:99999999")).thenReturn(null);
        when(modelAssetMapper.selectById(99999999L)).thenReturn(null);

        ModelAssetService service = new ModelAssetService(modelAssetMapper, modelVersionMapper, redisTemplate);

        for (int i = 0; i < 5; i++) {
            assertThrows(BusinessException.class, () -> service.getModelDetail(7L, 99999999L));
        }

        verify(modelAssetMapper, times(1)).selectById(99999999L);
        verify(valueOps, times(1)).get("cache:model:detail:7:99999999");
        verify(valueOps, times(1)).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void loginInterceptorCachesInL1AndImmediatelyReflectsEvictions() throws Exception {
        RedisService redisService = mock(RedisService.class);
        String token = JwtUtil.generateToken(42L, "bench_user", "USER");
        Claims parsed = JwtUtil.parseToken(token);
        assertEquals("42", parsed.getSubject());

        String blacklistKey = "token:blacklist:" + token;
        String liveRoleKey = "user:role:42";
        when(redisService.multiGet(List.of(blacklistKey, liveRoleKey)))
                .thenReturn(Arrays.asList(null, null));

        LoginInterceptor interceptor = new LoginInterceptor(redisService);

        for (int i = 0; i < 10; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest();
            req.addHeader("Authorization", "Bearer " + token);
            MockHttpServletResponse resp = new MockHttpServletResponse();
            assertTrue(interceptor.preHandle(req, resp, new Object()));
            assertEquals(42L, req.getAttribute("currentUserId"));
            assertEquals("USER", req.getAttribute("currentUserRole"));
        }

        // Only 1 Redis multiGet across 10 calls due to L1 Caffeine cache
        verify(redisService, times(1)).multiGet(List.of(blacklistKey, liveRoleKey));

        // Role change + evictUser must take effect immediately on next request
        when(redisService.multiGet(List.of(blacklistKey, liveRoleKey)))
                .thenReturn(Arrays.asList(null, "OPS"));
        interceptor.evictUser(42L);

        MockHttpServletRequest reqAfterRole = new MockHttpServletRequest();
        reqAfterRole.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse respAfterRole = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(reqAfterRole, respAfterRole, new Object()));
        assertEquals("OPS", reqAfterRole.getAttribute("currentUserRole"));

        // Logout blacklist + evictToken must reject immediately with 401
        when(redisService.multiGet(List.of(blacklistKey, liveRoleKey)))
                .thenReturn(Arrays.asList("logout", "OPS"));
        interceptor.evictToken(token);

        MockHttpServletRequest reqAfterLogout = new MockHttpServletRequest();
        reqAfterLogout.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse respAfterLogout = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(reqAfterLogout, respAfterLogout, new Object()));
        assertEquals(401, respAfterLogout.getStatus());
    }
}
