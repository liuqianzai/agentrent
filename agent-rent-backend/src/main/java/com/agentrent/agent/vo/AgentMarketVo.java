package com.agentrent.agent.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 集市智能体卡片视图（不含任何卖家黑盒配置）
 */
@Data
public class AgentMarketVo {

    // agent_info
    private Long id;
    private Long sellerId;
    private String name;
    private String summary;
    private String category;
    private String tags;
    private String coverUrl;
    private String runtimeType;
    private Integer freeTrialCount;
    private BigDecimal pricePerCall;
    private BigDecimal priceWeekly;
    private BigDecimal priceMonthly;
    private Integer weeklyQuota;
    private Integer monthlyQuota;
    private Long callCount;
    private Integer rentalCount;
    private BigDecimal ratingAvg;
    private Integer ratingCount;
    private LocalDateTime createdAt;

    // sys_user
    private String sellerNickname;
    private String sellerAvatarUrl;
}
