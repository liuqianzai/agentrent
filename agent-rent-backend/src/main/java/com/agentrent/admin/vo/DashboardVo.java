package com.agentrent.admin.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 平台运营数据概览视图（聚合统计字段）
 */
@Data
public class DashboardVo {

    private Long userCount;
    private Long publishedAgentCount;
    private Long pendingAgentCount;
    private Long totalRentalCount;
    private Long totalCustomOrderCount;
    private Long disputedOrderCount;
    private BigDecimal totalPlatformFee;
}
