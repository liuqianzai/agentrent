package com.agentrent.rental.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 开放网关 API 调用日志实体（单表来源：agent_api_call_log）
 */
@Data
@TableName("agent_api_call_log")
public class AgentApiCallLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long apiKeyId;
    private Long userId;
    private Long agentId;
    private Integer streamMode;
    private String billingMode;
    private BigDecimal costPoints;
    private Integer latencyMs;
    private String status;
    private String errorMessage;
    private LocalDateTime createdAt;
}
