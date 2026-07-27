package com.iris.system.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@RequestMapping("/system/auth")
public interface UserAuthApi {
    @GetMapping("/roles/{userId}")
    java.util.List<String> loadRoles(@PathVariable("userId") Long userId);

    @GetMapping("/permissions/{userId}")
    java.util.List<String> loadPermissions(@PathVariable("userId") Long userId);
}
