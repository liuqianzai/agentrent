package com.agentrent.user.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 当前登录用户信息视图
 */
@Data
public class UserProfileVo {

    // sys_user
    private Long id;
    private String username;
    private String nickname;
    private String avatarUrl;
    private String bio;
    private String skills;
    private String role;
    private String status;
    private LocalDateTime createdAt;

    // wallet_account
    private BigDecimal balance;
    private BigDecimal frozenBalance;
    private BigDecimal totalEarned;
}
