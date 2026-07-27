package com.iris.system.mapper;

import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface SysUserRoleMapper {
    int deleteByUserId(@Param("userId") Long userId);

    int insertBatch(@Param("userId") Long userId, @Param("roleIds") List<Long> roleIds);
}