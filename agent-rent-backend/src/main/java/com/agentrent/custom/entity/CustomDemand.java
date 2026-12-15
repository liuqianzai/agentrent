package com.agentrent.custom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 定制需求单实体（单表来源：custom_demand）
 */
@Data
@TableName("custom_demand")
public class CustomDemand {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long buyerId;
    private String title;
    private String description;
    private String category;
    private BigDecimal budgetMin;
    private BigDecimal budgetMax;
    private Integer deliveryDays;
    private String status;
    private Integer bidCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
