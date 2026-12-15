package com.agentrent.runtime.service;

import com.agentrent.agent.entity.AgentInfo;
import com.agentrent.rental.entity.AgentRental;
import com.agentrent.rental.mapper.AgentRentalMapper;
import com.agentrent.runtime.entity.ChatMessage;
import com.agentrent.runtime.mapper.ChatMessageMapper;
import com.agentrent.wallet.service.WalletService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 运行时计费校验、原子扣额与失败退费补偿服务
 */
@Service
@RequiredArgsConstructor
public class RuntimeBillingService {

    private final AgentRentalMapper rentalMapper;
    private final ChatMessageMapper messageMapper;
    private final WalletService walletService;

    @Transactional(rollbackFor = Exception.class)
    public BillingOutcome resolveAndCharge(Long userId, AgentInfo agent, boolean isSandbox) {
        if (userId.equals(agent.getOwnerUserId()) || userId.equals(agent.getSellerId())) {
            return new BillingOutcome("OWNER_FREE", BigDecimal.ZERO, BigDecimal.ZERO, null);
        }
        if (isSandbox || "PRIVATE".equals(agent.getVisibility())) {
            return new BillingOutcome("SANDBOX", BigDecimal.ZERO, BigDecimal.ZERO, null);
        }

        List<AgentRental> rentals = rentalMapper.selectList(new LambdaQueryWrapper<AgentRental>()
                .eq(AgentRental::getBuyerId, userId)
                .eq(AgentRental::getAgentId, agent.getId())
                .eq(AgentRental::getStatus, "ACTIVE")
                .orderByDesc(AgentRental::getId));
        for (AgentRental rental : rentals) {
            if (!"WEEKLY".equals(rental.getPlanType()) && !"MONTHLY".equals(rental.getPlanType())) {
                continue;
            }
            if (rental.getExpireAt() != null && rental.getExpireAt().isBefore(LocalDateTime.now())) {
                rental.setStatus("EXPIRED");
                rentalMapper.updateById(rental);
                continue;
            }
            if (rentalMapper.decrementQuotaIfAvailable(rental.getId()) > 0) {
                return new BillingOutcome("SUBSCRIPTION", BigDecimal.ZERO, BigDecimal.ZERO, rental.getId());
            }
        }

        int freeTrials = agent.getFreeTrialCount() != null ? agent.getFreeTrialCount() : 0;
        long usedTrials = messageMapper.selectCount(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getUserId, userId)
                .eq(ChatMessage::getAgentId, agent.getId())
                .eq(ChatMessage::getRole, "assistant")
                .eq(ChatMessage::getBillingMode, "TRIAL"));
        if (usedTrials < freeTrials) {
            return new BillingOutcome("TRIAL", BigDecimal.ZERO, BigDecimal.ZERO, null);
        }

        BigDecimal perCall = agent.getPricePerCall() != null ? agent.getPricePerCall() : BigDecimal.ZERO;
        BigDecimal platformFee = BigDecimal.ZERO;
        if (perCall.compareTo(BigDecimal.ZERO) > 0) {
            platformFee = walletService.payAndSplit(userId, agent.getSellerId(), perCall,
                    "CALL_PAY", "CALL_INCOME", agent.getId(), "按次调用智能体：" + agent.getName());
        }
        return new BillingOutcome("PAY_PER_CALL", perCall, platformFee, null);
    }

    @Transactional(rollbackFor = Exception.class)
    public void compensateFailure(Long userId, AgentInfo agent, BillingOutcome billing) {
        if (billing == null) {
            return;
        }
        if ("SUBSCRIPTION".equals(billing.mode()) && billing.rentalId() != null) {
            rentalMapper.incrementQuota(billing.rentalId());
            return;
        }
        if ("PAY_PER_CALL".equals(billing.mode())
                && billing.costPoints() != null
                && billing.costPoints().compareTo(BigDecimal.ZERO) > 0) {
            walletService.refundPayAndSplit(userId, agent.getSellerId(), billing.costPoints(),
                    billing.platformFee(), agent.getId(), "调用失败自动退费：" + agent.getName());
        }
    }

    public record BillingOutcome(String mode, BigDecimal costPoints, BigDecimal platformFee, Long rentalId) {
    }
}
