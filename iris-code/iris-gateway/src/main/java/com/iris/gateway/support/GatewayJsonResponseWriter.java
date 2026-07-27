package com.iris.gateway.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iris.framework.common.enums.CommonErrorCode;
import com.iris.framework.common.model.Result;
import com.iris.framework.common.util.ErrorHttpStatuses;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

public final class GatewayJsonResponseWriter {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private GatewayJsonResponseWriter() {
    }

    public static Mono<Void> write(ServerWebExchange exchange, CommonErrorCode errorCode) {
        return write(exchange, errorCode.getCode(), errorCode.getMessage());
    }

    public static Mono<Void> write(ServerWebExchange exchange, int code, String message) {
        ServerHttpResponse response = exchange.getResponse();
        if (response.isCommitted()) {
            return Mono.empty();
        }
        HttpStatus status = HttpStatus.resolve(ErrorHttpStatuses.resolve(code));
        response.setStatusCode(status == null ? HttpStatus.INTERNAL_SERVER_ERROR : status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        try {
            byte[] bytes = OBJECT_MAPPER.writeValueAsString(Result.fail(code, message))
                    .getBytes(StandardCharsets.UTF_8);
            DataBuffer buffer = response.bufferFactory().wrap(bytes);
            return response.writeWith(Mono.just(buffer));
        } catch (Exception ex) {
            return Mono.error(ex);
        }
    }
}
