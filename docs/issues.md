# 问题记录

> 记录开发中真实遇到的问题与修复过程。每条按「现象 → 原因 → 修复 → 验证」组织。
> 产品规则、工程约定、表结构分别在 `mvp.md`、`conventions.md`、`data-model.md`，本文不是规范，只是过程记录。

---

## 1. 登录态续期漏掉了公开接口

### 现象

登录后长时间只浏览活动列表，期间不点任何需要登录的功能。之后点「报名」，返回 401「请先登录」。但 token 设计的是 30 分钟滑动过期，「一直在用」不应该掉线。

### 原因

拦截器判定为公开接口时直接放行，连 `Authorization` 头都没解析：

```java
if (isPublicRead(request)) {
    return true;   // token 在这一行被跳过，续期根本没执行
}
```

结果只有访问受保护接口才续期，而「反复刷列表」恰恰是用户停留最久的行为。用户越是用得久，越容易在关键时刻掉线。

同一段代码还有第二个问题：为了拿到 `role`，每个受保护请求都 `selectById` 一次，纯属浪费。

### 修复

拆成两个拦截器，职责分开，用 `.order()` 固定顺序：

1. `TokenRefreshInterceptor`（全部 `/api/**`）：解析 token → 查 Redis → `EXPIRE` 续期 30 分钟 → 写入 `ThreadLocal`。任一环不成立就静默放行，不抛异常。
2. `LoginRequiredInterceptor`（排除注册、登录）：只判断 `ThreadLocal` 是否为空，空则 401。不碰数据库、不碰 Redis。

同时把 `role` 从「每请求回表」改成随 token 存在 Redis，值形如 `3:0`（`userId:role`）。

### 一个容易踩的细节

`UserContext.clear()` 必须放在刷新拦截器的 `afterCompletion`，不能放鉴权拦截器的。

因为鉴权拦截器排除了注册和登录。若带一个旧 token 去调登录接口，刷新拦截器会写入上下文，而鉴权拦截器对该路径根本不会执行 `afterCompletion`，上下文就留在复用线程里，串给下一个请求。

### 验证

| 检查项 | 结果 |
| --- | --- |
| 登出请求产生的 SQL 条数 | 0（改前 1 条 `selectById`） |
| TTL 压到 59，带 token 请求免登录接口 | 回到 1799，续期生效 |
| TTL 压到 59，不带 token 请求同一接口 | 仍是 59，未误碰 |
| Redis 值写成 `garbage` / `3:abc` / `3:0:9` / 空 | 一律 401，无 500 |
| 连续请求三个不同账号后再无 token 请求 | 401，未串号 |

### 代价

`role` 缓存在 Redis 之后，改角色要重新登录才生效；用户被删除后，旧 token 也不再被回表拦住。本项目组织者账号由初始化脚本预置、不提供删除用户，这两点可以接受。若将来支持角色变更，需要在改角色时主动删除对应 token。

### 关联决策

- **为什么不用 JWT**：核心诉求是「登出立即失效」+「滑动续期」，JWT 无状态，这两条都做不到；要支持就得加 Redis 黑名单，等于既背了 JWT 的复杂度又没省掉 Redis。
- **为什么用两个拦截器而不是一个**：一个拦截器里会退化成嵌套 `if`，而且「全部路径续期、子集校验登录」这两种作用范围，无法用 `excludePathPatterns` 表达——它不区分请求方法，`GET /api/activity` 公开而 `POST /api/activity` 需要鉴权。

---

## 2. 编辑记录后 `updated_at` 永远不变

### 现象

调编辑接口改了活动标题，接口返回 200，数据也确实变了，但 `updated_at` 一直停在创建时刻：

```
编辑前   updated_at = 2026-12-01 13:00:55
编辑后   updated_at = 2026-12-01 13:00:55   ← 没动
```

界面上看不出任何异常，只有直接查库才会发现。

### 原因

表结构里 `updated_at` 定义了 `ON UPDATE CURRENT_TIMESTAMP`，本来应该自动更新。看 MyBatis-Plus 实际发出的 SQL：

```sql
UPDATE tb_activity SET organizer_id=?, title=?, ..., status=?, created_at=?, updated_at=? WHERE id=?
                                                                              ↑ 把旧值又写回去了
```

`updateById(entity)` 的默认策略是「非 null 字段全部参与更新」。实体是从数据库读出来的，`updatedAt` 自然带着旧值，于是被当成"要更新的字段"写进了 SET。

而 MySQL 的 `ON UPDATE CURRENT_TIMESTAMP` 只在**没有显式赋值**时才接管——你显式传了一个值，它就认为时间由调用方决定，不再自作主张。

同一个原因还导致 `created_at=?` 每次都被重写一遍（值相同，无害，但没道理）。

### 修复

让 ORM 更新时彻底跳过这一列，交给数据库：

```java
@TableField(updateStrategy = FieldStrategy.NEVER)
private LocalDateTime updatedAt;
```

修复后 SQL 里不再出现 `updated_at=?`，值由数据库维护。

### 验证

```
编辑前   updated_at = 2026-12-01 13:00:55
编辑后   updated_at = 2026-12-01 21:10:50   ✓
SQL: UPDATE tb_activity SET ..., created_at=? WHERE id=?
```

### 经验

ORM 的自动填充（`FieldFill`）和数据库的默认值 / `ON UPDATE` 是两套并行机制，同时启用时很容易互相覆盖。**同一个字段只让一方维护**：要么全交给数据库，要么全交给 ORM，不要两边都配。

这个 bug 特别隐蔽的地方在于它不报错、不影响接口返回值、不影响业务逻辑，只有审计字段悄悄失效。如果哪天要做「最近更新时间排序」或者增量同步，就会变成真问题。

---

## 3. 编辑与下架并发时互相覆盖

### 现象

同一个活动上同时发起「编辑」和「下架」，会出现两种错误结果，取决于谁后写库：

- **编辑丢失**：刚改的标题被还原成旧值
- **下架失效**：已下架的活动"复活"，`status` 变回 0

两个接口都返回 200，日志里没有任何异常，只有查库或者刷新页面才会发现问题。

### 原因

`updateById(entity)` 默认把实体里所有非 null 字段都写进 SET。而这两个方法都是「先 SELECT 整个实体 → 改一个字段 → 整个写回」：

| 请求 | 实际写入的列 | 本该写入的列 |
| --- | --- | --- |
| 编辑 | 标题、说明、封面、公告、**status**、created_at…… | 只有前四个 |
| 下架 | **title**、说明、封面、公告……、status | 只有 status |

两个写操作的列集合完全重叠，后执行的一方会用自己的旧值覆盖对方的改动。时序如下：

| 时刻 | 编辑线程 | 下架线程 | 库中的值 |
| --- | --- | --- | --- |
| T1 | SELECT → `{title=旧, status=0}` | | |
| T2 | | SELECT → `{title=旧, status=0}` | |
| T3 | UPDATE title=新, status=0 | | title=新, status=0 |
| T4 | | UPDATE title=旧, status=1 | **title 退回旧值** |

### 修复

不再整体写回，改成只 set 需要改的列：

```java
// 编辑
activityMapper.update(null, Wrappers.<Activity>lambdaUpdate()
        .eq(Activity::getId, id)
        .set(Activity::getTitle, title)
        .set(Activity::getDescription, description)
        .set(Activity::getCoverUrl, coverUrl)
        .set(Activity::getNotice, notice));

// 下架
activityMapper.update(null, Wrappers.<Activity>lambdaUpdate()
        .eq(Activity::getId, id)
        .set(Activity::getStatus, ActivityStatus.OFFLINE.getCode()));
```

两条语句的列集合没有交集，无论怎么交错都不存在覆盖的可能。这是结构上的保证，不依赖时序运气。

### 为什么不用锁

- **悲观锁**（`SELECT ... FOR UPDATE` + `@Transactional`）：能解决，但把两个读多写少的接口串行化了，还引入事务边界。
- **乐观锁**（`@Version`）：要加列、加拦截器配置，代价更大。更关键的是——这个冲突本质不是"同一字段被并发修改"，而是"改了不该改的字段"。用版本号把它变成冲突重试，是把设计问题包装成并发问题，属于绕路。

正确的方向是让每个写操作只表达「我要改什么」。列不重叠，就根本不存在冲突。

### 验证

修复后的 SQL：

```sql
UPDATE tb_activity SET title=?,description=?,cover_url=?,notice=? WHERE (id = ?)
UPDATE tb_activity SET status=? WHERE (id = ?)
```

并发压测：同一个活动上同时发起编辑与下架，连续 30 轮，最终 `title=编辑-30`、`status=1`——标题未丢，下架未撤销。

### 经验

遇到并发问题的第一反应通常是加锁，但值得先问一句：**这两个操作真的需要写同一列吗？**

写入范围过宽是比竞争条件更隐蔽的 bug 来源——它不报错、不一定复现、只在特定交错下丢数据，而且一旦漏掉，测试也很难覆盖。`updateById(entity)` 这种「读出来改一个字段再整体写回」的写法，在单线程下完全正确，正是这一点让人放松警惕。


