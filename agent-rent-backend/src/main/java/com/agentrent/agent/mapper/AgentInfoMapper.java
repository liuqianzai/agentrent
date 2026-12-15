package com.agentrent.agent.mapper;

import com.agentrent.agent.entity.AgentInfo;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 智能体 Mapper
 */
@Mapper
public interface AgentInfoMapper extends BaseMapper<AgentInfo> {

    @Update("UPDATE agent_info SET call_count = call_count + 1 WHERE id = #{id}")
    int incrementCallCount(@Param("id") Long id);
}
