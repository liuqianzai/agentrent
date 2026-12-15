package com.agentrent.rental.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 我的智能体租赁与拥有列表视图
 */
@Data
public class RentalItemVo {

    // agent_rental
    private Long rentalId;
    private Long agentId;
    private String planType;
    private BigDecimal paidAmount;
    private Integer remainingQuota;
    private LocalDateTime expireAt;
    private String status;
    private LocalDateTime createdAt;

    // agent_info
    private String agentName;
    private String agentSummary;
    private String agentCategory;
    private String runtimeType;
    private String visibility;
    private BigDecimal pricePerCall;

    // 计算/逻辑字段
    private Boolean isOwnedCustom;
}
