package com.iris.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.iris.system.domain.entity.SysRole;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface SysRoleMapper extends BaseMapper<SysRole> {
    List<String> selectRoleCodesByUserId(@Param("userId") Long userId);

    List<Long> selectRoleIdsByUserId(@Param("userId") Long userId);
}