package com.agentrent.runtime.mapper;

import com.agentrent.runtime.entity.ChatMessage;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 对话消息 Mapper
 */
@Mapper
public interface ChatMessageMapper extends BaseMapper<ChatMessage> {

    @Select("SELECT DATE_FORMAT(m.created_at, '%Y-%m-%d') AS statDate, COUNT(1) AS totalCalls " +
            "FROM chat_message m INNER JOIN agent_info a ON m.agent_id = a.id " +
            "WHERE a.seller_id = #{sellerId} AND m.role = 'assistant' AND m.billing_mode <> 'WELCOME' " +
            "AND m.created_at >= #{startTime} " +
            "GROUP BY DATE_FORMAT(m.created_at, '%Y-%m-%d')")
    List<Map<String, Object>> countSellerDailyCalls(@Param("sellerId") Long sellerId, @Param("startTime") LocalDateTime startTime);
}
