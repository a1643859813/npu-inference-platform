package com.example.demo;

import com.example.demo.common.ErrorCode;
import com.example.demo.controller.UserController;
import com.example.demo.entity.User;
import com.example.demo.exception.BusinessException;
import com.example.demo.exception.GlobalExceptionHandler;
import com.example.demo.interceptor.LoginInterceptor;
import com.example.demo.observability.TraceIdFilter;
import com.example.demo.service.RedisService;
import com.example.demo.service.UserService;
import com.example.demo.util.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class Sprint5EnterpriseIntegrationTest {

    @Test
    void userControllerHidesPasswordPropagatesTraceIdAndValidatesPayload() throws Exception {
        UserService userService = mock(UserService.class);
        User secretUser = new User(1L, "alice", "ADMIN");
        secretUser.setEmail("alice@modelforge.dev");
        secretUser.setPassword("$2a$10$hashedPasswordShouldNeverLeak");

        when(userService.getUserById(1L)).thenReturn(secretUser);
        when(userService.getUserById(99L))
                .thenThrow(new BusinessException(ErrorCode.RATE_LIMITED, "限流触发"));

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new UserController(userService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new TraceIdFilter())
                .build();

        String body = mockMvc.perform(get("/users/1").header("X-Trace-Id", "trace-int-001"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Trace-Id", "trace-int-001"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.name").value("alice"))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertFalse(body.contains("hashedPasswordShouldNeverLeak"));

        mockMvc.perform(put("/users/1/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Trace-Id"))
                .andExpect(jsonPath("$.code").value(400));

        mockMvc.perform(get("/users/99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(429))
                .andExpect(jsonPath("$.message").value("限流触发"));
    }

    @Test
    void errorCodeConflictReturns409InExceptionHandler() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        var res = handler.handleBusinessException(new BusinessException(ErrorCode.CONFLICT, "幂等冲突"));
        assertEquals(409, res.getCode());
        assertEquals("幂等冲突", res.getMessage());
    }

    @Test
    void loginInterceptorOverridesStaleJwtRoleWithLiveRedisRole() throws Exception {
        RedisService redisService = mock(RedisService.class);
        String staleJwt = JwtUtil.generateToken(7L, "mf_e2e_user", "USER");

        when(redisService.exists("token:blacklist:" + staleJwt)).thenReturn(false);
        when(redisService.get("user:role:7")).thenReturn("ADMIN");

        LoginInterceptor interceptor = new LoginInterceptor(redisService);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/audit-logs");
        request.addHeader("Authorization", "Bearer " + staleJwt);
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = interceptor.preHandle(request, response, new Object());
        assertTrue(allowed);
        assertEquals(7L, request.getAttribute("currentUserId"));
        assertEquals("ADMIN", request.getAttribute("currentUserRole"));
        assertNotNull(JwtUtil.parseToken(staleJwt));
    }
}
