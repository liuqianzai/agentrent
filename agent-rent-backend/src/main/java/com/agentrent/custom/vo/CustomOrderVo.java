package com.agentrent.custom.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 定制担保订单展示视图
 */
@Data
public class CustomOrderVo {

    // custom_order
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

    // sys_user
    private String buyerNickname;
    private String sellerNickname;

    // agent_info
    private String deliveredAgentName;
    private String deliveredAgentRuntimeType;
}
