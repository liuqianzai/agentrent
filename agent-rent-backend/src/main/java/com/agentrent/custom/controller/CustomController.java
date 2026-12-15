package com.agentrent.custom.controller;

import com.agentrent.common.PageResult;
import com.agentrent.common.Result;
import com.agentrent.common.UserContext;
import com.agentrent.custom.dto.CustomRequests;
import com.agentrent.custom.entity.CustomBid;
import com.agentrent.custom.entity.CustomDemand;
import com.agentrent.custom.entity.CustomOrder;
import com.agentrent.custom.entity.CustomOrderMessage;
import com.agentrent.custom.service.CustomService;
import com.agentrent.custom.vo.CustomOrderVo;
import com.agentrent.custom.vo.DemandDetailVo;
import com.agentrent.custom.vo.OrderMessageVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 定制需求大厅、担保订单与沟通接口
 */
@RestController
@RequestMapping("/api/custom")
@RequiredArgsConstructor
public class CustomController {

    private final CustomService customService;

    @GetMapping("/demands")
    public Result<PageResult<DemandDetailVo>> listDemands(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(customService.listDemands(category, status, pageNum, pageSize));
    }

    @GetMapping("/demands/{id}")
    public Result<DemandDetailVo> getDemandDetail(@PathVariable Long id) {
        return Result.ok(customService.getDemandDetail(id, UserContext.getUserId()));
    }

    @PostMapping("/demands")
    public Result<CustomDemand> createDemand(@Valid @RequestBody CustomRequests.DemandCreate req) {
        return Result.ok(customService.createDemand(UserContext.requireUserId(), req));
    }

    @PostMapping("/demands/{id}/bids")
    public Result<CustomBid> submitBid(@PathVariable Long id, @Valid @RequestBody CustomRequests.BidCreate req) {
        return Result.ok(customService.submitBid(UserContext.requireUserId(), id, req));
    }

    @PostMapping("/demands/{id}/select-bid/{bidId}")
    public Result<CustomOrder> selectBid(@PathVariable Long id, @PathVariable Long bidId) {
        return Result.ok(customService.selectBid(UserContext.requireUserId(), id, bidId));
    }

    @PostMapping("/orders/direct")
    public Result<CustomOrder> createDirectOrder(@Valid @RequestBody CustomRequests.DirectOrder req) {
        return Result.ok(customService.createDirectOrder(UserContext.requireUserId(), req));
    }

    @GetMapping("/orders")
    public Result<List<CustomOrderVo>> listMyOrders(@RequestParam(required = false) String role) {
        return Result.ok(customService.listMyOrders(UserContext.requireUserId(), role));
    }

    @GetMapping("/orders/{id}")
    public Result<CustomOrderVo> getOrderDetail(@PathVariable Long id) {
        return Result.ok(customService.getOrderDetail(UserContext.requireUserId(), id));
    }

    @PutMapping("/orders/{id}/accept")
    public Result<CustomOrder> acceptOrder(@PathVariable Long id) {
        return Result.ok(customService.acceptDirectOrder(UserContext.requireUserId(), id));
    }

    @PutMapping("/orders/{id}/reject")
    public Result<CustomOrder> rejectOrder(@PathVariable Long id) {
        return Result.ok(customService.rejectDirectOrder(UserContext.requireUserId(), id));
    }

    @PutMapping("/orders/{id}/deliver")
    public Result<CustomOrder> deliverOrder(@PathVariable Long id, @RequestBody CustomRequests.DeliverOrder req) {
        return Result.ok(customService.deliverOrder(UserContext.requireUserId(), id, req));
    }

    @PutMapping("/orders/{id}/confirm")
    public Result<CustomOrder> confirmDelivery(@PathVariable Long id) {
        return Result.ok(customService.confirmDelivery(UserContext.requireUserId(), id));
    }

    @PutMapping("/orders/{id}/revision")
    public Result<CustomOrder> requestRevision(@PathVariable Long id,
                                               @RequestBody(required = false) CustomRequests.OrderActionRemark req) {
        String remark = req != null ? req.remark() : "";
        return Result.ok(customService.requestRevision(UserContext.requireUserId(), id, remark));
    }

    @PutMapping("/orders/{id}/dispute")
    public Result<CustomOrder> raiseDispute(@PathVariable Long id,
                                            @RequestBody(required = false) CustomRequests.OrderActionRemark req) {
        String reason = req != null ? req.remark() : "";
        return Result.ok(customService.raiseDispute(UserContext.requireUserId(), id, reason));
    }

    @GetMapping("/messages")
    public Result<List<OrderMessageVo>> listMessages(@RequestParam String targetType, @RequestParam Long targetId) {
        return Result.ok(customService.listMessages(UserContext.requireUserId(), targetType, targetId));
    }

    @PostMapping("/messages")
    public Result<CustomOrderMessage> sendMessage(@Valid @RequestBody CustomRequests.OrderMessage req) {
        return Result.ok(customService.sendMessage(UserContext.requireUserId(), req));
    }

    @GetMapping("/messages/unread-count")
    public Result<Long> unreadCount() {
        return Result.ok(customService.getUnreadCount(UserContext.requireUserId()));
    }

    @PutMapping("/messages/read")
    public Result<Void> markRead(@RequestParam String targetType, @RequestParam Long targetId) {
        customService.markAsRead(UserContext.requireUserId(), targetType, targetId);
        return Result.ok();
    }
}
