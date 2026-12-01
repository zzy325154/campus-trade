-- 校园二手物品交易平台 建表脚本
-- MySQL 8.0 / utf8mb4

CREATE TABLE IF NOT EXISTS t_user (
    id                 BIGINT       PRIMARY KEY AUTO_INCREMENT,
    username           VARCHAR(32)  NOT NULL COMMENT '登录名',
    password_hash      VARCHAR(100) NOT NULL COMMENT 'BCrypt 哈希',
    nickname           VARCHAR(32)  NOT NULL,
    avatar             VARCHAR(255) DEFAULT NULL,
    school             VARCHAR(64)  DEFAULT NULL,
    campus             VARCHAR(64)  DEFAULT NULL COMMENT '校区',
    phone              VARCHAR(20)  DEFAULT NULL,
    real_name_verified TINYINT      NOT NULL DEFAULT 0 COMMENT '0未认证 1已认证',
    credit_score       INT          NOT NULL DEFAULT 100 COMMENT '信用分 0-150',
    status             TINYINT      NOT NULL DEFAULT 1 COMMENT '1正常 0封禁',
    role               TINYINT      NOT NULL DEFAULT 0 COMMENT '0学生 1管理员',
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_username (username),
    KEY idx_credit (credit_score)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='用户';

CREATE TABLE IF NOT EXISTS t_category (
    id        INT         PRIMARY KEY AUTO_INCREMENT,
    name      VARCHAR(32) NOT NULL,
    parent_id INT         NOT NULL DEFAULT 0,
    sort      INT         NOT NULL DEFAULT 0,
    KEY idx_parent (parent_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='商品分类';

CREATE TABLE IF NOT EXISTS t_product (
    id              BIGINT        PRIMARY KEY AUTO_INCREMENT,
    seller_id       BIGINT        NOT NULL,
    category_id     INT           NOT NULL,
    title           VARCHAR(100)  NOT NULL,
    description     TEXT,
    price           DECIMAL(10, 2) NOT NULL,
    original_price  DECIMAL(10, 2) DEFAULT NULL,
    condition_level TINYINT       DEFAULT NULL COMMENT '成色 1-5',
    campus          VARCHAR(64)   DEFAULT NULL,
    trade_location  VARCHAR(128)  DEFAULT NULL,
    stock           INT           NOT NULL DEFAULT 1 COMMENT '库存，二手通常 1 件',
    status          TINYINT       NOT NULL DEFAULT 0 COMMENT '0在售 1已预订 2已售 3下架',
    version         INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    view_count      INT           NOT NULL DEFAULT 0,
    favorite_count  INT           NOT NULL DEFAULT 0,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_cat_status (category_id, status),
    KEY idx_seller (seller_id, status),
    KEY idx_status_created (status, created_at),
    KEY idx_price (price)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='商品';

CREATE TABLE IF NOT EXISTS t_product_image (
    id         BIGINT       PRIMARY KEY AUTO_INCREMENT,
    product_id BIGINT       NOT NULL,
    url        VARCHAR(255) NOT NULL,
    sort       INT          NOT NULL DEFAULT 0,
    KEY idx_product (product_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='商品图片';

CREATE TABLE IF NOT EXISTS t_order (
    id               BIGINT        PRIMARY KEY AUTO_INCREMENT,
    order_no         VARCHAR(32)   NOT NULL,
    buyer_id         BIGINT        NOT NULL,
    seller_id        BIGINT        NOT NULL,
    product_id       BIGINT        NOT NULL,
    amount           DECIMAL(10, 2) NOT NULL,
    status           TINYINT       NOT NULL DEFAULT 0 COMMENT '0待交易 1已完成 2已取消',
    idempotent_token VARCHAR(64)   DEFAULT NULL COMMENT '客户端下单幂等令牌',
    version          INT           NOT NULL DEFAULT 0,
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at      DATETIME      DEFAULT NULL,
    canceled_at      DATETIME      DEFAULT NULL,
    cancel_reason    VARCHAR(128)  DEFAULT NULL,
    UNIQUE KEY uk_order_no (order_no),
    UNIQUE KEY uk_token (idempotent_token),
    KEY idx_buyer (buyer_id, status),
    KEY idx_seller (seller_id, status),
    KEY idx_product (product_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='订单';

CREATE TABLE IF NOT EXISTS t_review (
    id          BIGINT       PRIMARY KEY AUTO_INCREMENT,
    order_id    BIGINT       NOT NULL,
    reviewer_id BIGINT       NOT NULL,
    reviewee_id BIGINT       NOT NULL,
    rating      TINYINT      NOT NULL COMMENT '1-5 星',
    content     VARCHAR(500) DEFAULT NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_order_reviewer (order_id, reviewer_id),
    KEY idx_reviewee (reviewee_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='评价';

CREATE TABLE IF NOT EXISTS t_credit_log (
    id         BIGINT      PRIMARY KEY AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL,
    delta      INT         NOT NULL COMMENT '本次变动',
    reason     VARCHAR(64) NOT NULL,
    balance    INT         NOT NULL COMMENT '变动后余额',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_user_created (user_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='信用分变更流水';

CREATE TABLE IF NOT EXISTS t_favorite (
    id         BIGINT   PRIMARY KEY AUTO_INCREMENT,
    user_id    BIGINT   NOT NULL,
    product_id BIGINT   NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_product (user_id, product_id),
    KEY idx_product (product_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='收藏';

CREATE TABLE IF NOT EXISTS t_report (
    id          BIGINT       PRIMARY KEY AUTO_INCREMENT,
    reporter_id BIGINT       NOT NULL,
    target_type TINYINT      NOT NULL COMMENT '1商品 2用户',
    target_id   BIGINT       NOT NULL,
    reason      VARCHAR(255) NOT NULL,
    status      TINYINT      NOT NULL DEFAULT 0 COMMENT '0待处理 1成立 2驳回',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_target (target_type, target_id),
    KEY idx_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='举报审核';

CREATE TABLE IF NOT EXISTS t_message (
    id              BIGINT   PRIMARY KEY AUTO_INCREMENT,
    conversation_id VARCHAR(64) NOT NULL COMMENT '会话 id，两端用户 id 排序拼接',
    from_user_id    BIGINT   NOT NULL,
    to_user_id      BIGINT   NOT NULL,
    product_id      BIGINT   DEFAULT NULL,
    content         VARCHAR(1000) NOT NULL,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_conv_created (conversation_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='站内消息';

CREATE TABLE IF NOT EXISTS t_image_recognition (
    id              BIGINT       PRIMARY KEY AUTO_INCREMENT,
    product_id      BIGINT       DEFAULT NULL,
    image_url       VARCHAR(255) NOT NULL,
    top1_category   VARCHAR(32)  NOT NULL,
    top1_confidence DECIMAL(5, 4) NOT NULL,
    top3_json       JSON         DEFAULT NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_product (product_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='图像分类识别记录';

CREATE TABLE IF NOT EXISTS t_sys_log (
    id         BIGINT      PRIMARY KEY AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL COMMENT '操作人',
    action     VARCHAR(64) NOT NULL COMMENT '操作类型',
    detail     VARCHAR(500) DEFAULT NULL,
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_user_created (user_id, created_at),
    KEY idx_created (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='系统操作日志';
