package com.agentrent.rental.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 买家专属 API Key 实体（单表来源：agent_api_key）
 */
@Data
@TableName("agent_api_key")
public class AgentApiKey {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long agentId;
    private String keyName;
    private String apiKey;
    private Long totalCalls;
    private String status;
    private LocalDateTime lastUsedAt;
    private LocalDateTime createdAt;
}
