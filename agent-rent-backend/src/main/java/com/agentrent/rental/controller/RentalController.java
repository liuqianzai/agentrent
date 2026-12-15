package com.agentrent.rental.controller;

import com.agentrent.common.PageResult;
import com.agentrent.common.Result;
import com.agentrent.common.UserContext;
import com.agentrent.rental.dto.RentalRequests;
import com.agentrent.rental.entity.AgentApiKey;
import com.agentrent.rental.entity.AgentRental;
import com.agentrent.rental.entity.AgentReview;
import com.agentrent.rental.service.RentalService;
import com.agentrent.rental.vo.ApiCallLogVo;
import com.agentrent.rental.vo.RentalItemVo;
import com.agentrent.rental.vo.ReviewVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 租赁订单、API Key 与评价接口
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class RentalController {

    private final RentalService rentalService;

    @PostMapping("/rentals")
    public Result<AgentRental> createRental(@Valid @RequestBody RentalRequests.RentCreate req) {
        return Result.ok(rentalService.createRental(UserContext.requireUserId(), req));
    }

    @GetMapping("/rentals/my")
    public Result<List<RentalItemVo>> listMyRentals() {
        return Result.ok(rentalService.listMyRentals(UserContext.requireUserId()));
    }

    @PostMapping("/api-keys")
    public Result<AgentApiKey> createApiKey(@Valid @RequestBody RentalRequests.ApiKeyCreate req) {
        return Result.ok(rentalService.createApiKey(UserContext.requireUserId(), req));
    }

    @GetMapping("/api-keys")
    public Result<List<AgentApiKey>> listMyApiKeys() {
        return Result.ok(rentalService.listMyApiKeys(UserContext.requireUserId()));
    }

    @DeleteMapping("/api-keys/{id}")
    public Result<Void> revokeApiKey(@PathVariable Long id) {
        rentalService.revokeApiKey(UserContext.requireUserId(), id);
        return Result.ok();
    }

    @GetMapping("/api-keys/logs")
    public Result<PageResult<ApiCallLogVo>> listApiCallLogs(
            @RequestParam(required = false) Long apiKeyId,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "15") long pageSize) {
        return Result.ok(rentalService.listApiCallLogs(UserContext.requireUserId(), apiKeyId, pageNum, pageSize));
    }

    @PostMapping("/agents/{agentId}/reviews")
    public Result<AgentReview> createReview(@PathVariable Long agentId,
                                            @Valid @RequestBody RentalRequests.ReviewCreate req) {
        return Result.ok(rentalService.createReview(UserContext.requireUserId(), agentId, req));
    }

    @GetMapping("/agents/{agentId}/reviews")
    public Result<List<ReviewVo>> listReviews(@PathVariable Long agentId) {
        return Result.ok(rentalService.listReviews(agentId));
    }
}
