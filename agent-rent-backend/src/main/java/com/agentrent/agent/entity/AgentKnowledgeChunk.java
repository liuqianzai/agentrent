package com.agentrent.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 智能体知识库切片实体（单表来源：agent_knowledge_chunk）
 */
@Data
@TableName("agent_knowledge_chunk")
public class AgentKnowledgeChunk {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long agentId;
    private Long docId;
    private Integer chunkIndex;
    private String content;
    private byte[] embeddingBlob;
    private Integer embeddingDim;
    private LocalDateTime createdAt;
}
