package com.agentrent.admin.controller;

import com.agentrent.admin.dto.AdminRequests;
import com.agentrent.admin.service.AdminService;
import com.agentrent.admin.vo.DashboardVo;
import com.agentrent.agent.entity.AgentInfo;
import com.agentrent.common.Result;
import com.agentrent.custom.entity.CustomOrder;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 平台管理后台接口
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/dashboard")
    public Result<DashboardVo> dashboard() {
        return Result.ok(adminService.getDashboard());
    }

    @GetMapping("/agents/pending")
    public Result<List<AgentInfo>> listPendingAgents() {
        return Result.ok(adminService.listPendingAgents());
    }

    @PutMapping("/agents/{id}/audit")
    public Result<AgentInfo> auditAgent(@PathVariable Long id, @Valid @RequestBody AdminRequests.AuditAgent req) {
        return Result.ok(adminService.auditAgent(id, req));
    }

    @GetMapping("/orders/disputed")
    public Result<List<CustomOrder>> listDisputedOrders() {
        return Result.ok(adminService.listDisputedOrders());
    }

    @PutMapping("/orders/{id}/arbitrate")
    public Result<CustomOrder> arbitrateOrder(@PathVariable Long id, @Valid @RequestBody AdminRequests.Arbitrate req) {
        return Result.ok(adminService.arbitrateOrder(id, req));
    }

    @GetMapping("/configs")
    public Result<Map<String, String>> getConfigs() {
        return Result.ok(adminService.getConfigs());
    }

    @PutMapping("/configs")
    public Result<Map<String, String>> updateConfigs(@RequestBody Map<String, String> updates) {
        return Result.ok(adminService.updateConfigs(updates));
    }
}
