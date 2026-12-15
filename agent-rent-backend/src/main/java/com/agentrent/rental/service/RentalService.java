package com.agentrent.rental.service;

import com.agentrent.agent.entity.AgentInfo;
import com.agentrent.agent.mapper.AgentInfoMapper;
import com.agentrent.common.BusinessException;
import com.agentrent.common.PageResult;
import com.agentrent.rental.dto.RentalRequests;
import com.agentrent.rental.entity.AgentApiCallLog;
import com.agentrent.rental.entity.AgentApiKey;
import com.agentrent.rental.entity.AgentRental;
import com.agentrent.rental.entity.AgentReview;
import com.agentrent.rental.mapper.AgentApiCallLogMapper;
import com.agentrent.rental.mapper.AgentApiKeyMapper;
import com.agentrent.rental.mapper.AgentRentalMapper;
import com.agentrent.rental.mapper.AgentReviewMapper;
import com.agentrent.rental.vo.ApiCallLogVo;
import com.agentrent.rental.vo.RentalItemVo;
import com.agentrent.rental.vo.ReviewVo;
import com.agentrent.user.entity.SysUser;
import com.agentrent.user.mapper.SysUserMapper;
import com.agentrent.wallet.service.WalletService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 智能体租赁订阅、API Key 签发与评价服务
 */
@Service
@RequiredArgsConstructor
public class RentalService {

    private final AgentRentalMapper rentalMapper;
    private final AgentApiKeyMapper apiKeyMapper;
    private final AgentApiCallLogMapper apiCallLogMapper;
    private final AgentReviewMapper reviewMapper;
    private final AgentInfoMapper agentInfoMapper;
    private final SysUserMapper sysUserMapper;
    private final WalletService walletService;

    @Transactional(rollbackFor = Exception.class)
    public AgentRental createRental(Long buyerId, RentalRequests.RentCreate req) {
        AgentInfo agent = agentInfoMapper.selectById(req.agentId());
        if (agent == null || !"PUBLISHED".equals(agent.getStatus()) || !"PUBLIC".equals(agent.getVisibility())) {
            throw new BusinessException(404, "该智能体当前不可租用");
        }
        String plan = req.planType().toUpperCase(Locale.ROOT);
        AgentRental rental = new AgentRental();
        rental.setAgentId(agent.getId());
        rental.setBuyerId(buyerId);
        rental.setPlanType(plan);
        rental.setStatus("ACTIVE");

        if ("PAY_PER_CALL".equals(plan)) {
            rental.setPaidAmount(BigDecimal.ZERO);
            rental.setRemainingQuota(-1);
        } else if ("WEEKLY".equals(plan)) {
            BigDecimal price = agent.getPriceWeekly() != null ? agent.getPriceWeekly() : new BigDecimal("30.00");
            walletService.payAndSplit(buyerId, agent.getSellerId(), price,
                    "RENTAL_PAY", "RENTAL_INCOME", agent.getId(), "周租智能体：" + agent.getName());
            rental.setPaidAmount(price);
            rental.setRemainingQuota(agent.getWeeklyQuota() != null ? agent.getWeeklyQuota() : 200);
            rental.setExpireAt(LocalDateTime.now().plusDays(7));
        } else if ("MONTHLY".equals(plan)) {
            BigDecimal price = agent.getPriceMonthly() != null ? agent.getPriceMonthly() : new BigDecimal("99.00");
            walletService.payAndSplit(buyerId, agent.getSellerId(), price,
                    "RENTAL_PAY", "RENTAL_INCOME", agent.getId(), "月租智能体：" + agent.getName());
            rental.setPaidAmount(price);
            rental.setRemainingQuota(agent.getMonthlyQuota() != null ? agent.getMonthlyQuota() : 1000);
            rental.setExpireAt(LocalDateTime.now().plusDays(30));
        } else {
            throw new BusinessException("不支持的租赁方案：" + plan);
        }

        rentalMapper.insert(rental);
        agent.setRentalCount((agent.getRentalCount() != null ? agent.getRentalCount() : 0) + 1);
        agentInfoMapper.updateById(agent);
        return rental;
    }

    public List<RentalItemVo> listMyRentals(Long buyerId) {
        List<AgentRental> rentals = rentalMapper.selectList(
                new LambdaQueryWrapper<AgentRental>()
                        .eq(AgentRental::getBuyerId, buyerId)
                        .orderByDesc(AgentRental::getId));
        List<AgentInfo> ownedCustom = agentInfoMapper.selectList(
                new LambdaQueryWrapper<AgentInfo>()
                        .eq(AgentInfo::getOwnerUserId, buyerId)
                        .eq(AgentInfo::getVisibility, "PRIVATE")
                        .orderByDesc(AgentInfo::getId));

        Set<Long> agentIds = rentals.stream().map(AgentRental::getAgentId).collect(Collectors.toSet());
        Map<Long, AgentInfo> agentMap = agentIds.isEmpty()
                ? Map.of()
                : agentInfoMapper.selectBatchIds(agentIds).stream().collect(Collectors.toMap(AgentInfo::getId, a -> a));

        List<RentalItemVo> result = new ArrayList<>();
        Set<Long> seenOwned = new HashSet<>();

        for (AgentInfo owned : ownedCustom) {
            seenOwned.add(owned.getId());
            RentalItemVo vo = new RentalItemVo();
            vo.setAgentId(owned.getId());
            vo.setPlanType("CUSTOM_OWNED");
            vo.setPaidAmount(BigDecimal.ZERO);
            vo.setRemainingQuota(-1);
            vo.setStatus("ACTIVE");
            vo.setCreatedAt(owned.getCreatedAt());
            fillAgentMeta(vo, owned);
            vo.setIsOwnedCustom(true);
            result.add(vo);
        }

        for (AgentRental r : rentals) {
            if (seenOwned.contains(r.getAgentId()) && "CUSTOM_OWNED".equals(r.getPlanType())) {
                continue;
            }
            RentalItemVo vo = new RentalItemVo();
            vo.setRentalId(r.getId());
            vo.setAgentId(r.getAgentId());
            vo.setPlanType(r.getPlanType());
            vo.setPaidAmount(r.getPaidAmount());
            vo.setRemainingQuota(r.getRemainingQuota());
            vo.setExpireAt(r.getExpireAt());
            vo.setStatus(r.getStatus());
            vo.setCreatedAt(r.getCreatedAt());
            AgentInfo agent = agentMap.get(r.getAgentId());
            if (agent != null) {
                fillAgentMeta(vo, agent);
            }
            vo.setIsOwnedCustom(false);
            result.add(vo);
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public AgentApiKey createApiKey(Long buyerId, RentalRequests.ApiKeyCreate req) {
        AgentInfo agent = agentInfoMapper.selectById(req.agentId());
        if (agent == null) {
            throw new BusinessException(404, "智能体不存在");
        }
        boolean isOwner = buyerId.equals(agent.getOwnerUserId()) || buyerId.equals(agent.getSellerId());
        if (!isOwner) {
            long activeCount = rentalMapper.selectCount(new LambdaQueryWrapper<AgentRental>()
                    .eq(AgentRental::getBuyerId, buyerId)
                    .eq(AgentRental::getAgentId, req.agentId())
                    .eq(AgentRental::getStatus, "ACTIVE"));
            if (activeCount == 0) {
                throw new BusinessException(403, "请先租用该智能体后再创建调用 API Key");
            }
        }
        AgentApiKey apiKey = new AgentApiKey();
        apiKey.setUserId(buyerId);
        apiKey.setAgentId(req.agentId());
        apiKey.setKeyName(req.keyName().trim());
        apiKey.setApiKey("ar-" + UUID.randomUUID().toString().replace("-", ""));
        apiKey.setTotalCalls(0L);
        apiKey.setStatus("ACTIVE");
        apiKeyMapper.insert(apiKey);
        return apiKey;
    }

    public List<AgentApiKey> listMyApiKeys(Long buyerId) {
        return apiKeyMapper.selectList(new LambdaQueryWrapper<AgentApiKey>()
                .eq(AgentApiKey::getUserId, buyerId)
                .orderByDesc(AgentApiKey::getId));
    }

    @Transactional(rollbackFor = Exception.class)
    public void revokeApiKey(Long buyerId, Long keyId) {
        AgentApiKey key = apiKeyMapper.selectById(keyId);
        if (key == null || !key.getUserId().equals(buyerId)) {
            throw new BusinessException(404, "API Key 不存在");
        }
        key.setStatus("REVOKED");
        apiKeyMapper.updateById(key);
    }

    public PageResult<ApiCallLogVo> listApiCallLogs(Long buyerId, Long apiKeyId, long pageNum, long pageSize) {
        LambdaQueryWrapper<AgentApiCallLog> wrapper = new LambdaQueryWrapper<AgentApiCallLog>()
                .eq(AgentApiCallLog::getUserId, buyerId)
                .orderByDesc(AgentApiCallLog::getId);
        if (apiKeyId != null) {
            wrapper.eq(AgentApiCallLog::getApiKeyId, apiKeyId);
        }
        Page<AgentApiCallLog> page = apiCallLogMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<AgentApiCallLog> records = page.getRecords();
        if (records.isEmpty()) {
            return new PageResult<>(List.of(), page.getTotal(), page.getCurrent(), page.getSize());
        }
        Set<Long> keyIds = records.stream().map(AgentApiCallLog::getApiKeyId).collect(Collectors.toSet());
        Set<Long> agentIds = records.stream().map(AgentApiCallLog::getAgentId).collect(Collectors.toSet());
        Map<Long, AgentApiKey> keyMap = apiKeyMapper.selectBatchIds(keyIds).stream()
                .collect(Collectors.toMap(AgentApiKey::getId, k -> k));
        Map<Long, AgentInfo> agentMap = agentInfoMapper.selectBatchIds(agentIds).stream()
                .collect(Collectors.toMap(AgentInfo::getId, a -> a));

        List<ApiCallLogVo> vos = records.stream().map(log -> {
            ApiCallLogVo vo = new ApiCallLogVo();
            vo.setId(log.getId());
            vo.setApiKeyId(log.getApiKeyId());
            vo.setAgentId(log.getAgentId());
            vo.setStreamMode(log.getStreamMode());
            vo.setBillingMode(log.getBillingMode());
            vo.setCostPoints(log.getCostPoints());
            vo.setLatencyMs(log.getLatencyMs());
            vo.setStatus(log.getStatus());
            vo.setErrorMessage(log.getErrorMessage());
            vo.setCreatedAt(log.getCreatedAt());
            AgentApiKey key = keyMap.get(log.getApiKeyId());
            if (key != null) {
                vo.setKeyName(key.getKeyName());
            }
            AgentInfo agent = agentMap.get(log.getAgentId());
            if (agent != null) {
                vo.setAgentName(agent.getName());
            }
            return vo;
        }).toList();
        return new PageResult<>(vos, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Transactional(rollbackFor = Exception.class)
    public AgentReview createReview(Long buyerId, Long agentId, RentalRequests.ReviewCreate req) {
        AgentInfo agent = agentInfoMapper.selectById(agentId);
        if (agent == null) {
            throw new BusinessException(404, "智能体不存在");
        }
        AgentReview review = new AgentReview();
        review.setAgentId(agentId);
        review.setUserId(buyerId);
        review.setRating(req.rating());
        review.setContent(req.content().trim());
        reviewMapper.insert(review);

        List<AgentReview> all = reviewMapper.selectList(
                new LambdaQueryWrapper<AgentReview>().eq(AgentReview::getAgentId, agentId));
        double avg = all.stream().mapToInt(AgentReview::getRating).average().orElse(5.0);
        agent.setRatingAvg(BigDecimal.valueOf(avg).setScale(2, RoundingMode.HALF_UP));
        agent.setRatingCount(all.size());
        agentInfoMapper.updateById(agent);
        return review;
    }

    public List<ReviewVo> listReviews(Long agentId) {
        List<AgentReview> list = reviewMapper.selectList(new LambdaQueryWrapper<AgentReview>()
                .eq(AgentReview::getAgentId, agentId)
                .orderByDesc(AgentReview::getId));
        if (list.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = list.stream().map(AgentReview::getUserId).collect(Collectors.toSet());
        Map<Long, SysUser> userMap = sysUserMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));

        return list.stream().map(item -> {
            ReviewVo vo = new ReviewVo();
            vo.setId(item.getId());
            vo.setAgentId(item.getAgentId());
            vo.setUserId(item.getUserId());
            vo.setRating(item.getRating());
            vo.setContent(item.getContent());
            vo.setCreatedAt(item.getCreatedAt());
            SysUser user = userMap.get(item.getUserId());
            if (user != null) {
                vo.setUserNickname(user.getNickname());
                vo.setUserAvatarUrl(user.getAvatarUrl());
            }
            return vo;
        }).toList();
    }

    private void fillAgentMeta(RentalItemVo vo, AgentInfo agent) {
        vo.setAgentName(agent.getName());
        vo.setAgentSummary(agent.getSummary());
        vo.setAgentCategory(agent.getCategory());
        vo.setRuntimeType(agent.getRuntimeType());
        vo.setVisibility(agent.getVisibility());
        vo.setPricePerCall(agent.getPricePerCall());
    }
}
