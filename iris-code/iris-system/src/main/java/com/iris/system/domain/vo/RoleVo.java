package com.iris.system.domain.vo;

import lombok.Data;

import java.util.List;

@Data
public class RoleVo {
    private Long id;
    private String roleCode;
    private String roleName;
    private Integer status;
    private List<Long> permissionIds;
    private List<String> permissionCodes;
}