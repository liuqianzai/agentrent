package com.agentrent.custom.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 定制需求详情与投标列表视图
 */
@Data
public class DemandDetailVo {

    // custom_demand
    private Long id;
    private Long buyerId;
    private String title;
    private String description;
    private String category;
    private BigDecimal budgetMin;
    private BigDecimal budgetMax;
    private Integer deliveryDays;
    private String status;
    private Integer bidCount;
    private LocalDateTime createdAt;

    // sys_user
    private String buyerNickname;
    private String buyerAvatarUrl;

    // custom_bid + sys_user（逻辑组装）
    private List<BidItem> bids;

    @Data
    public static class BidItem {
        // custom_bid
        private Long id;
        private Long demandId;
        private Long sellerId;
        private BigDecimal quotePrice;
        private Integer deliveryDays;
        private String proposal;
        private String status;
        private LocalDateTime createdAt;

        // sys_user
        private String sellerNickname;
        private String sellerAvatarUrl;
        private String sellerSkills;
    }
}
