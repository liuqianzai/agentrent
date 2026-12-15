package com.agentrent.rental.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 智能体评价展示视图
 */
@Data
public class ReviewVo {

    // agent_review
    private Long id;
    private Long agentId;
    private Long userId;
    private Integer rating;
    private String content;
    private LocalDateTime createdAt;

    // sys_user
    private String userNickname;
    private String userAvatarUrl;
}
