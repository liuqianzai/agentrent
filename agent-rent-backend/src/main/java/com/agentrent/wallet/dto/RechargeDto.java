package com.agentrent.wallet.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 积分充值请求体（计算/输入字段）
 */
@Data
public class RechargeDto {

    @NotNull(message = "充值积分不能为空")
    @DecimalMin(value = "1.00", message = "单次充值至少 1 积分")
    private BigDecimal amount;
}
