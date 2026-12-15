package com.agentrent.custom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 定制担保订单实体（单表来源：custom_order）
 */
@Data
@TableName("custom_order")
public class CustomOrder {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private String sourceType;
    private Long demandId;
    private Long bidId;
    private Long buyerId;
    private Long sellerId;
    private String title;
    private String requirement;
    private BigDecimal escrowAmount;
    private BigDecimal platformFee;
    private Integer deliveryDays;
    private Long deliveredAgentId;
    private String deliveryNote;
    private Integer transferOwnership;
    private String status;
    private String disputeReason;
    private String arbitrationResult;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
