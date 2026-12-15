package com.agentrent.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 平台系统配置实体（单表来源：platform_config）
 */
@Data
@TableName("platform_config")
public class PlatformConfig {

    @TableId(type = IdType.INPUT)
    private String configKey;
    private String configValue;
    private String description;
    private LocalDateTime updatedAt;
}
