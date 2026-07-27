package com.iris.api.feign;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.common.model.Result;
import com.iris.framework.security.config.SecurityProperties;
import com.iris.framework.security.context.DelegatedUserHolder;
import com.iris.framework.security.gateway.GatewayAuthHeaders;
import com.iris.framework.security.model.LoginUser;
import com.iris.framework.security.rbac.RbacUserContext;
import feign.RequestInterceptor;
import feign.Response;
import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;
import org.springframework.util.StringUtils;

import java.io.InputStream;

/**
 * 内部 Feign：X-Internal-Token；若当前有登录用户则转发网关用户头。
 */
public class InternalTokenFeignConfig {

    @Bean
    public RequestInterceptor internalTokenRequestInterceptor(SecurityProperties securityProperties) {
        return template -> {
            if (!isInternalPath(template.path(), template.url())) {
                return;
            }
            template.header(SecurityProperties.INTERNAL_TOKEN_HEADER, securityProperties.getInternalToken());
            LoginUser user = RbacUserContext.currentUser();
            if (user == null || user.getUserId() == null) {
                user = DelegatedUserHolder.get();
            }
            if (user == null || user.getUserId() == null) {
                return;
            }
            template.header(GatewayAuthHeaders.GATEWAY_TOKEN, securityProperties.getInternalToken());
            template.header(GatewayAuthHeaders.USER_ID, String.valueOf(user.getUserId()));
            if (StringUtils.hasText(user.getUsername())) {
                template.header(GatewayAuthHeaders.USERNAME, user.getUsername());
            }
            template.header(GatewayAuthHeaders.ROLES, GatewayAuthHeaders.joinCsv(user.getRoles()));
            template.header(GatewayAuthHeaders.PERMISSIONS, GatewayAuthHeaders.joinCsv(user.getPermissions()));
        };
    }

    private static boolean isInternalPath(String path, String url) {
        if (path != null && path.contains("/internal/")) {
            return true;
        }
        return url != null && url.contains("/internal/");
    }

    @Bean
    public ErrorDecoder resultErrorDecoder(ObjectMapper objectMapper) {
        ErrorDecoder fallback = new ErrorDecoder.Default();
        return (methodKey, response) -> {
            BizException biz = tryParseBizException(objectMapper, response);
            if (biz != null) {
                return biz;
            }
            return fallback.decode(methodKey, response);
        };
    }

    private static BizException tryParseBizException(ObjectMapper objectMapper, Response response) {
        if (response == null || response.body() == null) {
            return null;
        }
        try (InputStream in = response.body().asInputStream()) {
            byte[] bytes = in.readAllBytes();
            if (bytes.length == 0) {
                return null;
            }
            Result<?> result = objectMapper.readValue(bytes, Result.class);
            if (result != null && result.getCode() != 0 && StringUtils.hasText(result.getMessage())) {
                return new BizException(result.getCode(), result.getMessage());
            }
            if (result != null && result.getCode() != 0) {
                return new BizException(result.getCode(), "业务处理失败");
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}