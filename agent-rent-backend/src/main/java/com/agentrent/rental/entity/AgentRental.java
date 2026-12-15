package com.agentrent.rental.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 智能体租赁订阅记录实体（单表来源：agent_rental）
 */
@Data
@TableName("agent_rental")
public class AgentRental {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long agentId;
    private Long buyerId;
    private String planType;
    private BigDecimal paidAmount;
    private Integer remainingQuota;
    private LocalDateTime expireAt;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
