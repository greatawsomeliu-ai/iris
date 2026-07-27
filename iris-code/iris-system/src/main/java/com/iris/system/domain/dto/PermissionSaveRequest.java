package com.iris.system.domain.dto;

import lombok.Data;

@Data
public class PermissionSaveRequest {
    private String permissionCode;
    private String permissionName;
    private Integer status;
}
