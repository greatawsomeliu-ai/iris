package com.iris.system.domain.dto;

import lombok.Data;

import java.util.List;

@Data
public class RoleSaveRequest {
    private String roleCode;
    private String roleName;
    private Integer status;
    private List<Long> permissionIds;
}