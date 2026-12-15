CREATE DATABASE IF NOT EXISTS `agent_rent` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `agent_rent`;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE IF NOT EXISTS `sys_user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `username` VARCHAR(64) NOT NULL,
  `password_hash` VARCHAR(128) NOT NULL,
  `nickname` VARCHAR(64) NOT NULL,
  `avatar_url` VARCHAR(255) DEFAULT '',
  `bio` VARCHAR(512) DEFAULT '',
  `skills` VARCHAR(255) DEFAULT '',
  `role` VARCHAR(20) NOT NULL DEFAULT 'USER',
  `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  KEY `idx_role_status` (`role`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `wallet_account` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `balance` DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  `frozen_balance` DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  `total_recharged` DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  `total_earned` DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `wallet_transaction` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `biz_type` VARCHAR(40) NOT NULL,
  `biz_id` BIGINT DEFAULT NULL,
  `amount` DECIMAL(14,2) NOT NULL,
  `balance_after` DECIMAL(14,2) NOT NULL,
  `remark` VARCHAR(255) DEFAULT '',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_created` (`user_id`, `created_at` DESC),
  KEY `idx_biz` (`biz_type`, `biz_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `agent_info` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `seller_id` BIGINT NOT NULL,
  `owner_user_id` BIGINT NOT NULL,
  `name` VARCHAR(100) NOT NULL,
  `summary` VARCHAR(255) NOT NULL,
  `description` TEXT,
  `category` VARCHAR(40) NOT NULL,
  `tags` VARCHAR(255) DEFAULT '',
  `cover_url` VARCHAR(255) DEFAULT '',
  `runtime_type` VARCHAR(24) NOT NULL DEFAULT 'HOSTED',
  `visibility` VARCHAR(20) NOT NULL DEFAULT 'PUBLIC',
  `status` VARCHAR(24) NOT NULL DEFAULT 'PENDING_REVIEW',
  `audit_remark` VARCHAR(255) DEFAULT '',
  `system_prompt` TEXT,
  `welcome_message` VARCHAR(512) DEFAULT '',
  `model_name` VARCHAR(64) DEFAULT 'gpt-4o-mini',
  `temperature` DECIMAL(3,2) DEFAULT 0.70,
  `max_tokens` INT DEFAULT 2048,
  `external_api_url` VARCHAR(512) DEFAULT '',
  `external_api_key` VARCHAR(255) DEFAULT '',
  `external_protocol` VARCHAR(32) DEFAULT 'OPENAI_COMPATIBLE',
  `free_trial_count` INT NOT NULL DEFAULT 3,
  `price_per_call` DECIMAL(10,2) NOT NULL DEFAULT 2.00,
  `price_weekly` DECIMAL(10,2) NOT NULL DEFAULT 30.00,
  `price_monthly` DECIMAL(10,2) NOT NULL DEFAULT 99.00,
  `weekly_quota` INT NOT NULL DEFAULT 200,
  `monthly_quota` INT NOT NULL DEFAULT 1000,
  `call_count` BIGINT NOT NULL DEFAULT 0,
  `rental_count` INT NOT NULL DEFAULT 0,
  `rating_avg` DECIMAL(3,2) NOT NULL DEFAULT 5.00,
  `rating_count` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_market_filter` (`visibility`, `status`, `category`),
  KEY `idx_seller_id` (`seller_id`),
  KEY `idx_owner_user_id` (`owner_user_id`),
  KEY `idx_hot_sort` (`call_count` DESC, `rating_avg` DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `agent_knowledge_doc` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `agent_id` BIGINT NOT NULL,
  `file_name` VARCHAR(160) NOT NULL,
  `file_type` VARCHAR(20) NOT NULL,
  `char_count` INT NOT NULL DEFAULT 0,
  `chunk_count` INT NOT NULL DEFAULT 0,
  `status` VARCHAR(20) NOT NULL DEFAULT 'READY',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_id` (`agent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `agent_knowledge_chunk` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `agent_id` BIGINT NOT NULL,
  `doc_id` BIGINT NOT NULL,
  `chunk_index` INT NOT NULL,
  `content` TEXT NOT NULL,
  `embedding_blob` MEDIUMBLOB,
  `embedding_dim` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_doc` (`agent_id`, `doc_id`, `chunk_index`),
  FULLTEXT KEY `ft_chunk_content` (`content`) WITH PARSER ngram
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `agent_rental` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `agent_id` BIGINT NOT NULL,
  `buyer_id` BIGINT NOT NULL,
  `plan_type` VARCHAR(24) NOT NULL,
  `paid_amount` DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  `remaining_quota` INT NOT NULL DEFAULT 0,
  `expire_at` DATETIME DEFAULT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_buyer_agent_status` (`buyer_id`, `agent_id`, `status`),
  KEY `idx_expire_at` (`expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `agent_api_key` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `agent_id` BIGINT NOT NULL,
  `key_name` VARCHAR(64) NOT NULL,
  `api_key` VARCHAR(80) NOT NULL,
  `total_calls` BIGINT NOT NULL DEFAULT 0,
  `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  `last_used_at` DATETIME DEFAULT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_api_key` (`api_key`),
  KEY `idx_user_agent` (`user_id`, `agent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `chat_session` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `agent_id` BIGINT NOT NULL,
  `title` VARCHAR(120) NOT NULL DEFAULT '新对话',
  `is_sandbox` TINYINT NOT NULL DEFAULT 0,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_agent_updated` (`user_id`, `agent_id`, `updated_at` DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `chat_message` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `session_id` BIGINT NOT NULL,
  `user_id` BIGINT NOT NULL,
  `agent_id` BIGINT NOT NULL,
  `role` VARCHAR(20) NOT NULL,
  `content` MEDIUMTEXT NOT NULL,
  `billing_mode` VARCHAR(24) DEFAULT '',
  `cost_points` DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_session_id` (`session_id`, `id`),
  KEY `idx_user_agent_billing` (`user_id`, `agent_id`, `billing_mode`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `agent_review` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `agent_id` BIGINT NOT NULL,
  `user_id` BIGINT NOT NULL,
  `rating` INT NOT NULL,
  `content` VARCHAR(500) NOT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_created` (`agent_id`, `created_at` DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `custom_demand` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `buyer_id` BIGINT NOT NULL,
  `title` VARCHAR(120) NOT NULL,
  `description` TEXT NOT NULL,
  `category` VARCHAR(40) NOT NULL,
  `budget_min` DECIMAL(12,2) NOT NULL,
  `budget_max` DECIMAL(12,2) NOT NULL,
  `delivery_days` INT NOT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'OPEN',
  `bid_count` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_status_category` (`status`, `category`),
  KEY `idx_buyer_id` (`buyer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `custom_bid` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `demand_id` BIGINT NOT NULL,
  `seller_id` BIGINT NOT NULL,
  `quote_price` DECIMAL(12,2) NOT NULL,
  `delivery_days` INT NOT NULL,
  `proposal` TEXT NOT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_demand_seller` (`demand_id`, `seller_id`),
  KEY `idx_seller_id` (`seller_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `custom_order` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_no` VARCHAR(40) NOT NULL,
  `source_type` VARCHAR(20) NOT NULL,
  `demand_id` BIGINT DEFAULT NULL,
  `bid_id` BIGINT DEFAULT NULL,
  `buyer_id` BIGINT NOT NULL,
  `seller_id` BIGINT NOT NULL,
  `title` VARCHAR(120) NOT NULL,
  `requirement` TEXT NOT NULL,
  `escrow_amount` DECIMAL(12,2) NOT NULL,
  `platform_fee` DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  `delivery_days` INT NOT NULL,
  `delivered_agent_id` BIGINT DEFAULT NULL,
  `delivery_note` VARCHAR(512) DEFAULT '',
  `transfer_ownership` TINYINT NOT NULL DEFAULT 1,
  `status` VARCHAR(24) NOT NULL,
  `dispute_reason` VARCHAR(512) DEFAULT '',
  `arbitration_result` VARCHAR(512) DEFAULT '',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_buyer_status` (`buyer_id`, `status`),
  KEY `idx_seller_status` (`seller_id`, `status`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `custom_order_message` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `target_type` VARCHAR(20) NOT NULL,
  `target_id` BIGINT NOT NULL,
  `sender_id` BIGINT NOT NULL,
  `receiver_id` BIGINT NOT NULL,
  `content` TEXT NOT NULL,
  `is_read` TINYINT NOT NULL DEFAULT 0,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_target` (`target_type`, `target_id`, `id`),
  KEY `idx_receiver_unread` (`receiver_id`, `is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `platform_config` (
  `config_key` VARCHAR(64) NOT NULL,
  `config_value` VARCHAR(1024) DEFAULT '',
  `description` VARCHAR(255) DEFAULT '',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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

SET FOREIGN_KEY_CHECKS = 1;
