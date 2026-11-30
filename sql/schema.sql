-- CampusEvent 建表脚本（MVP）
-- 对应 docs/data-model.md §2
-- 注意：本脚本会 DROP 三张表后重建，仅用于本地开发库，不要在有数据的库上执行。
--
-- 必须显式声明字符集：Docker 入口脚本里的 mysql 客户端在 POSIX locale 下会回落到
-- latin1，导致中文注释与数据被双重编码写入。

SET NAMES utf8mb4;

CREATE DATABASE IF NOT EXISTS campusevent
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE campusevent;

DROP TABLE IF EXISTS tb_registration;
DROP TABLE IF EXISTS tb_activity;
DROP TABLE IF EXISTS tb_user;

-- 2.1 用户与组织者共用，用 role 区分
CREATE TABLE tb_user (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    phone       VARCHAR(20)     NOT NULL                COMMENT '手机号，登录凭证',
    password    VARCHAR(64)     NOT NULL                COMMENT 'BCrypt 加密后的密码',
    nickname    VARCHAR(32)     NOT NULL                COMMENT '昵称，仅展示，不唯一',
    role        TINYINT         NOT NULL DEFAULT 0      COMMENT '0 用户 / 1 组织者',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_phone (phone)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '用户';

-- 2.2 活动。MVP 阶段 total_quota 恒为 NULL
CREATE TABLE tb_activity (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    organizer_id    BIGINT UNSIGNED NOT NULL                COMMENT '组织者用户 id',
    title           VARCHAR(64)     NOT NULL                COMMENT '活动标题',
    description     VARCHAR(512)    NOT NULL DEFAULT ''     COMMENT '活动说明，含具体时间与地点',
    cover_url       VARCHAR(255)    NOT NULL DEFAULT ''     COMMENT '封面图 URL',
    notice          VARCHAR(512)    NOT NULL DEFAULT ''     COMMENT '最新公告',
    total_quota     INT             DEFAULT NULL            COMMENT '总名额，NULL 表示不限',
    sign_start_time DATETIME        NOT NULL                COMMENT '报名开始时间',
    sign_deadline   DATETIME        NOT NULL                COMMENT '报名结束时间',
    start_time      DATETIME        NOT NULL                COMMENT '活动开始时间',
    end_time        DATETIME        NOT NULL                COMMENT '活动结束时间',
    status          TINYINT         NOT NULL DEFAULT 0      COMMENT '0 已发布 / 1 已下架',
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_status_start (status, start_time),
    KEY idx_organizer (organizer_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '活动';

-- 2.3 报名。一人一活动仅一条
CREATE TABLE tb_registration (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id BIGINT UNSIGNED NOT NULL                COMMENT '活动 id',
    user_id     BIGINT UNSIGNED NOT NULL                COMMENT '报名用户 id',
    real_name   VARCHAR(32)     NOT NULL                COMMENT '真实姓名',
    student_no  VARCHAR(32)     NOT NULL                COMMENT '学号',
    phone       VARCHAR(20)     NOT NULL                COMMENT '报名手机号，报名时取自账号，不接受客户端传入',
    remark      VARCHAR(200)    NOT NULL DEFAULT ''     COMMENT '备注',
    status      TINYINT         NOT NULL DEFAULT 0      COMMENT '0 已报名 / 1 已取消',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_activity_user (activity_id, user_id),
    KEY idx_user_created (user_id, created_at),
    KEY idx_activity_status (activity_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '报名';
