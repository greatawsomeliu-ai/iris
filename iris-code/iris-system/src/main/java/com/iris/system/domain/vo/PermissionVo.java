package com.iris.system.domain.vo;

import lombok.Data;

@Data
public class PermissionVo {
    private Long id;
    private String permissionCode;
    private String permissionName;
    private Integer status;
}