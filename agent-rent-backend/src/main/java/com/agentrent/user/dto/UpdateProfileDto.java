package com.agentrent.user.dto;

import lombok.Data;

/**
 * 个人资料更新请求体（单表来源：sys_user）
 */
@Data
public class UpdateProfileDto {

    private String nickname;
    private String avatarUrl;
    private String bio;
    private String skills;
}
