USE `agent_rent`;

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `agent_api_call_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `api_key_id` BIGINT NOT NULL,
  `user_id` BIGINT NOT NULL,
  `agent_id` BIGINT NOT NULL,
  `stream_mode` TINYINT NOT NULL DEFAULT 0,
  `billing_mode` VARCHAR(24) DEFAULT '',
  `cost_points` DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  `latency_ms` INT NOT NULL DEFAULT 0,
  `status` VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
  `error_message` VARCHAR(255) DEFAULT '',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_created` (`user_id`, `created_at` DESC),
  KEY `idx_apikey_created` (`api_key_id`, `created_at` DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `agent_tool` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `agent_id` BIGINT NOT NULL,
  `name` VARCHAR(80) NOT NULL,
  `description` VARCHAR(255) DEFAULT '',
  `endpoint_url` VARCHAR(512) NOT NULL,
  `http_method` VARCHAR(16) NOT NULL DEFAULT 'POST',
  `auth_header` VARCHAR(255) DEFAULT '',
  `trigger_keywords` VARCHAR(255) DEFAULT '',
  `enabled` TINYINT NOT NULL DEFAULT 1,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_enabled` (`agent_id`, `enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO `platform_config` (`config_key`, `config_value`, `description`) VALUES
('directOrderAcceptTimeoutHours', '48', '定向定制委托卖家超时未接单自动退款小时数'),
('deliveryAutoConfirmDays', '7', '定制交付后买家超时未验收自动确认放款天数'),
('blockedKeywords', '', '对话输入内容安全拦截关键词（逗号分隔）')
ON DUPLICATE KEY UPDATE `description` = VALUES(`description`);
