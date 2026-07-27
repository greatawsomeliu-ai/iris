package com.iris.framework.security.web;

import com.iris.framework.security.config.SecurityProperties;
import com.iris.framework.security.context.SecurityContextHolderUtil;
import com.iris.framework.security.gateway.GatewayAuthHeaders;
import com.iris.framework.security.model.LoginUser;
import com.iris.framework.security.rbac.RbacAuthorityMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 从 Gateway 注入的可信请求头中恢复用户上下文，写入 Spring Security。
 */
public class GatewayUserContextFilter extends OncePerRequestFilter {

    private final SecurityProperties securityProperties;

    public GatewayUserContextFilter(SecurityProperties securityProperties) {
        this.securityProperties = securityProperties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        // /internal/** 也允许恢复用户上下文（Feign 代用户调用）
        return path.startsWith("/auth/")
                || path.startsWith("/actuator/")
                || path.equals("/error");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            if (isTrustedGatewayRequest(request)) {
                LoginUser loginUser = buildLoginUser(request);
                var authorities = RbacAuthorityMapper.toAuthorities(loginUser.getRoles(), loginUser.getPermissions());
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(loginUser, null, authorities);
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
                SecurityContextHolderUtil.setCurrentUser(loginUser);
            }
            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
            SecurityContextHolderUtil.clear();
        }
    }

    private boolean isTrustedGatewayRequest(HttpServletRequest request) {
        if (!StringUtils.hasText(request.getHeader(GatewayAuthHeaders.USER_ID))) {
            return false;
        }
        String expected = securityProperties.getInternalToken();
        String gatewayToken = request.getHeader(GatewayAuthHeaders.GATEWAY_TOKEN);
        if (StringUtils.hasText(gatewayToken) && gatewayToken.equals(expected)) {
            return true;
        }
        // Feign internal calls: InternalApiFilter already verified X-Internal-Token.
        // Accept user headers when internal token matches (GATEWAY_TOKEN may be absent).
        String path = request.getRequestURI();
        if (path != null && path.contains("/internal/")) {
            String internalToken = request.getHeader(SecurityProperties.INTERNAL_TOKEN_HEADER);
            return StringUtils.hasText(internalToken) && internalToken.equals(expected);
        }
        return false;
    }

    private LoginUser buildLoginUser(HttpServletRequest request) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(Long.valueOf(request.getHeader(GatewayAuthHeaders.USER_ID)));
        loginUser.setUsername(request.getHeader(GatewayAuthHeaders.USERNAME));
        loginUser.setRoles(GatewayAuthHeaders.parseCsv(request.getHeader(GatewayAuthHeaders.ROLES)));
        loginUser.setPermissions(GatewayAuthHeaders.parseCsv(request.getHeader(GatewayAuthHeaders.PERMISSIONS)));
        return loginUser;
    }
}
