package com.iris.framework.web.config;

import com.iris.framework.common.model.Result;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestControllerAdvice
public class WebResponseConfig implements ResponseBodyAdvice<Object> {
    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return returnType.getDeclaringClass().isAnnotationPresent(RestController.class);
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
                                  Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        if (body == null || body instanceof Result<?> || body instanceof SseEmitter
                || body instanceof StreamingResponseBody || body instanceof byte[]
                || body instanceof ResponseEntity<?>) {
            return body;
        }
        if (selectedContentType != null && selectedContentType.includes(MediaType.TEXT_EVENT_STREAM)) {
            return body;
        }
        Class<?> type = body.getClass();
        String name = type.getName();
        if (name.startsWith("reactor.core.publisher.") || name.contains("Flux") || name.contains("Mono")) {
            return body;
        }
        return Result.success(body);
    }
}
