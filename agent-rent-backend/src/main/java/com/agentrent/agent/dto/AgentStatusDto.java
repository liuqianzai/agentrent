package com.agentrent.agent.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 智能体上下架请求体（单表来源：agent_info）
 */
@Data
public class AgentStatusDto {

    @NotBlank(message = "目标状态不能为空")
    private String status;
}
