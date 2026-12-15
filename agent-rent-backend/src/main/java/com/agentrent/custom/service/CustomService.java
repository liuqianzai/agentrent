package com.agentrent.custom.service;

import com.agentrent.agent.entity.AgentInfo;
import com.agentrent.agent.mapper.AgentInfoMapper;
import com.agentrent.agent.service.AgentService;
import com.agentrent.common.BusinessException;
import com.agentrent.common.PageResult;
import com.agentrent.custom.dto.CustomRequests;
import com.agentrent.custom.entity.CustomBid;
import com.agentrent.custom.entity.CustomDemand;
import com.agentrent.custom.entity.CustomOrder;
import com.agentrent.custom.entity.CustomOrderMessage;
import com.agentrent.custom.mapper.CustomBidMapper;
import com.agentrent.custom.mapper.CustomDemandMapper;
import com.agentrent.custom.mapper.CustomOrderMapper;
import com.agentrent.custom.mapper.CustomOrderMessageMapper;
import com.agentrent.custom.vo.CustomOrderVo;
import com.agentrent.custom.vo.DemandDetailVo;
import com.agentrent.custom.vo.OrderMessageVo;
import com.agentrent.rental.entity.AgentRental;
import com.agentrent.rental.mapper.AgentRentalMapper;
import com.agentrent.user.entity.SysUser;
import com.agentrent.user.mapper.SysUserMapper;
import com.agentrent.wallet.service.WalletService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 定制需求大厅、定向委托、担保验收与站内沟通服务
 */
@Service
@RequiredArgsConstructor
public class CustomService {

    private final CustomDemandMapper demandMapper;
    private final CustomBidMapper bidMapper;
    private final CustomOrderMapper orderMapper;
    private final CustomOrderMessageMapper messageMapper;
    private final SysUserMapper sysUserMapper;
    private final AgentInfoMapper agentInfoMapper;
    private final AgentRentalMapper rentalMapper;
    private final AgentService agentService;
    private final WalletService walletService;

    public PageResult<DemandDetailVo> listDemands(String category, String status, long pageNum, long pageSize) {
        LambdaQueryWrapper<CustomDemand> wrapper = new LambdaQueryWrapper<CustomDemand>()
                .orderByDesc(CustomDemand::getId);
        if (StringUtils.hasText(category)) {
            wrapper.eq(CustomDemand::getCategory, category.trim());
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(CustomDemand::getStatus, status.trim());
        }
        Page<CustomDemand> page = demandMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<CustomDemand> records = page.getRecords();
        if (records.isEmpty()) {
            return new PageResult<>(List.of(), page.getTotal(), page.getCurrent(), page.getSize());
        }
        Set<Long> buyerIds = records.stream().map(CustomDemand::getBuyerId).collect(Collectors.toSet());
        Map<Long, SysUser> userMap = sysUserMapper.selectBatchIds(buyerIds).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));

        List<DemandDetailVo> vos = records.stream().map(d -> toDemandVo(d, userMap.get(d.getBuyerId()), List.of())).toList();
        return new PageResult<>(vos, page.getTotal(), page.getCurrent(), page.getSize());
    }

    public DemandDetailVo getDemandDetail(Long demandId, Long currentUserId) {
        CustomDemand demand = demandMapper.selectById(demandId);
        if (demand == null) {
            throw new BusinessException(404, "定制需求不存在");
        }
        SysUser buyer = sysUserMapper.selectById(demand.getBuyerId());
        List<CustomBid> rawBids = bidMapper.selectList(
                new LambdaQueryWrapper<CustomBid>().eq(CustomBid::getDemandId, demandId).orderByDesc(CustomBid::getId));

        boolean isBuyer = currentUserId != null && currentUserId.equals(demand.getBuyerId());
        List<CustomBid> visibleBids = rawBids.stream()
                .filter(b -> isBuyer || (currentUserId != null && currentUserId.equals(b.getSellerId())))
                .toList();

        Set<Long> sellerIds = visibleBids.stream().map(CustomBid::getSellerId).collect(Collectors.toSet());
        Map<Long, SysUser> sellerMap = sellerIds.isEmpty()
                ? Map.of()
                : sysUserMapper.selectBatchIds(sellerIds).stream().collect(Collectors.toMap(SysUser::getId, u -> u));

        List<DemandDetailVo.BidItem> bidItems = visibleBids.stream().map(b -> {
            DemandDetailVo.BidItem item = new DemandDetailVo.BidItem();
            item.setId(b.getId());
            item.setDemandId(b.getDemandId());
            item.setSellerId(b.getSellerId());
            item.setQuotePrice(b.getQuotePrice());
            item.setDeliveryDays(b.getDeliveryDays());
            item.setProposal(b.getProposal());
            item.setStatus(b.getStatus());
            item.setCreatedAt(b.getCreatedAt());
            SysUser seller = sellerMap.get(b.getSellerId());
            if (seller != null) {
                item.setSellerNickname(seller.getNickname());
                item.setSellerAvatarUrl(seller.getAvatarUrl());
                item.setSellerSkills(seller.getSkills());
            }
            return item;
        }).toList();

        return toDemandVo(demand, buyer, bidItems);
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomDemand createDemand(Long buyerId, CustomRequests.DemandCreate req) {
        if (req.budgetMax().compareTo(req.budgetMin()) < 0) {
            throw new BusinessException("最高预算不能低于最低预算");
        }
        CustomDemand demand = new CustomDemand();
        demand.setBuyerId(buyerId);
        demand.setTitle(req.title().trim());
        demand.setDescription(req.description().trim());
        demand.setCategory(req.category().trim());
        demand.setBudgetMin(req.budgetMin());
        demand.setBudgetMax(req.budgetMax());
        demand.setDeliveryDays(req.deliveryDays());
        demand.setStatus("OPEN");
        demand.setBidCount(0);
        demandMapper.insert(demand);
        return demand;
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomBid submitBid(Long sellerId, Long demandId, CustomRequests.BidCreate req) {
        CustomDemand demand = demandMapper.selectById(demandId);
        if (demand == null || !"OPEN".equals(demand.getStatus())) {
            throw new BusinessException("该需求单当前不可投标");
        }
        if (demand.getBuyerId().equals(sellerId)) {
            throw new BusinessException("不能对自己的需求进行投标");
        }
        Long dup = bidMapper.selectCount(new LambdaQueryWrapper<CustomBid>()
                .eq(CustomBid::getDemandId, demandId)
                .eq(CustomBid::getSellerId, sellerId));
        if (dup > 0) {
            throw new BusinessException("你已对该需求提交过报价方案");
        }
        CustomBid bid = new CustomBid();
        bid.setDemandId(demandId);
        bid.setSellerId(sellerId);
        bid.setQuotePrice(req.quotePrice());
        bid.setDeliveryDays(req.deliveryDays());
        bid.setProposal(req.proposal().trim());
        bid.setStatus("PENDING");
        bidMapper.insert(bid);

        demand.setBidCount((demand.getBidCount() != null ? demand.getBidCount() : 0) + 1);
        demandMapper.updateById(demand);
        return bid;
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomOrder selectBid(Long buyerId, Long demandId, Long bidId) {
        CustomDemand demand = demandMapper.selectById(demandId);
        if (demand == null || !demand.getBuyerId().equals(buyerId)) {
            throw new BusinessException(403, "无权操作该需求单");
        }
        if (!"OPEN".equals(demand.getStatus())) {
            throw new BusinessException("该需求单已完成选标或已关闭");
        }
        CustomBid selectedBid = bidMapper.selectById(bidId);
        if (selectedBid == null || !selectedBid.getDemandId().equals(demandId)) {
            throw new BusinessException(404, "投标记录不存在");
        }

        List<CustomBid> allBids = bidMapper.selectList(
                new LambdaQueryWrapper<CustomBid>().eq(CustomBid::getDemandId, demandId));
        for (CustomBid b : allBids) {
            b.setStatus(b.getId().equals(bidId) ? "SELECTED" : "REJECTED");
            bidMapper.updateById(b);
        }
        demand.setStatus("MATCHED");
        demandMapper.updateById(demand);

        CustomOrder order = new CustomOrder();
        order.setOrderNo(generateOrderNo());
        order.setSourceType("DEMAND_BID");
        order.setDemandId(demandId);
        order.setBidId(bidId);
        order.setBuyerId(buyerId);
        order.setSellerId(selectedBid.getSellerId());
        order.setTitle(demand.getTitle());
        order.setRequirement(demand.getDescription());
        order.setEscrowAmount(selectedBid.getQuotePrice());
        order.setPlatformFee(BigDecimal.ZERO);
        order.setDeliveryDays(selectedBid.getDeliveryDays());
        order.setTransferOwnership(1);
        order.setStatus("IN_PROGRESS");
        orderMapper.insert(order);

        walletService.freezeForCustomOrder(buyerId, selectedBid.getQuotePrice(), order.getId(),
                "选标托管定制资金：" + demand.getTitle());
        postSystemMessage(order.getId(), buyerId, selectedBid.getSellerId(),
                "买家已选标并完成资金托管（" + selectedBid.getQuotePrice() + " 积分），定制订单正式开始制作。");
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomOrder createDirectOrder(Long buyerId, CustomRequests.DirectOrder req) {
        if (buyerId.equals(req.sellerId())) {
            throw new BusinessException("不能向自己发起定向委托");
        }
        SysUser seller = sysUserMapper.selectById(req.sellerId());
        if (seller == null) {
            throw new BusinessException(404, "目标开发者不存在");
        }

        CustomOrder order = new CustomOrder();
        order.setOrderNo(generateOrderNo());
        order.setSourceType("DIRECT_HIRE");
        order.setBuyerId(buyerId);
        order.setSellerId(req.sellerId());
        order.setTitle(req.title().trim());
        order.setRequirement(req.requirement().trim());
        order.setEscrowAmount(req.escrowAmount());
        order.setPlatformFee(BigDecimal.ZERO);
        order.setDeliveryDays(req.deliveryDays());
        order.setTransferOwnership(!Boolean.FALSE.equals(req.transferOwnership()) ? 1 : 0);
        order.setStatus("PENDING_ACCEPT");
        orderMapper.insert(order);

        walletService.freezeForCustomOrder(buyerId, req.escrowAmount(), order.getId(),
                "定向委托托管资金：" + order.getTitle());
        postSystemMessage(order.getId(), buyerId, req.sellerId(),
                "买家发起了定向定制委托，已托管 " + req.escrowAmount() + " 积分，等待开发者接单确认。");
        return order;
    }

    public List<CustomOrderVo> listMyOrders(Long userId, String roleFilter) {
        LambdaQueryWrapper<CustomOrder> wrapper = new LambdaQueryWrapper<CustomOrder>()
                .orderByDesc(CustomOrder::getId);
        if ("buyer".equalsIgnoreCase(roleFilter)) {
            wrapper.eq(CustomOrder::getBuyerId, userId);
        } else if ("seller".equalsIgnoreCase(roleFilter)) {
            wrapper.eq(CustomOrder::getSellerId, userId);
        } else {
            wrapper.and(w -> w.eq(CustomOrder::getBuyerId, userId).or().eq(CustomOrder::getSellerId, userId));
        }
        List<CustomOrder> orders = orderMapper.selectList(wrapper);
        return toOrderVos(orders);
    }

    public CustomOrderVo getOrderDetail(Long userId, Long orderId) {
        CustomOrder order = requireParticipantOrder(userId, orderId);
        return toOrderVos(List.of(order)).get(0);
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomOrder acceptDirectOrder(Long sellerId, Long orderId) {
        CustomOrder order = requireSellerOrder(sellerId, orderId);
        if (!"PENDING_ACCEPT".equals(order.getStatus())) {
            throw new BusinessException("当前订单状态不可接单");
        }
        order.setStatus("IN_PROGRESS");
        orderMapper.updateById(order);
        postSystemMessage(orderId, sellerId, order.getBuyerId(), "开发者已确认接单，正在定制开发专属智能体。");
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomOrder rejectDirectOrder(Long sellerId, Long orderId) {
        CustomOrder order = requireSellerOrder(sellerId, orderId);
        if (!"PENDING_ACCEPT".equals(order.getStatus())) {
            throw new BusinessException("当前订单状态不可拒单");
        }
        order.setStatus("REFUNDED");
        orderMapper.updateById(order);
        walletService.refundEscrowToBuyer(order.getBuyerId(), order.getEscrowAmount(), order.getId(),
                "定向定制拒单退回托管积分：" + order.getTitle());
        postSystemMessage(orderId, sellerId, order.getBuyerId(), "开发者暂时无法承接该委托，托管积分已全额退回买家钱包。");
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomOrder deliverOrder(Long sellerId, Long orderId, CustomRequests.DeliverOrder req) {
        CustomOrder order = requireSellerOrder(sellerId, orderId);
        if (!"IN_PROGRESS".equals(order.getStatus()) && !"DELIVERED".equals(order.getStatus())) {
            throw new BusinessException("仅进行中或待重交状态的订单支持交付");
        }

        Long deliveredAgentId = req.existingAgentId();
        if (deliveredAgentId != null) {
            AgentInfo existing = agentInfoMapper.selectById(deliveredAgentId);
            if (existing == null || !existing.getSellerId().equals(sellerId)) {
                throw new BusinessException("所选交付智能体不存在或无权使用");
            }
        } else {
            if (!StringUtils.hasText(req.newAgentName())) {
                throw new BusinessException("请指定已有智能体或填写新创建的专属智能体名称");
            }
            AgentInfo created = agentService.createPrivateAgentForOrder(
                    sellerId,
                    req.newAgentName().trim(),
                    StringUtils.hasText(req.newAgentSummary()) ? req.newAgentSummary().trim() : order.getTitle(),
                    req.runtimeType(),
                    req.systemPrompt(),
                    req.welcomeMessage(),
                    req.modelName(),
                    req.externalApiUrl(),
                    req.externalApiKey());
            deliveredAgentId = created.getId();
        }

        order.setDeliveredAgentId(deliveredAgentId);
        order.setDeliveryNote(req.deliveryNote() != null ? req.deliveryNote().trim() : "已交付专属智能体，请在沙盒中实测验收。");
        order.setStatus("DELIVERED");
        orderMapper.updateById(order);

        postSystemMessage(orderId, sellerId, order.getBuyerId(),
                "开发者已交付定制智能体，请点击「沙盒验收测试」验证效果后确认收货。");
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomOrder confirmDelivery(Long buyerId, Long orderId) {
        CustomOrder order = requireBuyerOrder(buyerId, orderId);
        if (!"DELIVERED".equals(order.getStatus())) {
            throw new BusinessException("订单尚未处于待验收状态");
        }
        return completeOrderDelivery(order, "买家已确认验收通过！托管资金已结算至开发者账户，定制智能体权限已移交。");
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean autoRefundExpiredPendingOrder(Long orderId) {
        CustomOrder order = orderMapper.selectById(orderId);
        if (order == null || !"PENDING_ACCEPT".equals(order.getStatus())) {
            return false;
        }
        order.setStatus("REFUNDED");
        orderMapper.updateById(order);
        walletService.refundEscrowToBuyer(order.getBuyerId(), order.getEscrowAmount(), order.getId(),
                "定向定制超时未接单自动退款：" + order.getTitle());
        postSystemMessage(order.getId(), order.getSellerId(), order.getBuyerId(),
                "定向委托超时未接单，系统已自动取消并全额退回托管积分。");
        return true;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean autoConfirmExpiredDeliveredOrder(Long orderId) {
        CustomOrder order = orderMapper.selectById(orderId);
        if (order == null || !"DELIVERED".equals(order.getStatus())) {
            return false;
        }
        completeOrderDelivery(order, "定制交付超期未操作，系统已自动确认验收并结算放款至开发者账户。");
        return true;
    }

    private CustomOrder completeOrderDelivery(CustomOrder order, String notifyMsg) {
        BigDecimal fee = walletService.releaseEscrowToSeller(
                order.getBuyerId(), order.getSellerId(), order.getEscrowAmount(), order.getId(),
                "定制订单验收放款：" + order.getTitle());

        if (order.getDeliveredAgentId() != null) {
            if (Integer.valueOf(1).equals(order.getTransferOwnership())) {
                agentService.transferOwnership(order.getDeliveredAgentId(), order.getBuyerId());
            } else {
                AgentRental rental = new AgentRental();
                rental.setAgentId(order.getDeliveredAgentId());
                rental.setBuyerId(order.getBuyerId());
                rental.setPlanType("CUSTOM_OWNED");
                rental.setPaidAmount(order.getEscrowAmount());
                rental.setRemainingQuota(-1);
                rental.setStatus("ACTIVE");
                rentalMapper.insert(rental);
            }
        }

        order.setPlatformFee(fee);
        order.setStatus("COMPLETED");
        orderMapper.updateById(order);

        postSystemMessage(order.getId(), order.getBuyerId(), order.getSellerId(), notifyMsg);
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomOrder requestRevision(Long buyerId, Long orderId, String remark) {
        CustomOrder order = requireBuyerOrder(buyerId, orderId);
        if (!"DELIVERED".equals(order.getStatus())) {
            throw new BusinessException("当前状态不可退回修改");
        }
        order.setStatus("IN_PROGRESS");
        orderMapper.updateById(order);
        String msg = StringUtils.hasText(remark) ? "买家申请修改调整：" + remark.trim() : "买家申请继续修改优化后重新交付。";
        postSystemMessage(orderId, buyerId, order.getSellerId(), msg);
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomOrder raiseDispute(Long userId, Long orderId, String reason) {
        CustomOrder order = requireParticipantOrder(userId, orderId);
        if (!"IN_PROGRESS".equals(order.getStatus()) && !"DELIVERED".equals(order.getStatus())) {
            throw new BusinessException("当前订单状态不支持发起仲裁申诉");
        }
        order.setStatus("DISPUTED");
        order.setDisputeReason(StringUtils.hasText(reason) ? reason.trim() : "双方对定制交付结果存在分歧，申请平台仲裁");
        orderMapper.updateById(order);

        Long peerId = userId.equals(order.getBuyerId()) ? order.getSellerId() : order.getBuyerId();
        postSystemMessage(orderId, userId, peerId, "已提交平台纠纷仲裁：" + order.getDisputeReason());
        return order;
    }

    public List<OrderMessageVo> listMessages(Long userId, String targetType, Long targetId) {
        if ("ORDER".equalsIgnoreCase(targetType)) {
            requireParticipantOrder(userId, targetId);
        }
        List<CustomOrderMessage> list = messageMapper.selectList(new LambdaQueryWrapper<CustomOrderMessage>()
                .eq(CustomOrderMessage::getTargetType, targetType.toUpperCase(Locale.ROOT))
                .eq(CustomOrderMessage::getTargetId, targetId)
                .orderByAsc(CustomOrderMessage::getId));
        if (list.isEmpty()) {
            return List.of();
        }
        Set<Long> senderIds = list.stream().map(CustomOrderMessage::getSenderId).collect(Collectors.toSet());
        Map<Long, SysUser> userMap = sysUserMapper.selectBatchIds(senderIds).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));

        return list.stream().map(m -> {
            OrderMessageVo vo = new OrderMessageVo();
            vo.setId(m.getId());
            vo.setTargetType(m.getTargetType());
            vo.setTargetId(m.getTargetId());
            vo.setSenderId(m.getSenderId());
            vo.setReceiverId(m.getReceiverId());
            vo.setContent(m.getContent());
            vo.setIsRead(m.getIsRead());
            vo.setCreatedAt(m.getCreatedAt());
            SysUser sender = userMap.get(m.getSenderId());
            if (sender != null) {
                vo.setSenderNickname(sender.getNickname());
                vo.setSenderAvatarUrl(sender.getAvatarUrl());
            }
            return vo;
        }).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomOrderMessage sendMessage(Long senderId, CustomRequests.OrderMessage req) {
        String type = req.targetType().toUpperCase(Locale.ROOT);
        if ("ORDER".equals(type)) {
            requireParticipantOrder(senderId, req.targetId());
        }
        CustomOrderMessage message = new CustomOrderMessage();
        message.setTargetType(type);
        message.setTargetId(req.targetId());
        message.setSenderId(senderId);
        message.setReceiverId(req.receiverId());
        message.setContent(req.content().trim());
        message.setIsRead(0);
        messageMapper.insert(message);
        return message;
    }

    public Long getUnreadCount(Long userId) {
        return messageMapper.selectCount(new LambdaQueryWrapper<CustomOrderMessage>()
                .eq(CustomOrderMessage::getReceiverId, userId)
                .eq(CustomOrderMessage::getIsRead, 0));
    }

    @Transactional(rollbackFor = Exception.class)
    public void markAsRead(Long userId, String targetType, Long targetId) {
        List<CustomOrderMessage> unread = messageMapper.selectList(new LambdaQueryWrapper<CustomOrderMessage>()
                .eq(CustomOrderMessage::getTargetType, targetType.toUpperCase(Locale.ROOT))
                .eq(CustomOrderMessage::getTargetId, targetId)
                .eq(CustomOrderMessage::getReceiverId, userId)
                .eq(CustomOrderMessage::getIsRead, 0));
        for (CustomOrderMessage msg : unread) {
            msg.setIsRead(1);
            messageMapper.updateById(msg);
        }
    }

    private void postSystemMessage(Long orderId, Long senderId, Long receiverId, String text) {
        CustomOrderMessage msg = new CustomOrderMessage();
        msg.setTargetType("ORDER");
        msg.setTargetId(orderId);
        msg.setSenderId(senderId);
        msg.setReceiverId(receiverId);
        msg.setContent(text);
        msg.setIsRead(0);
        messageMapper.insert(msg);
    }

    private CustomOrder requireParticipantOrder(Long userId, Long orderId) {
        CustomOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(404, "定制订单不存在");
        }
        if (!order.getBuyerId().equals(userId) && !order.getSellerId().equals(userId)) {
            throw new BusinessException(403, "无权访问该定制订单");
        }
        return order;
    }

    private CustomOrder requireBuyerOrder(Long buyerId, Long orderId) {
        CustomOrder order = orderMapper.selectById(orderId);
        if (order == null || !order.getBuyerId().equals(buyerId)) {
            throw new BusinessException(403, "仅订单买家可执行该操作");
        }
        return order;
    }

    private CustomOrder requireSellerOrder(Long sellerId, Long orderId) {
        CustomOrder order = orderMapper.selectById(orderId);
        if (order == null || !order.getSellerId().equals(sellerId)) {
            throw new BusinessException(403, "仅订单承接卖家可执行该操作");
        }
        return order;
    }

    private DemandDetailVo toDemandVo(CustomDemand demand, SysUser buyer, List<DemandDetailVo.BidItem> bids) {
        DemandDetailVo vo = new DemandDetailVo();
        vo.setId(demand.getId());
        vo.setBuyerId(demand.getBuyerId());
        vo.setTitle(demand.getTitle());
        vo.setDescription(demand.getDescription());
        vo.setCategory(demand.getCategory());
        vo.setBudgetMin(demand.getBudgetMin());
        vo.setBudgetMax(demand.getBudgetMax());
        vo.setDeliveryDays(demand.getDeliveryDays());
        vo.setStatus(demand.getStatus());
        vo.setBidCount(demand.getBidCount());
        vo.setCreatedAt(demand.getCreatedAt());
        if (buyer != null) {
            vo.setBuyerNickname(buyer.getNickname());
            vo.setBuyerAvatarUrl(buyer.getAvatarUrl());
        }
        vo.setBids(bids);
        return vo;
    }

    private List<CustomOrderVo> toOrderVos(List<CustomOrder> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = new HashSet<>();
        Set<Long> agentIds = new HashSet<>();
        for (CustomOrder o : orders) {
            userIds.add(o.getBuyerId());
            userIds.add(o.getSellerId());
            if (o.getDeliveredAgentId() != null) {
                agentIds.add(o.getDeliveredAgentId());
            }
        }
        Map<Long, SysUser> userMap = sysUserMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));
        Map<Long, AgentInfo> agentMap = agentIds.isEmpty()
                ? Map.of()
                : agentInfoMapper.selectBatchIds(agentIds).stream().collect(Collectors.toMap(AgentInfo::getId, a -> a));

        return orders.stream().map(o -> {
            CustomOrderVo vo = new CustomOrderVo();
            vo.setId(o.getId());
            vo.setOrderNo(o.getOrderNo());
            vo.setSourceType(o.getSourceType());
            vo.setDemandId(o.getDemandId());
            vo.setBidId(o.getBidId());
            vo.setBuyerId(o.getBuyerId());
            vo.setSellerId(o.getSellerId());
            vo.setTitle(o.getTitle());
            vo.setRequirement(o.getRequirement());
            vo.setEscrowAmount(o.getEscrowAmount());
            vo.setPlatformFee(o.getPlatformFee());
            vo.setDeliveryDays(o.getDeliveryDays());
            vo.setDeliveredAgentId(o.getDeliveredAgentId());
            vo.setDeliveryNote(o.getDeliveryNote());
            vo.setTransferOwnership(o.getTransferOwnership());
            vo.setStatus(o.getStatus());
            vo.setDisputeReason(o.getDisputeReason());
            vo.setArbitrationResult(o.getArbitrationResult());
            vo.setCreatedAt(o.getCreatedAt());
            vo.setUpdatedAt(o.getUpdatedAt());
            SysUser buyer = userMap.get(o.getBuyerId());
            if (buyer != null) {
                vo.setBuyerNickname(buyer.getNickname());
            }
            SysUser seller = userMap.get(o.getSellerId());
            if (seller != null) {
                vo.setSellerNickname(seller.getNickname());
            }
            if (o.getDeliveredAgentId() != null) {
                AgentInfo agent = agentMap.get(o.getDeliveredAgentId());
                if (agent != null) {
                    vo.setDeliveredAgentName(agent.getName());
                    vo.setDeliveredAgentRuntimeType(agent.getRuntimeType());
                }
            }
            return vo;
        }).toList();
    }

    private String generateOrderNo() {
        String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        int rand = new Random().nextInt(9000) + 1000;
        return "CO" + ts + rand;
    }
}
