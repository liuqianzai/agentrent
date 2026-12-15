USE `agent_rent`;

SET NAMES utf8mb4;

-- 1. 平台基础配置
INSERT INTO `platform_config` (`config_key`, `config_value`, `description`) VALUES
('platformFeeRate', '0.10', '平台交易抽成比例（0.10 表示 10%）'),
('llmMode', 'MOCK', '大模型运行模式：MOCK（演示降级）或 LIVE（真实接口）'),
('llmBaseUrl', 'https://api.openai.com/v1', 'OpenAI 兼容大模型网关 BaseURL'),
('llmApiKey', '', '大模型网关 API Key（LIVE 模式必填）'),
('llmDefaultModel', 'gpt-4o-mini', '默认推理模型名称'),
('embeddingBaseUrl', '', '向量模型 BaseURL（留空则复用 llmBaseUrl）'),
('embeddingApiKey', '', '向量模型 API Key（留空则复用 llmApiKey）'),
('embeddingModel', 'text-embedding-3-small', '向量模型名称'),
('directOrderAcceptTimeoutHours', '48', '定向定制委托卖家超时未接单自动退款小时数'),
('deliveryAutoConfirmDays', '7', '定制交付后买家超时未验收自动确认放款天数'),
('blockedKeywords', '', '对话输入内容安全拦截关键词（逗号分隔）')
ON DUPLICATE KEY UPDATE `description` = VALUES(`description`);

-- 2. 演示账号（密码均为 123456）
INSERT IGNORE INTO `sys_user` (`id`, `username`, `password_hash`, `nickname`, `avatar_url`, `bio`, `skills`, `role`, `status`) VALUES
(1, 'admin', '$2a$10$FZrIxb4h2oOHPmkfuD0js.9VC21Ml2PLbttxh2OSgnYZHUhMzU9Wu', '平台管理员', '', 'AgentRent 平台审核与风控运营官', '平台治理,纠纷仲裁', 'ADMIN', 'ACTIVE'),
(2, 'seller_lin', '$2a$10$FZrIxb4h2oOHPmkfuD0js.9VC21Ml2PLbttxh2OSgnYZHUhMzU9Wu', '林工坊 AI', '', '专注企业法务、跨境电商客服与研发提效智能体定制，支持 Dify / Coze / RAG 私有部署。', 'Prompt工程,知识库RAG,Dify工作流,Java网关', 'USER', 'ACTIVE'),
(3, 'buyer_chen', '$2a$10$FZrIxb4h2oOHPmkfuD0js.9VC21Ml2PLbttxh2OSgnYZHUhMzU9Wu', '陈先生（电商运营）', '', '独立站运营负责人，持续寻找客服自动化与选品分析智能体。', '跨境运营,选品分析', 'USER', 'ACTIVE');

INSERT IGNORE INTO `wallet_account` (`user_id`, `balance`, `frozen_balance`, `total_recharged`, `total_earned`) VALUES
(1, 10000.00, 0.00, 10000.00, 0.00),
(2, 1200.00, 0.00, 1000.00, 200.00),
(3, 5000.00, 0.00, 5000.00, 0.00);

-- 3. 预置集市智能体（3 个托管型 + 1 个外部 API 代理型）
INSERT IGNORE INTO `agent_info` (
  `id`, `seller_id`, `owner_user_id`, `name`, `summary`, `description`, `category`, `tags`,
  `runtime_type`, `visibility`, `status`, `system_prompt`, `welcome_message`, `model_name`,
  `temperature`, `max_tokens`, `external_api_url`, `external_api_key`, `external_protocol`,
  `free_trial_count`, `price_per_call`, `price_weekly`, `price_monthly`, `weekly_quota`, `monthly_quota`,
  `call_count`, `rental_count`, `rating_avg`, `rating_count`
) VALUES
(1, 2, 2, '电商售后金牌客服官', '精通退换货规则、发票开具与物流安抚，内置官方售后知识库开箱即用。',
 '适用于淘宝、抖音、独立站等电商场景的智能客服助手。已挂载标准化售后政策、7天无理由退货、运费险理赔与开票指引片段，支持多轮情绪安抚与话术输出。',
 '客服运营', '电商,售后,知识库RAG', 'HOSTED', 'PUBLIC', 'PUBLISHED',
 '你是一位专业、有同理心的电商金牌售后客服专家。请严格依据知识库中的售后条款回答买家问题，语气礼貌克制，给出明确操作步骤。',
 '你好！我是电商售后金牌客服官，你可以向我咨询退换货政策、运费险赔付或发票开具流程。',
 'gpt-4o-mini', 0.50, 2048, '', '', 'OPENAI_COMPATIBLE',
 5, 2.00, 29.00, 89.00, 300, 1500, 186, 24, 4.90, 12),

(2, 2, 2, '合同风险审查顾问', '快速识别劳动合同、软件外包及采购协议中的隐藏违约与知识产权陷阱。',
 '面向中小企业与自由职业者的合同初审助手，支持逐条拆解甲方霸王条款、付款账期风险、违约金上限及源代码归属漏洞。',
 '法务合规', '合同审核,法务,风险识别', 'HOSTED', 'PUBLIC', 'PUBLISHED',
 '你是一位资深企业法务顾问，擅长审查商业合同与技术外包协议。请按【风险等级】【条款问题】【修改建议】三段式结构输出审查结论。',
 '你好！请把需要审查的合同条款粘贴给我，我将为你标注潜在风险并给出可落地的修改建议。',
 'gpt-4o-mini', 0.30, 2048, '', '', 'OPENAI_COMPATIBLE',
 3, 5.00, 59.00, 188.00, 150, 800, 94, 15, 4.85, 8),

(3, 2, 2, 'SpringBoot 架构重构助手', '专注代码坏味道诊断、SQL 索引调优与前后端驼峰契约检查。',
 '帮助后端开发团队快速审查 Controller 过度防御、冗余字段别名、慢 SQL 嵌套子查询以及 RESTful 接口规范问题。',
 '编程研发', 'Java,SQL优化,代码审查', 'HOSTED', 'PUBLIC', 'PUBLISHED',
 '你是一位严谨的 Java 资深架构师。重点检查代码是否简洁高效、避免过度防御、SQL 是否命中索引、接口是否严格遵循单一 RESTful 动词。',
 '你好，我是 SpringBoot 架构重构助手，把你的 Java 类或 SQL 发给我即可开始诊断。',
 'gpt-4o-mini', 0.20, 2048, '', '', 'OPENAI_COMPATIBLE',
 3, 3.00, 39.00, 129.00, 200, 1000, 142, 19, 4.95, 10),

(4, 2, 2, '跨境选品趋势工作流（外部网关）', '通过加密网关转发卖家自建工作流引擎，实时输出选品利润测算与竞品关键词拆解。',
 '卖家在外部部署的选品分析工作流服务，平台通过黑盒网关进行鉴权、限流与按次分账保护，买家可直接 Web 使用或生成 API Key 接入 ERP。',
 '商业分析', '外部API,跨境电商,选品', 'EXTERNAL_API', 'PUBLIC', 'PUBLISHED',
 '', '你好！跨境选品趋势工作流已就绪，请告诉我你想调研的品类和目标站点。',
 'workflow-v1', 0.70, 2048, 'mock://external-workflow/crossborder', 'demo-secret-hidden', 'OPENAI_COMPATIBLE',
 2, 4.00, 49.00, 159.00, 180, 900, 67, 9, 4.80, 5);

-- 4. 预置知识库文档与切片（对应智能体 1：电商售后金牌客服官）
INSERT IGNORE INTO `agent_knowledge_doc` (`id`, `agent_id`, `file_name`, `file_type`, `char_count`, `chunk_count`, `status`) VALUES
(1, 1, '电商售后服务标准手册_v2.md', 'MD', 340, 3, 'READY');

INSERT IGNORE INTO `agent_knowledge_chunk` (`id`, `agent_id`, `doc_id`, `chunk_index`, `content`, `embedding_dim`) VALUES
(1, 1, 1, 1, '【7天无理由退货规则】买家签收商品之日起 7 天内，在商品吊牌完整、不影响二次销售的前提下，支持无理由退货退款；生鲜食品、定制刻字类商品除外。', 0),
(2, 1, 1, 2, '【运费险与破损赔付】若商品带有运费险标签，退货寄回后系统将在退款完成 72 小时内自动理赔首重运费；运输途中破损请买家在 48 小时内提供外包装及面单照片，支持免费补发或全额退款。', 0),
(3, 1, 1, 3, '【电子发票开具规范】订单确认收货后，买家可在订单详情页点击申请开票，填写抬头与税号后 24 小时内自动发送至预留邮箱，支持个人普票与企业增值税专用发票。', 0);

-- 5. 预置定制需求与投标示例
INSERT IGNORE INTO `custom_demand` (`id`, `buyer_id`, `title`, `description`, `category`, `budget_min`, `budget_max`, `delivery_days`, `status`, `bid_count`) VALUES
(1, 3, '定制私域微信社群自动答疑与线索提取智能体',
 '希望定制一个面向教育培训行业的私域运营智能体：1）导入我们的课程价目表和常见 FAQ；2）自动回答学员关于试听课、分期付款和上课时间的问题；3）提取意向学员微信号与需求标签输出 JSON。需要支持平台 API Key 接入。',
 '客服运营', 300.00, 800.00, 5, 'OPEN', 1),
(2, 3, 'TikTok 短视频爆款脚本生成器（带品类知识库）',
 '需要针对家居小百货品类定制短视频脚本智能体，能根据商品卖点自动生成前 3 秒黄金钩子、痛点对比、场景演示和口播 CTA，支持输出分镜表格。',
 '营销文案', 200.00, 500.00, 3, 'OPEN', 0);

INSERT IGNORE INTO `custom_bid` (`id`, `demand_id`, `seller_id`, `quote_price`, `delivery_days`, `proposal`, `status`) VALUES
(1, 1, 2, 480.00, 4, '我已完成过 3 套教培行业 RAG 客服智能体交付。方案包含：1）结构化拆解贵司课程价目表与退费规则入库；2）设计双阶段 Prompt 保证回答准确率与 JSON 线索提取稳定性；3）交付私有智能体并支持在平台沙盒实测验收与一键移交归属权。', 'PENDING');

-- 6. 预置托管智能体 HTTP 工具扩展示例
INSERT IGNORE INTO `agent_tool` (`id`, `agent_id`, `name`, `description`, `endpoint_url`, `http_method`, `auth_header`, `trigger_keywords`, `enabled`) VALUES
(1, 1, '物流时效查询工具', '根据买家咨询的物流或运费问题返回实时时效参考', 'mock://tool/shipping-eta', 'POST', '', '物流,运费,时效,快递', 1);
