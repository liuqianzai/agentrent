package com.agentrent.custom.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 需求与定制订单沟通留言视图
 */
@Data
public class OrderMessageVo {

    // custom_order_message
    private Long id;
    private String targetType;
    private Long targetId;
    private Long senderId;
    private Long receiverId;
    private String content;
    private Integer isRead;
    private LocalDateTime createdAt;

    // sys_user
    private String senderNickname;
    private String senderAvatarUrl;
}
