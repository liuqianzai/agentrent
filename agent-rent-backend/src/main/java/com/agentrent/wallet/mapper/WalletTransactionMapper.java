package com.agentrent.wallet.mapper;

import com.agentrent.wallet.entity.WalletTransaction;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 钱包流水 Mapper
 */
@Mapper
public interface WalletTransactionMapper extends BaseMapper<WalletTransaction> {

    @Select("SELECT COALESCE(SUM(amount), 0) FROM wallet_transaction WHERE biz_type = 'PLATFORM_FEE'")
    BigDecimal sumPlatformFee();

    @Select("SELECT DATE_FORMAT(created_at, '%Y-%m-%d') AS statDate, COALESCE(SUM(amount), 0) AS totalAmount " +
            "FROM wallet_transaction " +
            "WHERE user_id = #{userId} " +
            "AND biz_type IN ('CALL_INCOME', 'RENTAL_INCOME', 'CUSTOM_INCOME', 'CALL_INCOME_REVERSAL') " +
            "AND created_at >= #{startTime} " +
            "GROUP BY DATE_FORMAT(created_at, '%Y-%m-%d')")
    List<Map<String, Object>> sumSellerDailyIncome(@Param("userId") Long userId, @Param("startTime") LocalDateTime startTime);
}
