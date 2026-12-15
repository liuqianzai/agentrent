package com.agentrent.rental.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 智能体评价实体（单表来源：agent_review）
 */
@Data
@TableName("agent_review")
public class AgentReview {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long agentId;
    private Long userId;
    private Integer rating;
    private String content;
    private LocalDateTime createdAt;
}
