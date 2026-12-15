package com.agentrent.agent.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 卖家保存智能体请求体（单表来源：agent_info）
 */
@Data
public class AgentSaveDto {

    @NotBlank(message = "智能体名称不能为空")
    private String name;

    @NotBlank(message = "一句话简介不能为空")
    private String summary;

    private String description;

    @NotBlank(message = "分类不能为空")
    private String category;

    private String tags;
    private String coverUrl;

    @NotBlank(message = "运行模式不能为空")
    private String runtimeType;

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
}
