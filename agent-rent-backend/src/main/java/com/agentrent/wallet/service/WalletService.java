package com.agentrent.wallet.service;

import com.agentrent.admin.service.PlatformConfigService;
import com.agentrent.common.BusinessException;
import com.agentrent.common.PageResult;
import com.agentrent.wallet.entity.WalletAccount;
import com.agentrent.wallet.entity.WalletTransaction;
import com.agentrent.wallet.mapper.WalletAccountMapper;
import com.agentrent.wallet.mapper.WalletTransactionMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 积分钱包与原子化分账托管服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WalletService {

    private static final BigDecimal DEFAULT_FEE_RATE = new BigDecimal("0.10");

    private final WalletAccountMapper walletAccountMapper;
    private final WalletTransactionMapper walletTransactionMapper;
    private final PlatformConfigService platformConfigService;

    public WalletAccount getOrCreateWallet(Long userId) {
        WalletAccount account = walletAccountMapper.selectOne(
                new LambdaQueryWrapper<WalletAccount>().eq(WalletAccount::getUserId, userId));
        if (account == null) {
            account = new WalletAccount();
            account.setUserId(userId);
            account.setBalance(BigDecimal.ZERO);
            account.setFrozenBalance(BigDecimal.ZERO);
            account.setTotalRecharged(BigDecimal.ZERO);
            account.setTotalEarned(BigDecimal.ZERO);
            walletAccountMapper.insert(account);
        }
        return account;
    }

    @Transactional(rollbackFor = Exception.class)
    public void initWelcomeWallet(Long userId, BigDecimal welcomeBonus) {
        WalletAccount account = new WalletAccount();
        account.setUserId(userId);
        account.setBalance(welcomeBonus);
        account.setFrozenBalance(BigDecimal.ZERO);
        account.setTotalRecharged(welcomeBonus);
        account.setTotalEarned(BigDecimal.ZERO);
        walletAccountMapper.insert(account);
        recordTx(userId, "WELCOME_BONUS", userId, welcomeBonus, welcomeBonus, "新用户注册赠送体验积分");
    }

    @Transactional(rollbackFor = Exception.class)
    public WalletAccount recharge(Long userId, BigDecimal amount) {
        getOrCreateWallet(userId);
        walletAccountMapper.addBalanceAndRecharge(userId, amount);
        WalletAccount updated = getOrCreateWallet(userId);
        recordTx(userId, "RECHARGE", null, amount, updated.getBalance(), "平台积分模拟充值");
        return updated;
    }

    public PageResult<WalletTransaction> listTransactions(Long userId, long pageNum, long pageSize) {
        Page<WalletTransaction> page = walletTransactionMapper.selectPage(
                new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<WalletTransaction>()
                        .eq(WalletTransaction::getUserId, userId)
                        .orderByDesc(WalletTransaction::getId));
        return new PageResult<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    /**
     * 原子化扣款并按平台抽成比例分账给卖家
     */
    @Transactional(rollbackFor = Exception.class)
    public BigDecimal payAndSplit(Long buyerId, Long sellerId, BigDecimal amount,
                                  String payBizType, String incomeBizType, Long bizId, String remark) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0 || buyerId.equals(sellerId)) {
            return BigDecimal.ZERO;
        }
        getOrCreateWallet(buyerId);
        if (walletAccountMapper.deductBalanceIfSufficient(buyerId, amount) == 0) {
            throw new BusinessException("积分余额不足，请先充值");
        }
        WalletAccount buyerAfterWallet = getOrCreateWallet(buyerId);
        recordTx(buyerId, payBizType, bizId, amount.negate(), buyerAfterWallet.getBalance(), remark);

        BigDecimal feeRate = getFeeRate();
        BigDecimal platformFee = amount.multiply(feeRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal sellerIncome = amount.subtract(platformFee);

        getOrCreateWallet(sellerId);
        walletAccountMapper.addBalanceAndEarned(sellerId, sellerIncome);
        WalletAccount sellerAfterWallet = getOrCreateWallet(sellerId);
        recordTx(sellerId, incomeBizType, bizId, sellerIncome, sellerAfterWallet.getBalance(),
                remark + "（扣除平台服务费 " + platformFee + "）");

        if (platformFee.compareTo(BigDecimal.ZERO) > 0) {
            recordTx(0L, "PLATFORM_FEE", bizId, platformFee, BigDecimal.ZERO, "平台抽成：" + remark);
        }
        return platformFee;
    }

    /**
     * 调用失败自动退费补偿（退还买家积分并冲正卖家分账）
     */
    @Transactional(rollbackFor = Exception.class)
    public void refundPayAndSplit(Long buyerId, Long sellerId, BigDecimal amount,
                                  BigDecimal platformFee, Long bizId, String remark) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0 || buyerId.equals(sellerId)) {
            return;
        }
        getOrCreateWallet(buyerId);
        walletAccountMapper.addBalance(buyerId, amount);
        WalletAccount buyerAfterWallet = getOrCreateWallet(buyerId);
        recordTx(buyerId, "CALL_REFUND", bizId, amount, buyerAfterWallet.getBalance(), remark);

        BigDecimal safeFee = platformFee != null ? platformFee : BigDecimal.ZERO;
        BigDecimal sellerIncome = amount.subtract(safeFee).max(BigDecimal.ZERO);
        if (sellerIncome.compareTo(BigDecimal.ZERO) > 0) {
            getOrCreateWallet(sellerId);
            if (walletAccountMapper.reverseSellerEarned(sellerId, sellerIncome) > 0) {
                WalletAccount sellerAfterWallet = getOrCreateWallet(sellerId);
                recordTx(sellerId, "CALL_INCOME_REVERSAL", bizId, sellerIncome.negate(),
                        sellerAfterWallet.getBalance(), remark);
            } else {
                log.warn("Seller {} balance insufficient to reverse income {} for bizId {}", sellerId, sellerIncome, bizId);
            }
        }
        if (safeFee.compareTo(BigDecimal.ZERO) > 0) {
            recordTx(0L, "PLATFORM_FEE", bizId, safeFee.negate(), BigDecimal.ZERO, "平台抽成冲正：" + remark);
        }
    }

    /**
     * 定制单原子冻结买家托管资金
     */
    @Transactional(rollbackFor = Exception.class)
    public void freezeForCustomOrder(Long buyerId, BigDecimal amount, Long orderId, String remark) {
        getOrCreateWallet(buyerId);
        if (walletAccountMapper.freezeBalanceIfSufficient(buyerId, amount) == 0) {
            throw new BusinessException("积分余额不足，无法托管定制订单金额");
        }
        WalletAccount buyerAfterWallet = getOrCreateWallet(buyerId);
        recordTx(buyerId, "CUSTOM_FREEZE", orderId, amount.negate(), buyerAfterWallet.getBalance(), remark);
    }

    /**
     * 定制验收通过：从买家冻结金额原子放款给卖家并扣除平台抽成
     */
    @Transactional(rollbackFor = Exception.class)
    public BigDecimal releaseEscrowToSeller(Long buyerId, Long sellerId, BigDecimal amount, Long orderId, String remark) {
        getOrCreateWallet(buyerId);
        if (walletAccountMapper.deductFrozenIfSufficient(buyerId, amount) == 0) {
            throw new BusinessException("托管冻结资金异常，无法放款");
        }

        BigDecimal feeRate = getFeeRate();
        BigDecimal platformFee = amount.multiply(feeRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal sellerIncome = amount.subtract(platformFee);

        getOrCreateWallet(sellerId);
        walletAccountMapper.addBalanceAndEarned(sellerId, sellerIncome);
        WalletAccount sellerAfterWallet = getOrCreateWallet(sellerId);
        recordTx(sellerId, "CUSTOM_INCOME", orderId, sellerIncome, sellerAfterWallet.getBalance(),
                remark + "（扣除平台服务费 " + platformFee + "）");

        if (platformFee.compareTo(BigDecimal.ZERO) > 0) {
            recordTx(0L, "PLATFORM_FEE", orderId, platformFee, BigDecimal.ZERO, "定制单抽成：" + remark);
        }
        return platformFee;
    }

    /**
     * 定制单拒单或仲裁退款：原子退回买家可用余额
     */
    @Transactional(rollbackFor = Exception.class)
    public void refundEscrowToBuyer(Long buyerId, BigDecimal amount, Long orderId, String remark) {
        getOrCreateWallet(buyerId);
        walletAccountMapper.refundFrozenToBalance(buyerId, amount);
        WalletAccount buyerAfterWallet = getOrCreateWallet(buyerId);
        recordTx(buyerId, "CUSTOM_REFUND", orderId, amount, buyerAfterWallet.getBalance(), remark);
    }

    public BigDecimal getFeeRate() {
        BigDecimal rate = platformConfigService.getDecimal("platformFeeRate", DEFAULT_FEE_RATE);
        if (rate.compareTo(BigDecimal.ZERO) < 0 || rate.compareTo(new BigDecimal("0.50")) > 0) {
            return DEFAULT_FEE_RATE;
        }
        return rate;
    }

    private void recordTx(Long userId, String bizType, Long bizId, BigDecimal amount, BigDecimal balanceAfter, String remark) {
        WalletTransaction tx = new WalletTransaction();
        tx.setUserId(userId);
        tx.setBizType(bizType);
        tx.setBizId(bizId);
        tx.setAmount(amount);
        tx.setBalanceAfter(balanceAfter);
        tx.setRemark(remark);
        walletTransactionMapper.insert(tx);
    }
}
