package com.agentrent.agent.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 托管智能体 HTTP 工具保存请求体（单表来源：agent_tool）
 */
@Data
public class AgentToolSaveDto {

    @NotBlank(message = "工具名称不能为空")
    private String name;

    private String description;

    @NotBlank(message = "工具接口地址不能为空")
    private String endpointUrl;

    private String httpMethod;
    private String authHeader;
    private String triggerKeywords;
    private Integer enabled;
}
