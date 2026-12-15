package com.agentrent.user.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录响应视图（计算/组合字段）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthVo {

    private String token;
    private UserProfileVo user;
}
