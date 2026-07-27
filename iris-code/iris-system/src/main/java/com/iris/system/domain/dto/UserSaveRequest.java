package com.iris.system.domain.dto;

import lombok.Data;

import java.util.List;

@Data
public class UserSaveRequest {
    private String username;
    private String password;
    private String nickname;
    private Long avatarFileId;
    private Boolean updateAvatar;
    private String phone;
    private String email;
    private Integer status;
    private List<Long> roleIds;
}