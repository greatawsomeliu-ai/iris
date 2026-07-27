package com.iris.system.domain.dto;

import com.iris.framework.common.model.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class RoleQuery extends PageRequest {
    private String roleCode;
    private String roleName;
    private Integer status;
}