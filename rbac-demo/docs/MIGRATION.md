# 从维修系统迁移了什么

来源：`D:\freelance\evolze\03-deli-linbang\repair-backend`，2026-10-15 工作区快照。独立工程不引用来源目录的 classpath，也不需要父工程。逐文件来源与源文件摘要见 `migration-manifest.json`。

## 直接保留

- `identity` 的用户、角色、权限、关联实体、仓库、DTO、管理服务和接口。
- `auth` 的 BCrypt 密码规则、JWT 签发/验证、会话撤销、刷新令牌轮换、登录限流、当前用户信息构建。
- `DatabaseJwtAuthenticationConverter`、`CurrentUserPrincipal`、权限查询及 `ALL/ASSIGNED` 合并逻辑。
- `audit` 的管理审计写入和查询。
- `PagedResponse` 通用分页 DTO、Swagger CSRF 拦截脚本及页面转换器。

## 为独立运行做的适配

| 文件/区域 | 变化与原因 |
|---|---|
| `RbacDemoApplication` | 新的独立启动类，沿用原包扫描边界 |
| `AuthController` | 移除飞书注入与路由；刷新 Cookie 改为 demo 专用名称 |
| `AuthService` | 移除无调用方的 `loginFederated()`；密码认证与会话逻辑保留 |
| `SecurityConfig` | 移除飞书配置/放行路径，CSRF Cookie 改名，其他认证链保留 |
| `AuthorizationService` | 保留 `require/requireAny`；移除依赖工单和流程仓库的 `requireOrder` |
| 认证失败处理器 | 移除完整项目的日志诊断依赖，保留原错误响应 |
| `RequestIdFilter` | 精简为请求 ID 与 MDC 上下文管理，供审计和错误关联 |
| `ApiExceptionHandler` | 移除存储和附件上传错误分支 |
| `OpenApiConfig` | 改成 demo 名称与本地登录说明 |
| `PermissionProbeController` | 新增只读学习入口；返回操作权限的数据范围，不代表特定资源已获授权 |
| Maven/YAML | 保留同版本依赖；移除 Flowable、OSS、POI、Flyway；H2 只用于测试；JPA validate |
| 测试 | 来源认证测试适配 Cookie、issuer/audience；管理测试中工单读取替换为权限探针；新增探针集成测试 |

`AuthProperties.BootstrapAdmin` 和实体的部分工厂方法保持原结构便于对照；没有注册 BootstrapAdminInitializer、DemoIdentityConfig，因此启动不会自动创建或重设账户。

## 复用的真实表（九张）

`app_users`、`app_roles`、`app_permissions`、`app_user_roles`、`app_role_permissions`、`auth_sessions`、`auth_refresh_tokens`、`auth_login_attempts`、`audit_events`。

不包含 `app_user_identities`、OAuth state 或工作流表；本地密码登录不依赖这些表。版本字段、数据范围枚举和数据库字段映射沿用原实体，真实 PostgreSQL 的约束仍由维修系统迁移管理。

## 验证边界

自动化用例通过 H2 验证功能行为，不代替所有 PostgreSQL 并发/约束测试。真实库只读启动用于确认连接、现有表与 JPA 映射、Web 入口。没有执行真实用户登录、创建账户、授权或修改密码；这些操作会写共享库，应由学习者选定自己的账户后操作。
