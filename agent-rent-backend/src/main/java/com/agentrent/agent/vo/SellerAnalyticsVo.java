package com.agentrent.agent.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * 创作者数据概览与趋势统计视图（聚合计算字段）
 */
@Data
public class SellerAnalyticsVo {

    private Integer totalAgents;
    private Integer publishedAgents;
    private Long totalCalls;
    private Integer totalRentals;
    private BigDecimal totalEarned;
    private BigDecimal last7DaysIncome;
    private Long last7DaysCalls;
    private List<DailyMetric> dailyStats;
    private List<TopAgentItem> topAgents;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DailyMetric {
        private String date;
        private BigDecimal income;
        private Long calls;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TopAgentItem {
        private Long id;
        private String name;
        private Long callCount;
        private Integer rentalCount;
        private BigDecimal ratingAvg;
    }
}
