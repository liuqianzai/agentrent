package com.agentrent.user.service;

import com.agentrent.agent.entity.AgentInfo;
import com.agentrent.agent.mapper.AgentInfoMapper;
import com.agentrent.agent.service.AgentService;
import com.agentrent.common.BusinessException;
import com.agentrent.custom.entity.CustomOrder;
import com.agentrent.custom.mapper.CustomOrderMapper;
import com.agentrent.user.entity.SysUser;
import com.agentrent.user.mapper.SysUserMapper;
import com.agentrent.user.vo.SellerProfileVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 开发者主页与用户扩展服务
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final SysUserMapper sysUserMapper;
    private final AgentInfoMapper agentInfoMapper;
    private final CustomOrderMapper customOrderMapper;
    private final AgentService agentService;

    public SellerProfileVo getSellerProfile(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "开发者不存在");
        }
        List<AgentInfo> published = agentInfoMapper.selectList(
                new LambdaQueryWrapper<AgentInfo>()
                        .eq(AgentInfo::getSellerId, userId)
                        .eq(AgentInfo::getVisibility, "PUBLIC")
                        .eq(AgentInfo::getStatus, "PUBLISHED")
                        .orderByDesc(AgentInfo::getCallCount));

        Long completedCustomOrders = customOrderMapper.selectCount(
                new LambdaQueryWrapper<CustomOrder>()
                        .eq(CustomOrder::getSellerId, userId)
                        .eq(CustomOrder::getStatus, "COMPLETED"));

        BigDecimal avgRating = new BigDecimal("5.00");
        if (!published.isEmpty()) {
            BigDecimal sum = published.stream()
                    .map(AgentInfo::getRatingAvg)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            avgRating = sum.divide(BigDecimal.valueOf(published.size()), 2, RoundingMode.HALF_UP);
        }

        SellerProfileVo vo = new SellerProfileVo();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setAvatarUrl(user.getAvatarUrl());
        vo.setBio(user.getBio());
        vo.setSkills(user.getSkills());
        vo.setCreatedAt(user.getCreatedAt());
        vo.setPublishedAgentCount(published.size());
        vo.setCompletedCustomOrderCount(completedCustomOrders);
        vo.setAvgRating(avgRating);
        vo.setPublishedAgents(agentService.toMarketVos(published));
        return vo;
    }
}
