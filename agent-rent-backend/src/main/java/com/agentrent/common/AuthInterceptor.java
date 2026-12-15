package com.agentrent.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * JWT 认证与角色权限拦截器
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        String method = request.getMethod();

        String authHeader = request.getHeader("Authorization");
        if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            if (StringUtils.hasText(token) && !token.startsWith("ar-")) {
                try {
                    UserContext.set(jwtUtil.parseToken(token));
                } catch (Exception ex) {
                    if (!isPublicPath(path, method)) {
                        throw new BusinessException(401, "登录状态已失效，请重新登录");
                    }
                }
            }
        }

        if (isPublicPath(path, method)) {
            return true;
        }

        JwtUtil.AuthUser current = UserContext.get();
        if (current == null) {
            throw new BusinessException(401, "请先登录");
        }
        if (path.startsWith("/api/admin") && !"ADMIN".equalsIgnoreCase(current.role())) {
            throw new BusinessException(403, "仅平台管理员可访问该接口");
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }

    private boolean isPublicPath(String path, String method) {
        if (path.startsWith("/api/auth/login") || path.startsWith("/api/auth/register")) {
            return true;
        }
        if (path.startsWith("/v1/chat/completions")) {
            return true;
        }
        if (!"GET".equalsIgnoreCase(method)) {
            return false;
        }
        return path.startsWith("/api/agents/market")
                || path.matches("^/api/agents/\\d+$")
                || path.matches("^/api/agents/\\d+/reviews$")
                || path.matches("^/api/users/\\d+/seller-profile$")
                || path.startsWith("/api/custom/demands");
    }
}
