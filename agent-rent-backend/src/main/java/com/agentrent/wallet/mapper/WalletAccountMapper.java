package com.agentrent.wallet.mapper;

import com.agentrent.wallet.entity.WalletAccount;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 钱包账户 Mapper
 */
@Mapper
public interface WalletAccountMapper extends BaseMapper<WalletAccount> {

    @Update("UPDATE wallet_account SET balance = balance + #{amount}, total_recharged = total_recharged + #{amount} WHERE user_id = #{userId}")
    int addBalanceAndRecharge(@Param("userId") Long userId, @Param("amount") BigDecimal amount);

    @Update("UPDATE wallet_account SET balance = balance - #{amount} WHERE user_id = #{userId} AND balance >= #{amount}")
    int deductBalanceIfSufficient(@Param("userId") Long userId, @Param("amount") BigDecimal amount);

    @Update("UPDATE wallet_account SET balance = balance + #{amount}, total_earned = total_earned + #{amount} WHERE user_id = #{userId}")
    int addBalanceAndEarned(@Param("userId") Long userId, @Param("amount") BigDecimal amount);

    @Update("UPDATE wallet_account SET balance = balance - #{amount}, frozen_balance = frozen_balance + #{amount} WHERE user_id = #{userId} AND balance >= #{amount}")
    int freezeBalanceIfSufficient(@Param("userId") Long userId, @Param("amount") BigDecimal amount);

    @Update("UPDATE wallet_account SET frozen_balance = frozen_balance - #{amount} WHERE user_id = #{userId} AND frozen_balance >= #{amount}")
    int deductFrozenIfSufficient(@Param("userId") Long userId, @Param("amount") BigDecimal amount);

    @Update("UPDATE wallet_account SET frozen_balance = GREATEST(frozen_balance - #{amount}, 0), balance = balance + #{amount} WHERE user_id = #{userId}")
    int refundFrozenToBalance(@Param("userId") Long userId, @Param("amount") BigDecimal amount);

    @Update("UPDATE wallet_account SET balance = balance + #{amount} WHERE user_id = #{userId}")
    int addBalance(@Param("userId") Long userId, @Param("amount") BigDecimal amount);

    @Update("UPDATE wallet_account SET balance = balance - #{amount}, total_earned = GREATEST(total_earned - #{amount}, 0) WHERE user_id = #{userId} AND balance >= #{amount}")
    int reverseSellerEarned(@Param("userId") Long userId, @Param("amount") BigDecimal amount);
}
