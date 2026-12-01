# CampusEvent 数据模型（MVP）

> 版本：v0.1
> 说明：本文档定义 MVP 阶段的表结构、索引、Redis key 与状态机。产品规则见 `mvp.md`，技术栈与编码规范见 `conventions.md`。

---

## 1. 表清单

| 表 | 说明 |
| --- | --- |
| `tb_user` | 用户与组织者共用，用 role 区分 |
| `tb_activity` | 活动 |
| `tb_registration` | 报名记录，一人一活动仅一条 |

字符集统一 `utf8mb4`，引擎统一 `InnoDB`，主键统一 `BIGINT UNSIGNED AUTO_INCREMENT`。

---

## 2. 表结构

### 2.1 tb_user

```sql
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
```

### 2.2 tb_activity

```sql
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
```

### 2.3 tb_registration

```sql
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
```

---

## 3. 索引说明

| 表 | 索引 | 支撑的查询 |
| --- | --- | --- |
| tb_user | `uk_phone` | 登录、注册查重 |
| tb_activity | `idx_status_start` | 活动列表：`WHERE status=0 AND end_time>=now() ORDER BY start_time`（status 等值 + start_time 排序走索引，end_time 回表过滤） |
| tb_activity | `idx_organizer` | 我的活动：`WHERE organizer_id=?` |
| tb_registration | `uk_activity_user` | 一人一活动唯一，兜底重复报名 |
| tb_registration | `idx_user_created` | 我的报名：`WHERE user_id=? ORDER BY created_at DESC` |
| tb_registration | `idx_activity_status` | 报名名单：`WHERE activity_id=? AND status=0` |

`uk_activity_user` 是唯一索引，同时承担“防重复报名”的最后一道防线。应用层先查后插，并发下仍可能冲突，靠它兜底。

---

## 4. Redis key（MVP）

MVP 只用 Redis 存登录 token，不涉及缓存与名额。

| key | 类型 | 值 | TTL |
| --- | --- | --- | --- |
| `login:token:{token}` | String | `userId:role`，如 `3:0` | 30 分钟，每次访问刷新 |

`role` 一并缓存在这里，拦截器就不必每个请求回表查一次。代价是改角色要等重新登录（或手动删 key）才生效；本项目组织者账号由初始化脚本预置、不做变更，可以接受。

后续阶段会新增名额、活动详情缓存、幂等键等 key，届时在本节追加。

---

## 5. 状态机

### 5.1 活动

```
已发布(0) ──下架──> 已下架(1)
```

- 下架不可逆（MVP），要重新发布只能新建活动。
- “已结束”不落状态，用 `end_time <= now()` 判断。已结束的活动仍可查看详情，只是不再出现在列表中。
- MVP 不做任何删除：已结束、已下架的活动均保留，靠状态与时间过滤，报名记录不产生孤儿。

### 5.2 报名

```
已报名(0) ──取消──> 已取消(1)
已取消(1) ──重新报名──> 已报名(0)
```

- 复用同一条记录，不新增行。
- 状态更新必须带状态条件，防并发覆盖：

```sql
UPDATE tb_registration
SET status = 1, updated_at = NOW()
WHERE id = ? AND status = 0;
```

影响行数为 0 说明状态已被改过，按幂等处理。

---

## 6. 一致性约定

| 场景 | 做法 |
| --- | --- |
| 重复报名 | 先查 `uk_activity_user`，再插入；并发冲突时捕获唯一索引异常，转「已报名」 |
| 取消 / 重新报名 | 带 `status` 条件的 UPDATE，影响行数为 0 视为已处理 |
| 活动编辑 | 只更新允许的字段，`sign_start_time`、`sign_deadline` 不参与更新 |
| 时间字段 | 统一 `LocalDateTime`，JDBC 时区 `Asia/Shanghai`；应用启动时固定 JVM 默认时区为 `Asia/Shanghai`，与 MySQL 会话时区一致，否则窗口判断与 `CURRENT_TIMESTAMP` 会差 8 小时 |

---

## 7. 初始化数据

演示环境预置 2 个组织者，密码统一为 `123456`，BCrypt 哈希由初始化脚本生成后写入（不要手写哈希，容易出错）。

```sql
INSERT INTO tb_user (phone, password, nickname, role) VALUES
('13800000001', '<BCrypt(123456)>', '社团管理员A', 1),
('13800000002', '<BCrypt(123456)>', '社团管理员B', 1);
```

普通用户通过注册接口创建，`role` 固定 0。
