package com.agentrent.rental.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 租赁、API Key 与评价请求参数集合
 */
public final class RentalRequests {

    private RentalRequests() {
    }

    public record RentCreate(
            @NotNull(message = "智能体 ID 不能为空") Long agentId,
            @NotBlank(message = "计费方案不能为空") String planType) {
    }

    public record ApiKeyCreate(
            @NotNull(message = "智能体 ID 不能为空") Long agentId,
            @NotBlank(message = "密钥名称不能为空") String keyName) {
    }

    public record ReviewCreate(
            @NotNull(message = "评分不能为空")
            @Min(value = 1, message = "评分最低 1 分")
            @Max(value = 5, message = "评分最高 5 分")
            Integer rating,
            @NotBlank(message = "评价内容不能为空") String content) {
    }
}
