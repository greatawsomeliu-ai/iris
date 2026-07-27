package com.iris.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.iris.system.domain.entity.SysPermission;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface SysPermissionMapper extends BaseMapper<SysPermission> {
    List<String> selectPermissionCodesByUserId(@Param("userId") Long userId);
}
