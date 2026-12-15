package com.agentrent.custom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 定制需求投标实体（单表来源：custom_bid）
 */
@Data
@TableName("custom_bid")
public class CustomBid {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long demandId;
    private Long sellerId;
    private BigDecimal quotePrice;
    private Integer deliveryDays;
    private String proposal;
    private String status;
    private LocalDateTime createdAt;
}
