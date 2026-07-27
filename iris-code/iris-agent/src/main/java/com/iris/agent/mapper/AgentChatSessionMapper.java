package com.iris.agent.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.iris.agent.domain.entity.AgentChatSession;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AgentChatSessionMapper extends BaseMapper<AgentChatSession> {
}
