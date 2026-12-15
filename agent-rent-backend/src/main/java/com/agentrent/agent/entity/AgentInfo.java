package com.agentrent.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 智能体商品与运行配置实体（单表来源：agent_info）
 */
@Data
@TableName("agent_info")
public class AgentInfo {

    @TableId(type = IdType.AUTO)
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
    private String auditRemark;
    private String systemPrompt;
    private String welcomeMessage;
    private String modelName;
    private BigDecimal temperature;
    private Integer maxTokens;
    private String externalApiUrl;
    private String externalApiKey;
    private String externalProtocol;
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
    private LocalDateTime updatedAt;
}
