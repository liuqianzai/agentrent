package com.agentrent.runtime.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 运行时会话与对话请求参数集合
 */
public final class RuntimeRequests {

    private RuntimeRequests() {
    }

    public record SessionCreate(
            @NotNull(message = "智能体 ID 不能为空") Long agentId,
            String title,
            Boolean sandbox) {
    }

    public record ChatStream(
            @NotNull(message = "会话 ID 不能为空") Long sessionId,
            @NotBlank(message = "发送内容不能为空") String content) {
    }
}
