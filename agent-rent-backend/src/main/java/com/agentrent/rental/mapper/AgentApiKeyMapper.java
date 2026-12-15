package com.agentrent.rental.mapper;

import com.agentrent.rental.entity.AgentApiKey;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 买家 API Key Mapper
 */
@Mapper
public interface AgentApiKeyMapper extends BaseMapper<AgentApiKey> {

    @Update("UPDATE agent_api_key SET total_calls = total_calls + 1, last_used_at = NOW() WHERE id = #{id}")
    int recordUsage(@Param("id") Long id);
}
