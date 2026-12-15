package com.agentrent.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 托管智能体 HTTP 工具扩展实体（单表来源：agent_tool）
 */
@Data
@TableName("agent_tool")
public class AgentTool {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long agentId;
    private String name;
    private String description;
    private String endpointUrl;
    private String httpMethod;
    private String authHeader;
    private String triggerKeywords;
    private Integer enabled;
    private LocalDateTime createdAt;
}
