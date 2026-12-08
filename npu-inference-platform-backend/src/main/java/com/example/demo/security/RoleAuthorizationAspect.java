package com.example.demo.security;

import com.example.demo.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Arrays;

/**
 * AOP aspect enforcing {@link RequireRole} RBAC checks against JWT-populated request attributes.
 */
@Aspect
@Component
@Order(2)
public class RoleAuthorizationAspect {

    @Before("@annotation(requireRole)")
    public void checkRole(RequireRole requireRole) {
        String currentRole = resolveCurrentRole();
        String[] allowedRoles = requireRole.value();
        boolean matched = Arrays.stream(allowedRoles)
                .anyMatch(allowed -> allowed != null && allowed.equalsIgnoreCase(currentRole));
        if (!matched) {
            throw new BusinessException(403, "权限不足，需要角色：" + String.join("/", allowedRoles));
        }
    }

    private String resolveCurrentRole() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return "";
        }
        HttpServletRequest request = attrs.getRequest();
        Object attr = request.getAttribute("currentUserRole");
        return attr == null ? "USER" : String.valueOf(attr).trim();
    }
}
