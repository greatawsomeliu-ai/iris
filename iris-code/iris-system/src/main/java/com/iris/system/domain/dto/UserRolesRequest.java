package com.iris.system.domain.dto;

import lombok.Data;

import java.util.List;

@Data
public class UserRolesRequest {
    private List<Long> roleIds;
}