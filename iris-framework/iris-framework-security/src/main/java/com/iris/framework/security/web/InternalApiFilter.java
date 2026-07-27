package com.iris.framework.security.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iris.framework.common.enums.CommonErrorCode;
import com.iris.framework.common.model.Result;
import com.iris.framework.security.config.SecurityProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 校验内部调用令牌 {@link SecurityProperties#INTERNAL_TOKEN_HEADER}。
 */
@Slf4j
public class InternalApiFilter extends OncePerRequestFilter {

    private final SecurityProperties securityProperties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public InternalApiFilter(SecurityProperties securityProperties) {
        this.securityProperties = securityProperties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/internal/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String token = request.getHeader(SecurityProperties.INTERNAL_TOKEN_HEADER);
        if (!StringUtils.hasText(token)) {
            writeForbidden(request, response,
                    "内部接口鉴权失败：缺少请求头 " + SecurityProperties.INTERNAL_TOKEN_HEADER);
            return;
        }
        if (!token.equals(securityProperties.getInternalToken())) {
            writeForbidden(request, response,
                    "内部接口鉴权失败：请求头 " + SecurityProperties.INTERNAL_TOKEN_HEADER + " 与配置 iris.security.internal-token 不匹配");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void writeForbidden(HttpServletRequest request, HttpServletResponse response, String message)
            throws IOException {
        log.warn("{} {} -> 403, reason={}", request.getMethod(), request.getRequestURI(), message);
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(
                Result.fail(CommonErrorCode.FORBIDDEN.getCode(), message)));
    }
}
