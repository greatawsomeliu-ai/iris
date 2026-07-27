package com.iris.api.system.vo;

import lombok.Data;

import java.util.List;

/**
 * 跨服务共享的登录用户视图（auth / system 收发必须使用同一类型）。
 */
@Data
public class LoginUserVo {
    private Long userId;
    private String username;
    private String nickname;
    private Long avatarFileId;
    private String phone;
    private String email;
    private List<String> roles;
    private List<String> permissions;
}
