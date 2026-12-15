package com.agentrent.custom.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * 定制需求、接单、交付与沟通请求参数集合
 */
public final class CustomRequests {

    private CustomRequests() {
    }

    public record DemandCreate(
            @NotBlank(message = "需求标题不能为空") String title,
            @NotBlank(message = "详细需求描述不能为空") String description,
            @NotBlank(message = "业务分类不能为空") String category,
            @NotNull(message = "最低预算不能为空") @DecimalMin("10.00") BigDecimal budgetMin,
            @NotNull(message = "最高预算不能为空") @DecimalMin("10.00") BigDecimal budgetMax,
            @NotNull(message = "期望交付天数不能为空") @Min(1) Integer deliveryDays) {
    }

    public record BidCreate(
            @NotNull(message = "报价金额不能为空") @DecimalMin("10.00") BigDecimal quotePrice,
            @NotNull(message = "承诺天数不能为空") @Min(1) Integer deliveryDays,
            @NotBlank(message = "技术方案说明不能为空") String proposal) {
    }

    public record DirectOrder(
            @NotNull(message = "目标卖家不能为空") Long sellerId,
            @NotBlank(message = "定制标题不能为空") String title,
            @NotBlank(message = "定制需求说明不能为空") String requirement,
            @NotNull(message = "托管金额不能为空") @DecimalMin("10.00") BigDecimal escrowAmount,
            @NotNull(message = "交付天数不能为空") @Min(1) Integer deliveryDays,
            Boolean transferOwnership) {
    }

    public record DeliverOrder(
            Long existingAgentId,
            String newAgentName,
            String newAgentSummary,
            String runtimeType,
            String systemPrompt,
            String welcomeMessage,
            String modelName,
            String externalApiUrl,
            String externalApiKey,
            String deliveryNote) {
    }

    public record OrderMessage(
            @NotBlank(message = "目标类型不能为空") String targetType,
            @NotNull(message = "目标 ID 不能为空") Long targetId,
            @NotNull(message = "接收方不能为空") Long receiverId,
            @NotBlank(message = "留言内容不能为空") String content) {
    }

    public record OrderActionRemark(String remark) {
    }
}
