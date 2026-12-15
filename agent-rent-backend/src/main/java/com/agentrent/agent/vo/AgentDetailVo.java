package com.agentrent.agent.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 集市智能体公开详情视图（黑盒运行，不包含提示词和外部密钥）
 */
@Data
public class AgentDetailVo {

    // agent_info
    private Long id;
    private Long sellerId;
    private Long ownerUserId;
    private String name;
    private String summary;
    private String description;
    private String category;
    private String tags;
    private String coverUrl;
    private String runtimeType;
    private String visibility;
    private String status;
    private String welcomeMessage;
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
    private String sellerBio;

    // 计算/逻辑字段
    private Integer remainingFreeTrials;
    private Boolean hasActiveRental;
    private String activePlanType;
    private Integer activeRemainingQuota;
    private LocalDateTime activeExpireAt;
    private Long knowledgeDocCount;
}
