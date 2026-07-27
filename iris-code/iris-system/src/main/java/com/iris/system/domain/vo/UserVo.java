package com.iris.system.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class UserVo {
    private Long id;
    private String username;
    private String nickname;
    private Long avatarFileId;
    private String phone;
    private String email;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private List<Long> roleIds;
    private List<String> roleCodes;
    private List<String> roleNames;
    private List<String> permissions;
}