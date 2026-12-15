package com.agentrent.wallet.controller;

import com.agentrent.common.PageResult;
import com.agentrent.common.Result;
import com.agentrent.common.UserContext;
import com.agentrent.wallet.dto.RechargeDto;
import com.agentrent.wallet.entity.WalletAccount;
import com.agentrent.wallet.entity.WalletTransaction;
import com.agentrent.wallet.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 钱包与流水控制器
 */
@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;

    @GetMapping
    public Result<WalletAccount> getWallet() {
        return Result.ok(walletService.getOrCreateWallet(UserContext.requireUserId()));
    }

    @PostMapping("/recharge")
    public Result<WalletAccount> recharge(@Valid @RequestBody RechargeDto dto) {
        return Result.ok(walletService.recharge(UserContext.requireUserId(), dto.getAmount()));
    }

    @GetMapping("/transactions")
    public Result<PageResult<WalletTransaction>> listTransactions(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "15") long pageSize) {
        return Result.ok(walletService.listTransactions(UserContext.requireUserId(), pageNum, pageSize));
    }
}
