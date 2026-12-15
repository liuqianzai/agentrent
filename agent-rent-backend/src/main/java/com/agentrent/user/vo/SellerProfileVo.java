package com.agentrent.user.vo;

import com.agentrent.agent.vo.AgentMarketVo;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 开发者/卖家公开主页视图
 */
@Data
public class SellerProfileVo {

    // sys_user
    private Long userId;
    private String username;
    private String nickname;
    private String avatarUrl;
    private String bio;
    private String skills;
    private LocalDateTime createdAt;

    // 计算/统计字段
    private Integer publishedAgentCount;
    private Long completedCustomOrderCount;
    private BigDecimal avgRating;
    private List<AgentMarketVo> publishedAgents;
}
