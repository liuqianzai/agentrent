package com.agentrent.rental.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 开放网关 API Key 调用日志视图
 */
@Data
public class ApiCallLogVo {

    // agent_api_call_log
    private Long id;
    private Long apiKeyId;
    private Long agentId;
    private Integer streamMode;
    private String billingMode;
    private BigDecimal costPoints;
    private Integer latencyMs;
    private String status;
    private String errorMessage;
    private LocalDateTime createdAt;

    // agent_api_key
    private String keyName;

    // agent_info
    private String agentName;
}
