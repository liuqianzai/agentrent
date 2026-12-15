package com.agentrent.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 智能体知识库文档实体（单表来源：agent_knowledge_doc）
 */
@Data
@TableName("agent_knowledge_doc")
public class AgentKnowledgeDoc {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long agentId;
    private String fileName;
    private String fileType;
    private Integer charCount;
    private Integer chunkCount;
    private String status;
    private LocalDateTime createdAt;
}
