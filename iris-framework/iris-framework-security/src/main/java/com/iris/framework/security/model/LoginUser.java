package com.iris.framework.security.model;

import lombok.Data;

import java.util.List;

@Data
public class LoginUser {
    private Long userId;
    private String username;
    private List<String> roles;
    private List<String> permissions;
}
