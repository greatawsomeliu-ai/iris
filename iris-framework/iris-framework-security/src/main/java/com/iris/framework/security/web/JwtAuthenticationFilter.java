package com.iris.framework.security.web;

import com.iris.framework.cache.constant.RedisKeyConstants;
import com.iris.framework.cache.helper.CacheHelper;
import com.iris.framework.security.context.SecurityContextHolderUtil;
import com.iris.framework.security.model.LoginUser;
import com.iris.framework.security.rbac.RbacAuthorityMapper;
import com.iris.framework.security.token.JwtTokenService;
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
import java.util.List;

public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtTokenService jwtTokenService;
    private final CacheHelper cacheHelper;

    public JwtAuthenticationFilter(JwtTokenService jwtTokenService, CacheHelper cacheHelper) {
        this.jwtTokenService = jwtTokenService;
        this.cacheHelper = cacheHelper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String authorization = request.getHeader("Authorization");
            if (StringUtils.hasText(authorization) && authorization.startsWith("Bearer ")) {
                String token = authorization.substring(7);
                try {
                    if (jwtTokenService.isAccessToken(token) && !isBlacklisted(token)) {
                        var claims = jwtTokenService.parseToken(token);
                        LoginUser loginUser = new LoginUser();
                        loginUser.setUserId(Long.valueOf(claims.getSubject()));
                        loginUser.setUsername(claims.get("username", String.class));
                        loginUser.setRoles(claims.get("roles", List.class));
                        loginUser.setPermissions(claims.get("permissions", List.class));

                        var authorities = RbacAuthorityMapper.toAuthorities(loginUser.getRoles(), loginUser.getPermissions());
                        UsernamePasswordAuthenticationToken authentication =
                                new UsernamePasswordAuthenticationToken(loginUser, null, authorities);
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                        SecurityContextHolderUtil.setCurrentUser(loginUser);
                    }
                } catch (Exception ignored) {
                    // 无效 token 不中断请求，由后续鉴权规则处理
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
            SecurityContextHolderUtil.clear();
        }
    }

    private boolean isBlacklisted(String token) {
        return cacheHelper.hasKey(String.format(RedisKeyConstants.AUTH_BLACKLIST, token.hashCode()));
    }
}
