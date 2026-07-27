package com.iris.gateway.handler;

import com.iris.framework.common.enums.CommonErrorCode;
import com.iris.gateway.support.GatewayJsonResponseWriter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 网关层统一异常输出为 Result JSON。
 */
@Slf4j
@Component
@Order(-2)
public class GatewayErrorWebExceptionHandler implements ErrorWebExceptionHandler {

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }

        String path = exchange.getRequest().getURI().getRawPath();
        if (ex instanceof ResponseStatusException rse) {
            HttpStatus status = HttpStatus.resolve(rse.getStatusCode().value());
            if (status == HttpStatus.NOT_FOUND) {
                log.warn("网关路由不存在 path={}", path);
                return GatewayJsonResponseWriter.write(exchange, CommonErrorCode.NOT_FOUND);
            }
            if (status == HttpStatus.UNAUTHORIZED) {
                return GatewayJsonResponseWriter.write(exchange, CommonErrorCode.UNAUTHORIZED);
            }
            if (status == HttpStatus.FORBIDDEN) {
                return GatewayJsonResponseWriter.write(exchange, CommonErrorCode.FORBIDDEN);
            }
            log.warn("网关状态异常 path={} status={} message={}", path, rse.getStatusCode().value(), rse.getReason());
            return GatewayJsonResponseWriter.write(exchange, CommonErrorCode.SYSTEM_ERROR.getCode(),
                    rse.getReason() == null ? CommonErrorCode.SYSTEM_ERROR.getMessage() : rse.getReason());
        }

        log.error("网关未处理异常 path={}", path, ex);
        return GatewayJsonResponseWriter.write(exchange, CommonErrorCode.SYSTEM_ERROR);
    }
}
