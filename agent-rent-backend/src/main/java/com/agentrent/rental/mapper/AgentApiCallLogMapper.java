package com.agentrent.rental.mapper;

import com.agentrent.rental.entity.AgentApiCallLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 开放网关 API 调用日志 Mapper
 */
@Mapper
public interface AgentApiCallLogMapper extends BaseMapper<AgentApiCallLog> {
}
