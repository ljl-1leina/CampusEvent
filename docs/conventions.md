# CampusEvent 工程约定（MVP）

> 版本：v0.1
> 说明：本文档定义技术栈、包结构、编码规范与 AI 协作红线。产品规则见 `mvp.md`，表结构见 `data-model.md`。
> 作用：作为 AI 写代码时的“入职材料”，每次生成代码前都应以本文件为约束。

---

## 1. 技术栈

### 1.1 版本

| 依赖 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 17 | Spring Boot 3 最低要求 |
| Spring Boot | 3.2.x | 稳定分支 |
| MyBatis-Plus | 3.5.5+ | 必须使用 `mybatis-plus-spring-boot3-starter` |
| MySQL | 8.0 | 字符集 utf8mb4 |
| Redis | 7.x | Docker 部署 |
| Lombok | 1.18.30+ | |
| spring-security-crypto | 随 Boot | 只用 BCrypt，不引入完整 Security |

### 1.2 依赖清单

只引入当前需要的依赖，后续阶段用到时再补。

| 依赖 | 说明 |
| --- | --- |
| spring-boot-starter-web | Web 与参数绑定 |
| spring-boot-starter-validation | 参数校验 |
| mybatis-plus-spring-boot3-starter | ORM |
| mysql-connector-j | MySQL 驱动 |
| spring-boot-starter-data-redis | Redis 客户端（Lettuce） |
| spring-security-crypto | BCrypt 密码加密 |
| lombok | 简化样板代码 |
| spring-boot-starter-test | 单元测试与 MockMvc（test 作用域） |
| knife4j-openapi3-jakarta-spring-boot-starter | 接口文档，启动后访问 `/doc.html`；仅 dev 开放，prod 用 `knife4j.production` 关闭 |

---

## 2. 包结构

根包 `com.campusevent`，传统三层结构：

```
com.campusevent
├── CampusEventApplication.java
├── controller        接口层：参数校验、调用 Service、封装返回
├── service           业务接口
│   └── impl          业务实现
├── mapper            MyBatis-Plus Mapper
├── model
│   ├── entity        数据库实体，与表一一对应
│   ├── dto           入参对象
│   └── vo            出参对象
├── config            Redis、拦截器、MyBatis-Plus 配置
├── common
│   ├── result        统一返回 Result
│   ├── exception     BizException、全局异常处理
│   ├── enums         状态枚举
│   ├── context       UserContext，ThreadLocal 封装当前登录用户
│   └── constant      常量
└── interceptor       登录拦截器
```

规则：

- Controller 只做参数校验和返回封装，不写业务判断。
- Service 不直接操作 HttpServletRequest。
- Mapper 只写数据访问，不写业务逻辑。
- entity 不出现在 Controller 的入参或返回值里，统一用 dto / vo。

---

## 3. 统一返回与异常

### 3.1 Result

```java
public class Result<T> {
    private int code;      // 0 成功
    private String message;
    private T data;
}
```

| code | HTTP | 含义 |
| --- | --- | --- |
| 0 | 200 | 成功 |
| 400 | 400 | 参数错误、登录凭证错误 |
| 401 | 401 | 未登录 / token 缺失或失效 |
| 403 | 403 | 无权限：角色不符或非资源所有者 |
| 404 | 404 | 资源不存在 |
| 405 | 405 | 请求方法不支持 |
| 406 | 406 | 无法返回客户端接受的格式 |
| 409 | 409 | 状态冲突（如已报名） |
| 415 | 415 | 不支持的请求体类型 |
| 500 | 500 | 系统异常 |

规则：

- **HTTP 状态码与 `code` 同值**：`code=0` 对应 200，其余 `code` 的数值直接作为 HTTP status。前端看任一即可，二者不允许出现分歧。
- 业务差异通过 `message` 表达，不新增业务码。
- `401` 只表示 token 缺失或失效。登录时手机号不存在、密码错误返回 `400`，避免前端拦截器对登录接口写特判。
- 资源归属不符（如操作他人创建的活动）统一返回 `403`，不用 404 隐藏资源存在性。
- `405` / `406` / `415` 由 Spring 标准 MVC 异常透传，不单独写 `@ExceptionHandler`；`message` 统一为「请求不合法」，具体异常类型只记日志。透传只对 4xx 生效，`ErrorResponse` 中状态码为 5xx 的异常（如 `ConversionNotSupportedException`）必须走 `500` 分支，保留堆栈。

### 3.2 异常

```java
public class BizException extends RuntimeException {
    private final int code;
    private final String message;
}
```

- 业务失败一律抛 `BizException`，不在 Service 里返回 null 或布尔值表示失败。
- `GlobalExceptionHandler` 返回 `ResponseEntity<Result<Void>>`，用 `ResponseEntity.status(code).body(...)` 设置状态码。直接返回 `Result` 对象会让 HTTP 状态码恒为 200，与 3.1 的表冲突。
- 处理映射：
  - `BizException` → 对应 code + message
  - `MethodArgumentNotValidException` → 400 + 第一条校验错误
  - `NoHandlerFoundException` / `NoResourceFoundException` → 404 + “资源不存在”
  - 其他 `Exception` → 500 + “系统异常”
- 需开启 `spring.mvc.throw-exception-if-no-handler-found=true`，并**保持** `spring.web.resources.add-mappings=false`。若开启默认静态映射，`/api/xxx` 这类不存在的路径也会匹配到 `/**` 资源 handler，拦截器随之执行并返回 401，掩盖掉本该是 404 的结果。Knife4j 需要的 `doc.html` 与 `webjars` 在 `WebMvcConfig` 里单独放行，不要图省事整体打开静态映射。

### 3.3 登录态

**传递方式**：请求头 `Authorization: Bearer <token>`。禁止用查询参数或自定义头传 token（会进访问日志、浏览器历史与 Referer）。

**拦截器**拆成两个，注册顺序不能反：

1. `TokenRefreshInterceptor`（`/api/**` 全部路径，顺序 1）
   - 请求头没有合法 `Bearer` → 静默放行，不抛异常
   - `login:token:{token}` 取不到、或值格式非法 → 静默放行，交给下一个拦截器判断
   - 取到 → `EXPIRE` 续期 30 分钟（不重写 value），把 `userId`、`role`、`token` 写入 `ThreadLocal`
   - **公开接口同样要走这一步**。用户可能长时间只浏览活动列表，若只在受保护接口续期，等他要报名时 token 已经过期
   - `afterCompletion` 里执行 `UserContext.clear()`；清理放这里，才能覆盖被鉴权拦截器排除的注册、登录路径
2. `LoginRequiredInterceptor`（`/api/**`，排除注册与登录，顺序 2）
   - `UserContext` 为空 → 401「请先登录」
   - 不查库、不查 Redis，只判断登录态是否存在。`role` 已随 token 缓存在 Redis，无需回表
   - 活动列表与详情按「GET + 路径」放行；`excludePathPatterns` 无法区分请求方法，而 `POST /api/activity` 必须校验登录

**红线**：

- `ThreadLocal` 必须在 `afterCompletion` 中 `remove()`。Tomcat 复用线程，不清理会内存泄漏，并导致上一个请求的用户串到下一个请求。
- Service 通过 `UserContext` 从 `ThreadLocal` 取当前用户，不接收 `HttpServletRequest`、不接收 token 参数。
- 拦截器只判断“是否登录”。角色与资源归属判断一律放 Service，抛 `BizException(403, "无权限操作")`。

**白名单**：不校验 token 的接口，与 `mvp.md` §5.2 接口表中权限列为「公开」的接口保持一致。

---

## 4. 状态枚举

状态值必须定义在枚举里，禁止裸数字。

```java
public enum ActivityStatus {
    PUBLISHED(0, "已发布"),
    OFFLINE(1, "已下架");

    private final int code;
    private final String desc;
}
```

枚举清单：

| 枚举 | 值 |
| --- | --- |
| UserRole | 0 用户 / 1 组织者 |
| ActivityStatus | 0 已发布 / 1 已下架 |

报名没有状态枚举——取消即删除记录，见 `mvp.md` §6.2。

扩展新状态时追加在末尾，不改已有值。

---

## 5. 命名规范

| 对象 | 规范 | 示例 |
| --- | --- | --- |
| 表 | `tb_` 前缀 + 下划线 | `tb_registration` |
| 字段 | 下划线 | `sign_start_time` |
| 实体类 | PascalCase，与表名对应 | `Registration` |
| 入参 | `XxxDTO` | `RegistrationCreateDTO` |
| 出参 | `XxxVO` | `ActivityDetailVO` |
| 接口方法 | camelCase | `register`、`cancel` |
| 常量 | 大写 + 下划线 | `TOKEN_TTL_MINUTES` |

Controller 方法名统一：`register`、`login`、`logout`、`me`、`create`、`update`、`offline`、`list`、`detail`、`mine`、`registrations`。

---

## 6. 配置规范

- `application.yml`：公共配置
- `application-dev.yml`：本地
- `application-prod.yml`：生产
- 密码、连接串一律用环境变量占位，不提交真实值：

```yaml
spring:
  datasource:
    url: ${DB_URL:jdbc:mysql://localhost:3306/campusevent}
    username: ${DB_USERNAME:root}
    password: ${DB_PASSWORD:}
```

- 时区统一 `Asia/Shanghai`，JDBC URL 带 `serverTimezone=Asia/Shanghai`。
- **必须在 `main` 启动前固定 JVM 默认时区**（`TimeZone.setDefault`）。`LocalDateTime.now()` 取的是 JVM 默认时区，而 Linux 容器默认 UTC：不设置的话报名窗口会整体偏移 8 小时，用户会看到「活动已上架但报名提示未开始」。
- 数据库会话时区必须与应用一致（`docker-compose.yml` 里 MySQL 用 `--default-time-zone=+08:00`）。这条不能省：`created_at` 由数据库 `CURRENT_TIMESTAMP` 生成，窗口判断由应用 `now()` 完成，两边差 8 小时就会出现「创建时间比当前时间晚 8 小时」这类脏数据。
- 只有 `spring.jackson.time-zone` 和 JDBC 的 `serverTimezone` 是不够的，它们都管不着 `LocalDateTime`——前者只影响 `java.util.Date` 的序列化，后者只影响 `TIMESTAMP` 的读写。

---

## 7. 日志规范

| 场景 | 级别 |
| --- | --- |
| 登录成功、报名成功、取消成功 | info |
| 业务拒绝（未登录、重复报名） | warn |
| 系统异常、依赖不可用 | error |

红线：

- 不打印原始密码与 token。
- 异常日志必须带堆栈，不要只打 message。
- 记录手机号时把 userId 一并打出来，排查靠 userId 定位，手机号用于和用户描述对照。
- `dev` profile 的 SQL 日志（`StdOutImpl`）会输出完整参数，仅限本地调试；`prod` 禁止配置 `log-impl`。

---

## 8. 测试要求

MVP 至少覆盖以下用例：

- [x] 注册：手机号重复、格式非法
- [x] 登录：密码错误、手机号不存在
- [x] 创建活动：非组织者被拒、时间顺序非法被拒（含 `end_time` 不晚于 `start_time`）
- [x] 报名：未开始、已截止、重复报名、学号格式非法
- [x] 取消：未报名返回 404、重复取消返回 404、记录确实被删除
- [x] 重新报名：窗口内可重报，生成新记录，`created_at` 为重新报名时刻
- [x] 编辑与下架：非本人被拒、已开始不可编辑、重复下架幂等
- [x] 分页：`page < 1` 返回 400、`size > 50` 截断

约定：

- 单元测试针对 Service，使用 Mockito 隔离 Mapper。
- 接口测试使用 MockMvc，验证返回结构与状态码。
- 不写“只断言不为空”的无效测试。
- 依赖数据库默认值的断言（如 `created_at` 由 `CURRENT_TIMESTAMP` 生成）单元测试覆盖不到，需在联调中验证并记录。

---

## 9. AI 编码红线

生成或修改代码时，以下行为禁止：

1. 新增依赖未在本文档登记。
2. 修改 `Result` 结构、异常体系、已有接口签名。
3. 在 Controller 里写业务逻辑。
4. 使用 XML Mapper（统一用 MyBatis-Plus 或注解）。
5. 出现裸数字状态值（必须用枚举）。
6. 打印密码、token、完整手机号。
7. 在事务内调用远程服务或发送消息。
8. 硬编码数据库密码、Redis 地址、密钥。
9. 为“以后可能用到”提前造抽象类、工具类、配置项。
10. 擅自改动 `mvp.md`、`data-model.md` 中已定稿的字段与规则。

改动超过 3 个文件或涉及公共结构时，先说明方案再动手。

---

## 10. Git 提交

| 前缀 | 用途 |
| --- | --- |
| feat | 新功能 |
| fix | 修复 |
| docs | 文档 |
| refactor | 重构 |
| test | 测试 |
| chore | 构建、依赖、配置 |

- 一个模块一次提交，提交信息写清楚“做了什么、为什么”。
- 不提交 `target/`、`.idea/`、本地配置文件。
