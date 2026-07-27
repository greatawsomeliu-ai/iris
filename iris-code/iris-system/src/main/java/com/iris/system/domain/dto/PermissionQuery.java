package com.iris.system.domain.dto;

import com.iris.framework.common.model.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class PermissionQuery extends PageRequest {
    private String permissionCode;
    private String permissionName;
    private Integer status;
}
