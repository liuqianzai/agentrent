package com.agentrent.agent.service;

import com.agentrent.agent.dto.AgentSaveDto;
import com.agentrent.agent.dto.AgentToolSaveDto;
import com.agentrent.agent.entity.AgentInfo;
import com.agentrent.agent.entity.AgentKnowledgeDoc;
import com.agentrent.agent.entity.AgentTool;
import com.agentrent.agent.mapper.AgentInfoMapper;
import com.agentrent.agent.mapper.AgentKnowledgeDocMapper;
import com.agentrent.agent.mapper.AgentToolMapper;
import com.agentrent.agent.vo.AgentDetailVo;
import com.agentrent.agent.vo.AgentMarketVo;
import com.agentrent.agent.vo.SellerAnalyticsVo;
import com.agentrent.common.BusinessException;
import com.agentrent.common.PageResult;
import com.agentrent.common.SecretCryptoUtil;
import com.agentrent.common.UrlSafetyValidator;
import com.agentrent.rental.entity.AgentRental;
import com.agentrent.rental.mapper.AgentRentalMapper;
import com.agentrent.runtime.entity.ChatMessage;
import com.agentrent.runtime.mapper.ChatMessageMapper;
import com.agentrent.user.entity.SysUser;
import com.agentrent.user.mapper.SysUserMapper;
import com.agentrent.wallet.entity.WalletAccount;
import com.agentrent.wallet.mapper.WalletAccountMapper;
import com.agentrent.wallet.mapper.WalletTransactionMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 智能体商品与私有资产服务
 */
@Service
@RequiredArgsConstructor
public class AgentService {

    private final AgentInfoMapper agentInfoMapper;
    private final SysUserMapper sysUserMapper;
    private final AgentRentalMapper agentRentalMapper;
    private final AgentKnowledgeDocMapper knowledgeDocMapper;
    private final AgentToolMapper agentToolMapper;
    private final ChatMessageMapper chatMessageMapper;
    private final WalletAccountMapper walletAccountMapper;
    private final WalletTransactionMapper walletTransactionMapper;
    private final SecretCryptoUtil secretCryptoUtil;
    private final UrlSafetyValidator urlSafetyValidator;

    public PageResult<AgentMarketVo> listMarketAgents(String keyword, String category, String runtimeType,
                                                      String sortBy, long pageNum, long pageSize) {
        LambdaQueryWrapper<AgentInfo> wrapper = new LambdaQueryWrapper<AgentInfo>()
                .eq(AgentInfo::getVisibility, "PUBLIC")
                .eq(AgentInfo::getStatus, "PUBLISHED");
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(AgentInfo::getName, kw)
                    .or().like(AgentInfo::getSummary, kw)
                    .or().like(AgentInfo::getTags, kw));
        }
        if (StringUtils.hasText(category)) {
            wrapper.eq(AgentInfo::getCategory, category.trim());
        }
        if (StringUtils.hasText(runtimeType)) {
            wrapper.eq(AgentInfo::getRuntimeType, runtimeType.trim());
        }
        if ("newest".equalsIgnoreCase(sortBy)) {
            wrapper.orderByDesc(AgentInfo::getId);
        } else if ("rating".equalsIgnoreCase(sortBy)) {
            wrapper.orderByDesc(AgentInfo::getRatingAvg, AgentInfo::getCallCount);
        } else {
            wrapper.orderByDesc(AgentInfo::getCallCount, AgentInfo::getRentalCount);
        }

        Page<AgentInfo> page = agentInfoMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<AgentMarketVo> records = toMarketVos(page.getRecords());
        return new PageResult<>(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    public List<AgentMarketVo> toMarketVos(List<AgentInfo> agents) {
        if (agents.isEmpty()) {
            return List.of();
        }
        Set<Long> sellerIds = agents.stream().map(AgentInfo::getSellerId).collect(Collectors.toSet());
        Map<Long, SysUser> sellerMap = sysUserMapper.selectBatchIds(sellerIds).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));

        return agents.stream().map(agent -> {
            AgentMarketVo vo = new AgentMarketVo();
            vo.setId(agent.getId());
            vo.setSellerId(agent.getSellerId());
            vo.setName(agent.getName());
            vo.setSummary(agent.getSummary());
            vo.setCategory(agent.getCategory());
            vo.setTags(agent.getTags());
            vo.setCoverUrl(agent.getCoverUrl());
            vo.setRuntimeType(agent.getRuntimeType());
            vo.setFreeTrialCount(agent.getFreeTrialCount());
            vo.setPricePerCall(agent.getPricePerCall());
            vo.setPriceWeekly(agent.getPriceWeekly());
            vo.setPriceMonthly(agent.getPriceMonthly());
            vo.setWeeklyQuota(agent.getWeeklyQuota());
            vo.setMonthlyQuota(agent.getMonthlyQuota());
            vo.setCallCount(agent.getCallCount());
            vo.setRentalCount(agent.getRentalCount());
            vo.setRatingAvg(agent.getRatingAvg());
            vo.setRatingCount(agent.getRatingCount());
            vo.setCreatedAt(agent.getCreatedAt());
            SysUser seller = sellerMap.get(agent.getSellerId());
            if (seller != null) {
                vo.setSellerNickname(seller.getNickname());
                vo.setSellerAvatarUrl(seller.getAvatarUrl());
            }
            return vo;
        }).toList();
    }

    public AgentDetailVo getPublicDetail(Long agentId, Long currentUserId) {
        AgentInfo agent = agentInfoMapper.selectById(agentId);
        if (agent == null) {
            throw new BusinessException(404, "智能体不存在");
        }
        boolean isPrivileged = currentUserId != null
                && (currentUserId.equals(agent.getSellerId()) || currentUserId.equals(agent.getOwnerUserId()));
        if (!"PUBLIC".equals(agent.getVisibility()) && !isPrivileged) {
            throw new BusinessException(403, "该私有定制智能体暂未公开");
        }
        if (!"PUBLISHED".equals(agent.getStatus()) && !isPrivileged && "PUBLIC".equals(agent.getVisibility())) {
            throw new BusinessException(404, "智能体尚未上架");
        }

        SysUser seller = sysUserMapper.selectById(agent.getSellerId());
        Long docCount = knowledgeDocMapper.selectCount(
                new LambdaQueryWrapper<AgentKnowledgeDoc>().eq(AgentKnowledgeDoc::getAgentId, agentId));

        AgentDetailVo vo = new AgentDetailVo();
        vo.setId(agent.getId());
        vo.setSellerId(agent.getSellerId());
        vo.setOwnerUserId(agent.getOwnerUserId());
        vo.setName(agent.getName());
        vo.setSummary(agent.getSummary());
        vo.setDescription(agent.getDescription());
        vo.setCategory(agent.getCategory());
        vo.setTags(agent.getTags());
        vo.setCoverUrl(agent.getCoverUrl());
        vo.setRuntimeType(agent.getRuntimeType());
        vo.setVisibility(agent.getVisibility());
        vo.setStatus(agent.getStatus());
        vo.setWelcomeMessage(agent.getWelcomeMessage());
        vo.setFreeTrialCount(agent.getFreeTrialCount());
        vo.setPricePerCall(agent.getPricePerCall());
        vo.setPriceWeekly(agent.getPriceWeekly());
        vo.setPriceMonthly(agent.getPriceMonthly());
        vo.setWeeklyQuota(agent.getWeeklyQuota());
        vo.setMonthlyQuota(agent.getMonthlyQuota());
        vo.setCallCount(agent.getCallCount());
        vo.setRentalCount(agent.getRentalCount());
        vo.setRatingAvg(agent.getRatingAvg());
        vo.setRatingCount(agent.getRatingCount());
        vo.setCreatedAt(agent.getCreatedAt());
        vo.setKnowledgeDocCount(docCount);

        if (seller != null) {
            vo.setSellerNickname(seller.getNickname());
            vo.setSellerAvatarUrl(seller.getAvatarUrl());
            vo.setSellerBio(seller.getBio());
        }

        int freeTrials = agent.getFreeTrialCount() != null ? agent.getFreeTrialCount() : 0;
        if (currentUserId != null) {
            long usedTrials = chatMessageMapper.selectCount(new LambdaQueryWrapper<ChatMessage>()
                    .eq(ChatMessage::getUserId, currentUserId)
                    .eq(ChatMessage::getAgentId, agentId)
                    .eq(ChatMessage::getRole, "assistant")
                    .eq(ChatMessage::getBillingMode, "TRIAL"));
            vo.setRemainingFreeTrials((int) Math.max(0, freeTrials - usedTrials));

            AgentRental activeRental = agentRentalMapper.selectOne(new LambdaQueryWrapper<AgentRental>()
                    .eq(AgentRental::getBuyerId, currentUserId)
                    .eq(AgentRental::getAgentId, agentId)
                    .eq(AgentRental::getStatus, "ACTIVE")
                    .orderByDesc(AgentRental::getId)
                    .last("LIMIT 1"));
            boolean activeValid = activeRental != null && (activeRental.getExpireAt() == null
                    || activeRental.getExpireAt().isAfter(LocalDateTime.now()));
            vo.setHasActiveRental(activeValid);
            if (activeValid) {
                vo.setActivePlanType(activeRental.getPlanType());
                vo.setActiveRemainingQuota(activeRental.getRemainingQuota());
                vo.setActiveExpireAt(activeRental.getExpireAt());
            }
        } else {
            vo.setRemainingFreeTrials(freeTrials);
            vo.setHasActiveRental(false);
        }
        return vo;
    }

    public List<AgentInfo> listSellerAgents(Long sellerId) {
        List<AgentInfo> list = agentInfoMapper.selectList(new LambdaQueryWrapper<AgentInfo>()
                .and(w -> w.eq(AgentInfo::getSellerId, sellerId).or().eq(AgentInfo::getOwnerUserId, sellerId))
                .orderByDesc(AgentInfo::getUpdatedAt));
        list.forEach(this::maskSecrets);
        return list;
    }

    public AgentInfo getSellerAgentDetail(Long agentId, Long sellerId) {
        AgentInfo agent = loadOwnedAgent(agentId, sellerId);
        maskSecrets(agent);
        return agent;
    }

    @Transactional(rollbackFor = Exception.class)
    public AgentInfo createAgent(Long sellerId, AgentSaveDto dto) {
        AgentInfo agent = new AgentInfo();
        agent.setSellerId(sellerId);
        agent.setOwnerUserId(sellerId);
        agent.setVisibility("PUBLIC");
        agent.setStatus("PENDING_REVIEW");
        agent.setCallCount(0L);
        agent.setRentalCount(0);
        agent.setRatingAvg(new BigDecimal("5.00"));
        agent.setRatingCount(0);
        applySaveFields(agent, dto);
        agentInfoMapper.insert(agent);
        maskSecrets(agent);
        return agent;
    }

    @Transactional(rollbackFor = Exception.class)
    public AgentInfo updateAgent(Long agentId, Long sellerId, AgentSaveDto dto) {
        AgentInfo agent = loadOwnedAgent(agentId, sellerId);
        applySaveFields(agent, dto);
        if ("PUBLIC".equals(agent.getVisibility()) && "REJECTED".equals(agent.getStatus())) {
            agent.setStatus("PENDING_REVIEW");
        }
        agentInfoMapper.updateById(agent);
        maskSecrets(agent);
        return agent;
    }

    @Transactional(rollbackFor = Exception.class)
    public AgentInfo updateStatus(Long agentId, Long sellerId, String targetStatus) {
        AgentInfo agent = loadOwnedAgent(agentId, sellerId);
        if (!"OFFLINE".equals(targetStatus) && !"PENDING_REVIEW".equals(targetStatus)) {
            throw new BusinessException("卖家仅支持下架(OFFLINE)或提交审核(PENDING_REVIEW)");
        }
        agent.setStatus(targetStatus);
        agentInfoMapper.updateById(agent);
        maskSecrets(agent);
        return agent;
    }

    @Transactional(rollbackFor = Exception.class)
    public AgentInfo createPrivateAgentForOrder(Long sellerId, String name, String summary, String runtimeType,
                                                String systemPrompt, String welcomeMessage, String modelName,
                                                String externalApiUrl, String externalApiKey) {
        if (StringUtils.hasText(externalApiUrl)) {
            urlSafetyValidator.validateExternalUrl(externalApiUrl);
        }
        AgentInfo agent = new AgentInfo();
        agent.setSellerId(sellerId);
        agent.setOwnerUserId(sellerId);
        agent.setName(name);
        agent.setSummary(summary);
        agent.setDescription("定制专属私有智能体");
        agent.setCategory("定制专属");
        agent.setTags("私有定制");
        agent.setRuntimeType(StringUtils.hasText(runtimeType) ? runtimeType : "HOSTED");
        agent.setVisibility("PRIVATE");
        agent.setStatus("PRIVATE_ACTIVE");
        agent.setSystemPrompt(systemPrompt);
        agent.setWelcomeMessage(StringUtils.hasText(welcomeMessage) ? welcomeMessage : "你好，我是为你量身定制的专属智能体。");
        agent.setModelName(StringUtils.hasText(modelName) ? modelName : "gpt-4o-mini");
        agent.setTemperature(new BigDecimal("0.70"));
        agent.setMaxTokens(2048);
        agent.setExternalApiUrl(externalApiUrl != null ? externalApiUrl.trim() : "");
        agent.setExternalApiKey(secretCryptoUtil.encrypt(externalApiKey));
        agent.setExternalProtocol("OPENAI_COMPATIBLE");
        agent.setFreeTrialCount(0);
        agent.setPricePerCall(BigDecimal.ZERO);
        agent.setPriceWeekly(BigDecimal.ZERO);
        agent.setPriceMonthly(BigDecimal.ZERO);
        agent.setWeeklyQuota(0);
        agent.setMonthlyQuota(0);
        agent.setCallCount(0L);
        agent.setRentalCount(0);
        agent.setRatingAvg(new BigDecimal("5.00"));
        agent.setRatingCount(0);
        agentInfoMapper.insert(agent);
        return agent;
    }

    @Transactional(rollbackFor = Exception.class)
    public void transferOwnership(Long agentId, Long buyerId) {
        AgentInfo agent = agentInfoMapper.selectById(agentId);
        if (agent != null) {
            agent.setOwnerUserId(buyerId);
            agentInfoMapper.updateById(agent);
        }
    }

    public List<AgentTool> listAgentTools(Long agentId, Long sellerId) {
        loadOwnedAgent(agentId, sellerId);
        List<AgentTool> tools = agentToolMapper.selectList(new LambdaQueryWrapper<AgentTool>()
                .eq(AgentTool::getAgentId, agentId)
                .orderByAsc(AgentTool::getId));
        tools.forEach(t -> t.setAuthHeader(secretCryptoUtil.mask(t.getAuthHeader())));
        return tools;
    }

    @Transactional(rollbackFor = Exception.class)
    public AgentTool createAgentTool(Long agentId, Long sellerId, AgentToolSaveDto dto) {
        loadOwnedAgent(agentId, sellerId);
        urlSafetyValidator.validateExternalUrl(dto.getEndpointUrl());

        AgentTool tool = new AgentTool();
        tool.setAgentId(agentId);
        tool.setName(dto.getName().trim());
        tool.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : "");
        tool.setEndpointUrl(dto.getEndpointUrl().trim());
        tool.setHttpMethod("GET".equalsIgnoreCase(dto.getHttpMethod()) ? "GET" : "POST");
        tool.setAuthHeader(secretCryptoUtil.encrypt(dto.getAuthHeader()));
        tool.setTriggerKeywords(dto.getTriggerKeywords() != null ? dto.getTriggerKeywords().trim() : "");
        tool.setEnabled(dto.getEnabled() != null && dto.getEnabled() == 0 ? 0 : 1);
        agentToolMapper.insert(tool);
        tool.setAuthHeader(secretCryptoUtil.mask(tool.getAuthHeader()));
        return tool;
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteAgentTool(Long toolId, Long sellerId) {
        AgentTool tool = agentToolMapper.selectById(toolId);
        if (tool == null) {
            throw new BusinessException(404, "工具不存在");
        }
        loadOwnedAgent(tool.getAgentId(), sellerId);
        agentToolMapper.deleteById(toolId);
    }

    public SellerAnalyticsVo getSellerAnalytics(Long sellerId) {
        List<AgentInfo> agents = agentInfoMapper.selectList(
                new LambdaQueryWrapper<AgentInfo>().eq(AgentInfo::getSellerId, sellerId));
        int publishedCount = 0;
        long totalCalls = 0L;
        int totalRentals = 0;
        for (AgentInfo agent : agents) {
            if ("PUBLIC".equals(agent.getVisibility()) && "PUBLISHED".equals(agent.getStatus())) {
                publishedCount++;
            }
            totalCalls += agent.getCallCount() != null ? agent.getCallCount() : 0L;
            totalRentals += agent.getRentalCount() != null ? agent.getRentalCount() : 0;
        }

        WalletAccount wallet = walletAccountMapper.selectOne(
                new LambdaQueryWrapper<WalletAccount>().eq(WalletAccount::getUserId, sellerId));
        BigDecimal totalEarned = wallet != null && wallet.getTotalEarned() != null ? wallet.getTotalEarned() : BigDecimal.ZERO;

        LocalDate today = LocalDate.now();
        LocalDate startDate = today.minusDays(6);
        LocalDateTime startTime = startDate.atStartOfDay();

        Map<String, BigDecimal> incomeMap = new HashMap<>();
        for (Map<String, Object> row : walletTransactionMapper.sumSellerDailyIncome(sellerId, startTime)) {
            String day = readStr(row, "statDate");
            BigDecimal amount = readDecimal(row, "totalAmount");
            if (day != null) {
                incomeMap.put(day, amount);
            }
        }
        Map<String, Long> callMap = new HashMap<>();
        for (Map<String, Object> row : chatMessageMapper.countSellerDailyCalls(sellerId, startTime)) {
            String day = readStr(row, "statDate");
            Long calls = readLong(row, "totalCalls");
            if (day != null) {
                callMap.put(day, calls);
            }
        }

        List<SellerAnalyticsVo.DailyMetric> dailyStats = new ArrayList<>();
        BigDecimal last7Income = BigDecimal.ZERO;
        long last7Calls = 0L;
        for (int i = 0; i < 7; i++) {
            String dateStr = startDate.plusDays(i).toString();
            BigDecimal inc = incomeMap.getOrDefault(dateStr, BigDecimal.ZERO);
            Long calls = callMap.getOrDefault(dateStr, 0L);
            last7Income = last7Income.add(inc);
            last7Calls += calls;
            dailyStats.add(new SellerAnalyticsVo.DailyMetric(dateStr, inc, calls));
        }

        List<SellerAnalyticsVo.TopAgentItem> topAgents = agents.stream()
                .sorted(Comparator.comparingLong((AgentInfo a) -> a.getCallCount() != null ? a.getCallCount() : 0L).reversed())
                .limit(5)
                .map(a -> new SellerAnalyticsVo.TopAgentItem(
                        a.getId(), a.getName(), a.getCallCount(), a.getRentalCount(), a.getRatingAvg()))
                .toList();

        SellerAnalyticsVo vo = new SellerAnalyticsVo();
        vo.setTotalAgents(agents.size());
        vo.setPublishedAgents(publishedCount);
        vo.setTotalCalls(totalCalls);
        vo.setTotalRentals(totalRentals);
        vo.setTotalEarned(totalEarned);
        vo.setLast7DaysIncome(last7Income);
        vo.setLast7DaysCalls(last7Calls);
        vo.setDailyStats(dailyStats);
        vo.setTopAgents(topAgents);
        return vo;
    }

    private String readStr(Map<String, Object> row, String key) {
        Object val = row.get(key);
        if (val == null) {
            val = row.get(key.toLowerCase(Locale.ROOT));
        }
        return val != null ? String.valueOf(val) : null;
    }

    private BigDecimal readDecimal(Map<String, Object> row, String key) {
        Object val = row.get(key);
        if (val == null) {
            val = row.get(key.toLowerCase(Locale.ROOT));
        }
        if (val == null) {
            return BigDecimal.ZERO;
        }
        return val instanceof BigDecimal bd ? bd : new BigDecimal(String.valueOf(val));
    }

    private Long readLong(Map<String, Object> row, String key) {
        Object val = row.get(key);
        if (val == null) {
            val = row.get(key.toLowerCase(Locale.ROOT));
        }
        if (val == null) {
            return 0L;
        }
        return val instanceof Number num ? num.longValue() : Long.parseLong(String.valueOf(val));
    }

    private AgentInfo loadOwnedAgent(Long agentId, Long sellerId) {
        AgentInfo agent = agentInfoMapper.selectById(agentId);
        if (agent == null) {
            throw new BusinessException(404, "智能体不存在");
        }
        if (!agent.getSellerId().equals(sellerId) && !agent.getOwnerUserId().equals(sellerId)) {
            throw new BusinessException(403, "无权查看该智能体底层配置");
        }
        return agent;
    }

    private void maskSecrets(AgentInfo agent) {
        agent.setExternalApiKey(secretCryptoUtil.mask(agent.getExternalApiKey()));
    }

    private void applySaveFields(AgentInfo agent, AgentSaveDto dto) {
        String apiUrl = dto.getExternalApiUrl() != null ? dto.getExternalApiUrl().trim() : "";
        if ("EXTERNAL_API".equalsIgnoreCase(dto.getRuntimeType()) || StringUtils.hasText(apiUrl)) {
            urlSafetyValidator.validateExternalUrl(apiUrl);
        }
        agent.setName(dto.getName().trim());
        agent.setSummary(dto.getSummary().trim());
        agent.setDescription(dto.getDescription() != null ? dto.getDescription() : "");
        agent.setCategory(dto.getCategory().trim());
        agent.setTags(dto.getTags() != null ? dto.getTags() : "");
        agent.setCoverUrl(dto.getCoverUrl() != null ? dto.getCoverUrl() : "");
        agent.setRuntimeType(dto.getRuntimeType());
        agent.setSystemPrompt(dto.getSystemPrompt() != null ? dto.getSystemPrompt() : "");
        agent.setWelcomeMessage(dto.getWelcomeMessage() != null ? dto.getWelcomeMessage() : "");
        agent.setModelName(StringUtils.hasText(dto.getModelName()) ? dto.getModelName() : "gpt-4o-mini");
        agent.setTemperature(dto.getTemperature() != null ? dto.getTemperature() : new BigDecimal("0.70"));
        agent.setMaxTokens(dto.getMaxTokens() != null ? dto.getMaxTokens() : 2048);
        agent.setExternalApiUrl(apiUrl);
        String incomingKey = dto.getExternalApiKey();
        if (!secretCryptoUtil.isMasked(incomingKey)) {
            agent.setExternalApiKey(secretCryptoUtil.encrypt(incomingKey));
        }
        agent.setExternalProtocol(StringUtils.hasText(dto.getExternalProtocol()) ? dto.getExternalProtocol() : "OPENAI_COMPATIBLE");
        agent.setFreeTrialCount(dto.getFreeTrialCount() != null ? dto.getFreeTrialCount() : 3);
        agent.setPricePerCall(dto.getPricePerCall() != null ? dto.getPricePerCall() : new BigDecimal("2.00"));
        agent.setPriceWeekly(dto.getPriceWeekly() != null ? dto.getPriceWeekly() : new BigDecimal("30.00"));
        agent.setPriceMonthly(dto.getPriceMonthly() != null ? dto.getPriceMonthly() : new BigDecimal("99.00"));
        agent.setWeeklyQuota(dto.getWeeklyQuota() != null ? dto.getWeeklyQuota() : 200);
        agent.setMonthlyQuota(dto.getMonthlyQuota() != null ? dto.getMonthlyQuota() : 1000);
    }
}
