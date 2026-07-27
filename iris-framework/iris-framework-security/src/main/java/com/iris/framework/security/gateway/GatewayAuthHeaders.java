package com.iris.framework.security.gateway;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public final class GatewayAuthHeaders {
    public static final String GATEWAY_TOKEN = "X-Gateway-Token";
    public static final String USER_ID = "X-User-Id";
    public static final String USERNAME = "X-Username";
    public static final String ROLES = "X-Roles";
    public static final String PERMISSIONS = "X-Permissions";

    public static final List<String> STRIP_ON_INGRESS = List.of(
            GATEWAY_TOKEN, USER_ID, USERNAME, ROLES, PERMISSIONS
    );

    private GatewayAuthHeaders() {
    }

    public static List<String> parseCsv(String value) {
        if (value == null || value.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(part -> !part.isEmpty())
                .collect(Collectors.toList());
    }

    public static String joinCsv(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        return String.join(",", values);
    }
}
