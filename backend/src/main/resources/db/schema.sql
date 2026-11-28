-- 食光 v2 表结构
-- 规范：sg_ 前缀、InnoDB、utf8mb4、逻辑删除、乐观锁、审计时间、字段注释
CREATE TABLE IF NOT EXISTS sg_user (
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    username      VARCHAR(32)     NOT NULL COMMENT '登录名',
    password_hash VARCHAR(100)    NOT NULL COMMENT 'BCrypt 密码',
    nickname      VARCHAR(32)     NOT NULL COMMENT '昵称',
    avatar_url    VARCHAR(255)    NULL COMMENT '头像地址',
    version       INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '乐观锁',
    deleted       TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    created_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户';

CREATE TABLE IF NOT EXISTS sg_merchant (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    owner_id   BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '归属用户，0为系统',
    name       VARCHAR(60)     NOT NULL COMMENT '商户名',
    type       VARCHAR(16)     NOT NULL DEFAULT 'CANTEEN' COMMENT 'CANTEEN/DINE_IN/TAKEOUT/SHOP',
    location   VARCHAR(120)    NULL COMMENT '地点',
    note       VARCHAR(200)    NULL COMMENT '备注',
    enabled    TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否启用',
    version    INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '乐观锁',
    deleted    TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_merchant_owner (owner_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商户';

CREATE TABLE IF NOT EXISTS sg_food (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    merchant_id BIGINT UNSIGNED NOT NULL COMMENT '商户ID',
    owner_id    BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '归属用户，0为系统',
    name        VARCHAR(60)     NOT NULL COMMENT '菜品名',
    kind        VARCHAR(8)      NOT NULL DEFAULT 'SINGLE' COMMENT 'COMBO套餐/SINGLE单品',
    meal_types  VARCHAR(20)     NOT NULL DEFAULT '2,3' COMMENT '餐次 1早2午3晚4加餐',
    base_price  DECIMAL(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '基础价（元）',
    tags        VARCHAR(120)    NULL COMMENT '标签，逗号分隔',
    description VARCHAR(200)    NULL COMMENT '描述',
    enabled     TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否启用',
    version     INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '乐观锁',
    deleted     TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_food_merchant (merchant_id, deleted),
    KEY idx_food_owner (owner_id, deleted),
    KEY idx_food_kind (kind, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='菜品';

CREATE TABLE IF NOT EXISTS sg_food_option (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    food_id     BIGINT UNSIGNED NOT NULL COMMENT '菜品ID',
    kind        VARCHAR(12)     NOT NULL DEFAULT 'FLAVOR' COMMENT 'FLAVOR口味/COMPONENT组成',
    name        VARCHAR(40)     NOT NULL COMMENT '选项名',
    price_delta DECIMAL(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '加价（元）',
    sort_no     INT             NOT NULL DEFAULT 0 COMMENT '排序',
    deleted     TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_option_food (food_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='菜品选项';

CREATE TABLE IF NOT EXISTS sg_meal_record (
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id        BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    merchant_id    BIGINT UNSIGNED NULL COMMENT '商户ID',
    merchant_name  VARCHAR(60)     NOT NULL COMMENT '商户名快照',
    food_id        BIGINT UNSIGNED NULL COMMENT '菜品ID',
    food_name      VARCHAR(60)     NOT NULL COMMENT '菜品名快照',
    food_kind      VARCHAR(8)      NOT NULL DEFAULT 'SINGLE' COMMENT '套餐/单品快照',
    option_summary VARCHAR(200)    NULL COMMENT '口味/组合快照',
    meal_type      TINYINT UNSIGNED NOT NULL DEFAULT 2 COMMENT '1早2午3晚4加餐',
    amount         DECIMAL(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '金额（元）',
    rating         TINYINT UNSIGNED NULL COMMENT '评分1-5',
    note           VARCHAR(200)    NULL COMMENT '备注',
    client_token   VARCHAR(64)     NULL COMMENT '幂等令牌',
    version        INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '乐观锁',
    deleted        TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    eaten_at       DATETIME        NOT NULL COMMENT '用餐时间',
    created_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_meal_client (user_id, client_token),
    KEY idx_meal_user_time (user_id, deleted, eaten_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='吃饭记录';

CREATE TABLE IF NOT EXISTS sg_dict_item (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    owner_id   BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '归属用户，0为系统',
    kind       VARCHAR(16)     NOT NULL COMMENT 'TAG/FLAVOR/COMBO_TYPE',
    label      VARCHAR(40)     NOT NULL COMMENT '字典值',
    sort_no    INT             NOT NULL DEFAULT 0 COMMENT '排序',
    deleted    TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_dict_owner_kind (owner_id, kind, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典';

CREATE TABLE IF NOT EXISTS sg_user_theme (
    user_id        BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    preset         VARCHAR(24)     NOT NULL DEFAULT 'warm' COMMENT '预设主题',
    style          VARCHAR(12)     NOT NULL DEFAULT 'soft' COMMENT 'soft/minimal/bold',
    primary_color  VARCHAR(16)     NOT NULL DEFAULT '#A9542F' COMMENT '主色',
    accent_color   VARCHAR(16)     NOT NULL DEFAULT '#B8894B' COMMENT '辅色',
    background_url VARCHAR(255)    NULL COMMENT '背景图',
    version        INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '乐观锁',
    created_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户主题';

CREATE TABLE IF NOT EXISTS sg_user_setting (
    user_id            BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    show_week_spending TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否展示本周花费',
    weekly_budget      DECIMAL(10, 2) NULL COMMENT '周预算（元）',
    province           VARCHAR(32)     NOT NULL DEFAULT '四川' COMMENT '省份',
    city               VARCHAR(32)     NOT NULL DEFAULT '成都' COMMENT '城市',
    chat_context_limit INT UNSIGNED    NOT NULL DEFAULT 400000 COMMENT '聊天上下文限额（字符）',
    agent_allow_add    TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT 'AI 可新增菜品与商户',
    agent_allow_update TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT 'AI 可修改菜品与商户',
    agent_allow_delete TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT 'AI 可删除菜品与商户',
    version            INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '乐观锁',
    created_at         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户设置';

CREATE TABLE IF NOT EXISTS sg_chat_conversation (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id    BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    title      VARCHAR(60)     NOT NULL DEFAULT '新的对话' COMMENT '标题',
    version    INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '乐观锁',
    deleted    TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_conv_user (user_id, deleted, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='对话';

CREATE TABLE IF NOT EXISTS sg_chat_message (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    conversation_id BIGINT UNSIGNED NOT NULL COMMENT '对话ID',
    role            VARCHAR(16)     NOT NULL COMMENT 'user/assistant/system',
    content         TEXT            NOT NULL COMMENT '内容',
    deleted         TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_msg_conv (conversation_id, deleted, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='对话消息';

CREATE TABLE IF NOT EXISTS sg_feed_item (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    feed_date  DATE            NOT NULL COMMENT '内容日期',
    category   VARCHAR(16)     NOT NULL DEFAULT '灵感' COMMENT '分类',
    title      VARCHAR(40)     NOT NULL COMMENT '标题',
    content    VARCHAR(300)    NOT NULL COMMENT '正文',
    source     VARCHAR(60)     NULL COMMENT '来源',
    sort_no    INT             NOT NULL DEFAULT 0 COMMENT '排序',
    created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_feed_date_title (feed_date, title)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='每日内容';

CREATE TABLE IF NOT EXISTS sg_intent_route (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    route_code      VARCHAR(32)     NOT NULL COMMENT '意图编码',
    route_name      VARCHAR(40)     NOT NULL COMMENT '意图名称',
    match_type      VARCHAR(12)     NOT NULL DEFAULT 'KEYWORD' COMMENT 'KEYWORD/REGEX/LLM',
    keywords        VARCHAR(255)    NULL COMMENT '关键词，逗号分隔',
    action          VARCHAR(32)     NOT NULL COMMENT '处理动作',
    tools           VARCHAR(200)    NULL COMMENT '允许工具',
    prompt_template TEXT            NULL COMMENT '提示词模板',
    priority        INT             NOT NULL DEFAULT 0 COMMENT '优先级',
    enabled         TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '启用',
    version         INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '乐观锁',
    deleted         TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_route_code (route_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='意图路由';

CREATE TABLE IF NOT EXISTS sg_agent_run (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id         BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    conversation_id BIGINT UNSIGNED NULL COMMENT '对话ID',
    route_code      VARCHAR(32)     NULL COMMENT '命中的意图',
    matched_by      VARCHAR(16)     NULL COMMENT 'KEYWORD/LLM/FALLBACK',
    message         VARCHAR(500)    NULL COMMENT '用户输入',
    latency_ms      INT             NULL COMMENT '耗时',
    success         TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '成功',
    error_msg       VARCHAR(300)    NULL COMMENT '错误',
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_run_user_time (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='智能体运行日志';

-- 增量列：MySQL 不支持 ADD COLUMN IF NOT EXISTS，先查 information_schema 再执行。
SET @has_chat_context_limit := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'sg_user_setting'
      AND COLUMN_NAME = 'chat_context_limit'
);
SET @add_chat_context_limit := IF(@has_chat_context_limit = 0,
    'ALTER TABLE sg_user_setting ADD COLUMN chat_context_limit INT UNSIGNED NOT NULL DEFAULT 400000 COMMENT ''聊天上下文限额（字符）'' AFTER city',
    'SELECT 1');
PREPARE add_chat_context_limit_stmt FROM @add_chat_context_limit;
EXECUTE add_chat_context_limit_stmt;
DEALLOCATE PREPARE add_chat_context_limit_stmt;

SET @has_agent_allow_add := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'sg_user_setting'
      AND COLUMN_NAME = 'agent_allow_add'
);
SET @add_agent_allow_add := IF(@has_agent_allow_add = 0,
    'ALTER TABLE sg_user_setting ADD COLUMN agent_allow_add TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT ''AI 可新增菜品与商户'' AFTER chat_context_limit',
    'SELECT 1');
PREPARE add_agent_allow_add_stmt FROM @add_agent_allow_add;
EXECUTE add_agent_allow_add_stmt;
DEALLOCATE PREPARE add_agent_allow_add_stmt;

SET @has_agent_allow_update := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'sg_user_setting'
      AND COLUMN_NAME = 'agent_allow_update'
);
SET @add_agent_allow_update := IF(@has_agent_allow_update = 0,
    'ALTER TABLE sg_user_setting ADD COLUMN agent_allow_update TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT ''AI 可修改菜品与商户'' AFTER agent_allow_add',
    'SELECT 1');
PREPARE add_agent_allow_update_stmt FROM @add_agent_allow_update;
EXECUTE add_agent_allow_update_stmt;
DEALLOCATE PREPARE add_agent_allow_update_stmt;

SET @has_agent_allow_delete := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'sg_user_setting'
      AND COLUMN_NAME = 'agent_allow_delete'
);
SET @add_agent_allow_delete := IF(@has_agent_allow_delete = 0,
    'ALTER TABLE sg_user_setting ADD COLUMN agent_allow_delete TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT ''AI 可删除菜品与商户'' AFTER agent_allow_update',
    'SELECT 1');
PREPARE add_agent_allow_delete_stmt FROM @add_agent_allow_delete;
EXECUTE add_agent_allow_delete_stmt;
DEALLOCATE PREPARE add_agent_allow_delete_stmt;
