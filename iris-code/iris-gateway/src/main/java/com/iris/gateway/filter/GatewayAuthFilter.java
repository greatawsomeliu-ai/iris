package com.iris.gateway.filter;

import com.iris.framework.cache.constant.RedisKeyConstants;
import com.iris.framework.cache.helper.CacheHelper;
import com.iris.framework.security.config.SecurityProperties;
import com.iris.framework.security.gateway.GatewayAuthHeaders;
import com.iris.framework.security.token.JwtTokenService;
import com.iris.gateway.config.GatewayConstants;
import io.jsonwebtoken.Claims;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Gateway 统一鉴权：校验 accessToken + 黑名单，再注入下游可信 Header。
 */
@Slf4j
public class GatewayAuthFilter implements GlobalFilter, Ordered {
    private final JwtTokenService jwtTokenService;
    private final CacheHelper cacheHelper;
    private final SecurityProperties securityProperties;

    public GatewayAuthFilter(JwtTokenService jwtTokenService,
                             CacheHelper cacheHelper,
                             SecurityProperties securityProperties) {
        this.jwtTokenService = jwtTokenService;
        this.cacheHelper = cacheHelper;
        this.securityProperties = securityProperties;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        if (path.startsWith("/internal/") || path.startsWith(GatewayConstants.API_PREFIX + "/internal/")) {
            exchange.getResponse().setStatusCode(HttpStatus.NOT_FOUND);
            return exchange.getResponse().setComplete();
        }
        // 公开：登录；agent 仅调试/旧预览接口免登（对话 /agent/chat 需登录）
        if (path.startsWith(GatewayConstants.API_PREFIX + "/auth/")
                || path.startsWith(GatewayConstants.API_PREFIX + "/agent/test")
                || path.startsWith(GatewayConstants.API_PREFIX + "/agent/review")) {
            return chain.filter(stripGatewayHeaders(exchange));
        }

        String authorization = exchange.getRequest().getHeaders().getFirst("Authorization");
        if (!StringUtils.hasText(authorization) || !authorization.startsWith("Bearer ")) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String token = authorization.substring(7);
        try {
            if (!jwtTokenService.isAccessToken(token)) {
                exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                return exchange.getResponse().setComplete();
            }
            Claims claims = jwtTokenService.parseToken(token);
            if (isBlacklisted(claims)) {
                exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                return exchange.getResponse().setComplete();
            }
            return chain.filter(injectUserHeaders(exchange, claims));
        } catch (Exception ex) {
            log.warn("Gateway auth failed path={} message={}", path, ex.getMessage());
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }
    }

    private boolean isBlacklisted(Claims claims) {
        try {
            String key = String.format(RedisKeyConstants.AUTH_BLACKLIST, jwtTokenService.resolveBlacklistId(claims));
            return Boolean.TRUE.equals(cacheHelper.hasKey(key));
        } catch (Exception ex) {
            // Redis 异常时不阻断已验签通过的请求，避免刚登录就 401
            log.warn("blacklist check failed, skip. message={}", ex.getMessage());
            return false;
        }
    }

    private ServerWebExchange stripGatewayHeaders(ServerWebExchange exchange) {
        ServerHttpRequest.Builder builder = exchange.getRequest().mutate();
        GatewayAuthHeaders.STRIP_ON_INGRESS.forEach(header -> builder.headers(httpHeaders -> httpHeaders.remove(header)));
        return exchange.mutate().request(builder.build()).build();
    }

    private ServerWebExchange injectUserHeaders(ServerWebExchange exchange, Claims claims) {
        ServerHttpRequest.Builder builder = exchange.getRequest().mutate();
        GatewayAuthHeaders.STRIP_ON_INGRESS.forEach(header -> builder.headers(httpHeaders -> httpHeaders.remove(header)));

        builder.header(GatewayAuthHeaders.GATEWAY_TOKEN, securityProperties.getInternalToken());
        builder.header(GatewayAuthHeaders.USER_ID, claims.getSubject());
        builder.header(GatewayAuthHeaders.USERNAME, claims.get("username", String.class));

        @SuppressWarnings("unchecked")
        List<String> roles = claims.get("roles", List.class);
        @SuppressWarnings("unchecked")
        List<String> permissions = claims.get("permissions", List.class);
        builder.header(GatewayAuthHeaders.ROLES, GatewayAuthHeaders.joinCsv(roles));
        builder.header(GatewayAuthHeaders.PERMISSIONS, GatewayAuthHeaders.joinCsv(permissions));

        return exchange.mutate().request(builder.build()).build();
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
