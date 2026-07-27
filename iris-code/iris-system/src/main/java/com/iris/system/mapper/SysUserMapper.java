package com.iris.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.iris.system.domain.entity.SysUser;
import org.apache.ibatis.annotations.Param;

import java.util.Optional;

public interface SysUserMapper extends BaseMapper<SysUser> {
    Optional<SysUser> selectByUsername(@Param("username") String username);
}
