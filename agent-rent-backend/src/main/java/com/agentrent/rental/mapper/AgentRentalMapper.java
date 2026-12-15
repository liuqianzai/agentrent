package com.agentrent.rental.mapper;

import com.agentrent.rental.entity.AgentRental;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 智能体租赁 Mapper
 */
@Mapper
public interface AgentRentalMapper extends BaseMapper<AgentRental> {

    @Update("UPDATE agent_rental SET remaining_quota = remaining_quota - 1 WHERE id = #{id} AND status = 'ACTIVE' AND remaining_quota > 0")
    int decrementQuotaIfAvailable(@Param("id") Long id);

    @Update("UPDATE agent_rental SET remaining_quota = remaining_quota + 1 WHERE id = #{id}")
    int incrementQuota(@Param("id") Long id);
}
