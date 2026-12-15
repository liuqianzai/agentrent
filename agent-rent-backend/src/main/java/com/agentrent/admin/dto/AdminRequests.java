package com.agentrent.admin.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 管理后台审核与仲裁请求参数集合
 */
public final class AdminRequests {

    private AdminRequests() {
    }

    public record AuditAgent(
            @NotBlank(message = "审核结果状态不能为空") String status,
            String auditRemark) {
    }

    public record Arbitrate(
            @NotBlank(message = "仲裁裁决不能为空") String decision,
            String arbitrationResult) {
    }
}
