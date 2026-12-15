package com.agentrent.admin.service;

import com.agentrent.admin.dto.AdminRequests;
import com.agentrent.admin.vo.DashboardVo;
import com.agentrent.agent.entity.AgentInfo;
import com.agentrent.agent.mapper.AgentInfoMapper;
import com.agentrent.agent.service.AgentService;
import com.agentrent.common.BusinessException;
import com.agentrent.common.SecretCryptoUtil;
import com.agentrent.custom.entity.CustomOrder;
import com.agentrent.custom.mapper.CustomOrderMapper;
import com.agentrent.rental.entity.AgentRental;
import com.agentrent.rental.mapper.AgentRentalMapper;
import com.agentrent.user.mapper.SysUserMapper;
import com.agentrent.wallet.mapper.WalletTransactionMapper;
import com.agentrent.wallet.service.WalletService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 平台治理、审核、纠纷仲裁与运营看板服务
 */
@Service
@RequiredArgsConstructor
public class AdminService {

    private final SysUserMapper sysUserMapper;
    private final AgentInfoMapper agentInfoMapper;
    private final AgentRentalMapper agentRentalMapper;
    private final CustomOrderMapper customOrderMapper;
    private final WalletTransactionMapper walletTransactionMapper;
    private final WalletService walletService;
    private final AgentService agentService;
    private final PlatformConfigService platformConfigService;
    private final SecretCryptoUtil secretCryptoUtil;

    public DashboardVo getDashboard() {
        DashboardVo vo = new DashboardVo();
        vo.setUserCount(sysUserMapper.selectCount(null));
        vo.setPublishedAgentCount(agentInfoMapper.selectCount(
                new LambdaQueryWrapper<AgentInfo>()
                        .eq(AgentInfo::getVisibility, "PUBLIC")
                        .eq(AgentInfo::getStatus, "PUBLISHED")));
        vo.setPendingAgentCount(agentInfoMapper.selectCount(
                new LambdaQueryWrapper<AgentInfo>()
                        .eq(AgentInfo::getVisibility, "PUBLIC")
                        .eq(AgentInfo::getStatus, "PENDING_REVIEW")));
        vo.setTotalRentalCount(agentRentalMapper.selectCount(new LambdaQueryWrapper<AgentRental>()));
        vo.setTotalCustomOrderCount(customOrderMapper.selectCount(null));
        vo.setDisputedOrderCount(customOrderMapper.selectCount(
                new LambdaQueryWrapper<CustomOrder>().eq(CustomOrder::getStatus, "DISPUTED")));
        BigDecimal feeSum = walletTransactionMapper.sumPlatformFee();
        vo.setTotalPlatformFee(feeSum != null ? feeSum : BigDecimal.ZERO);
        return vo;
    }

    public List<AgentInfo> listPendingAgents() {
        List<AgentInfo> list = agentInfoMapper.selectList(new LambdaQueryWrapper<AgentInfo>()
                .eq(AgentInfo::getVisibility, "PUBLIC")
                .eq(AgentInfo::getStatus, "PENDING_REVIEW")
                .orderByAsc(AgentInfo::getId));
        list.forEach(a -> a.setExternalApiKey(secretCryptoUtil.mask(a.getExternalApiKey())));
        return list;
    }

    @Transactional(rollbackFor = Exception.class)
    public AgentInfo auditAgent(Long agentId, AdminRequests.AuditAgent req) {
        AgentInfo agent = agentInfoMapper.selectById(agentId);
        if (agent == null) {
            throw new BusinessException(404, "智能体不存在");
        }
        String status = req.status().toUpperCase();
        if (!"PUBLISHED".equals(status) && !"REJECTED".equals(status)) {
            throw new BusinessException("审核状态仅支持 PUBLISHED 或 REJECTED");
        }
        agent.setStatus(status);
        agent.setAuditRemark(req.auditRemark() != null ? req.auditRemark().trim() : "");
        agentInfoMapper.updateById(agent);
        return agent;
    }

    public List<CustomOrder> listDisputedOrders() {
        return customOrderMapper.selectList(new LambdaQueryWrapper<CustomOrder>()
                .eq(CustomOrder::getStatus, "DISPUTED")
                .orderByAsc(CustomOrder::getUpdatedAt));
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomOrder arbitrateOrder(Long orderId, AdminRequests.Arbitrate req) {
        CustomOrder order = customOrderMapper.selectById(orderId);
        if (order == null || !"DISPUTED".equals(order.getStatus())) {
            throw new BusinessException("仅纠纷中的定制订单支持平台仲裁");
        }
        String decision = req.decision().toUpperCase();
        if ("REFUND_BUYER".equals(decision)) {
            walletService.refundEscrowToBuyer(order.getBuyerId(), order.getEscrowAmount(), order.getId(),
                    "平台仲裁退回买家托管资金：" + order.getTitle());
            order.setStatus("REFUNDED");
        } else if ("RELEASE_SELLER".equals(decision)) {
            BigDecimal fee = walletService.releaseEscrowToSeller(
                    order.getBuyerId(), order.getSellerId(), order.getEscrowAmount(), order.getId(),
                    "平台仲裁放款给开发者：" + order.getTitle());
            order.setPlatformFee(fee);
            if (order.getDeliveredAgentId() != null && Integer.valueOf(1).equals(order.getTransferOwnership())) {
                agentService.transferOwnership(order.getDeliveredAgentId(), order.getBuyerId());
            }
            order.setStatus("COMPLETED");
        } else {
            throw new BusinessException("裁决类型仅支持 REFUND_BUYER 或 RELEASE_SELLER");
        }
        order.setArbitrationResult(req.arbitrationResult() != null ? req.arbitrationResult().trim() : decision);
        customOrderMapper.updateById(order);
        return order;
    }

    public Map<String, String> getConfigs() {
        return platformConfigService.getAllMaskedMap();
    }

    public Map<String, String> updateConfigs(Map<String, String> updates) {
        platformConfigService.updateConfigs(updates);
        return platformConfigService.getAllMaskedMap();
    }
}
