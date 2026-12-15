package com.agentrent.custom.service;

import com.agentrent.admin.service.PlatformConfigService;
import com.agentrent.custom.entity.CustomOrder;
import com.agentrent.custom.mapper.CustomOrderMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 定制订单超时自动化扫描调度器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CustomOrderScheduler {

    private final CustomOrderMapper customOrderMapper;
    private final CustomService customService;
    private final PlatformConfigService platformConfigService;

    @Scheduled(fixedDelayString = "${app.scheduler.custom-order-interval-ms:600000}")
    public void scanExpiredOrders() {
        int acceptTimeoutHours = parsePositiveInt(
                platformConfigService.getValue("directOrderAcceptTimeoutHours", "48"), 48);
        LocalDateTime acceptDeadline = LocalDateTime.now().minusHours(acceptTimeoutHours);
        List<CustomOrder> expiredPending = customOrderMapper.selectList(new LambdaQueryWrapper<CustomOrder>()
                .eq(CustomOrder::getStatus, "PENDING_ACCEPT")
                .lt(CustomOrder::getCreatedAt, acceptDeadline)
                .last("LIMIT 50"));
        for (CustomOrder order : expiredPending) {
            try {
                if (customService.autoRefundExpiredPendingOrder(order.getId())) {
                    log.info("Auto refunded expired pending custom order id={}", order.getId());
                }
            } catch (Exception ex) {
                log.warn("Failed to auto refund pending custom order id={}: {}", order.getId(), ex.getMessage());
            }
        }

        int confirmTimeoutDays = parsePositiveInt(
                platformConfigService.getValue("deliveryAutoConfirmDays", "7"), 7);
        LocalDateTime confirmDeadline = LocalDateTime.now().minusDays(confirmTimeoutDays);
        List<CustomOrder> expiredDelivered = customOrderMapper.selectList(new LambdaQueryWrapper<CustomOrder>()
                .eq(CustomOrder::getStatus, "DELIVERED")
                .lt(CustomOrder::getUpdatedAt, confirmDeadline)
                .last("LIMIT 50"));
        for (CustomOrder order : expiredDelivered) {
            try {
                if (customService.autoConfirmExpiredDeliveredOrder(order.getId())) {
                    log.info("Auto confirmed expired delivered custom order id={}", order.getId());
                }
            } catch (Exception ex) {
                log.warn("Failed to auto confirm delivered custom order id={}: {}", order.getId(), ex.getMessage());
            }
        }
    }

    private int parsePositiveInt(String val, int fallback) {
        try {
            int parsed = Integer.parseInt(val);
            return parsed > 0 ? parsed : fallback;
        } catch (Exception ex) {
            return fallback;
        }
    }
}
