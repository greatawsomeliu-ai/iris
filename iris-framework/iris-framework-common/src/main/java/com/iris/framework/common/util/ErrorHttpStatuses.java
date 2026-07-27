package com.iris.framework.common.util;

/**
 * Map business error codes to HTTP status.
 * 4xxxx/5xxxx -> code/100; 6xxxx business -> 400.
 */
public final class ErrorHttpStatuses {
    private ErrorHttpStatuses() {
    }

    public static int resolve(int bizCode) {
        if (bizCode == 0) {
            return 200;
        }
        if (bizCode >= 60000 && bizCode < 70000) {
            return 400;
        }
        int http = bizCode / 100;
        if (http >= 100 && http <= 599) {
            return http;
        }
        return 500;
    }
}
