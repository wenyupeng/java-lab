# 维修系统 RBAC 学习 Demo

从维修系统 `repair-backend` 提取的独立 Java 21 / Spring Boot 4.1.1 Maven 工程，保留 `com.jiuze.repair` 包名和数据库映射。无需运行维修系统后端或前端。

## 1. 启动

需要 Java 21、Maven 3.9+、PowerShell 7，以及已经初始化过的维修系统 PostgreSQL 数据库。

```powershell
cd C:\code\2026\java-lab\rbac-demo
.\start-local.ps1
```

默认连接 `jdbc:postgresql://localhost:5432/repair_system`，本地开发账户 `root / root`，与来源项目的 dev 配置一致。其他连接请在运行前设置 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD` 环境变量；IntelliJ 运行配置也可设置这些变量。

打开 [Swagger](http://127.0.0.1:18081/swagger-ui.html)。健康检查：[health](http://127.0.0.1:18081/actuator/health)。服务只监听本机，端口可通过 `SERVER_PORT` 修改。

启动脚本首次生成独立 RSA 密钥到 `.local-auth/jwt.properties`；后续复用。没有账户初始化、演示数据、SQL 初始化或 Flyway；JPA 使用 `validate` 验证现有表，不创建或修改表。不要对共享维修库使用 `ddl-auto=create/update/create-drop`。

## 2. 登录与使用

1. Swagger 执行 `POST /api/v1/auth/login`，输入维修系统已有的本地密码账户。页面会自动处理 CSRF。
2. 复制响应中的 `accessToken`，填入右上角 **Authorize**，不加 `Bearer` 前缀。
3. 执行 `GET /api/v1/auth/me`，查看当前用户、角色和权限。
4. 执行 `GET /api/v1/lab/check`，将 `permission` 设为 `order:read`、`user:manage` 或 `role:manage`。
5. 有权限时返回 `userId`、`permission`、`dataScope`；无权限时返回 403；未登录/会话无效时返回 401。

Demo 不提供默认登录密码，也不会重置原密码。仅通过飞书创建、没有可用本地密码的账户不能在这里直接登录。优先使用已有的备用管理员本地账户；新增测试用户可以在下面的隔离测试中完成。

如果用户 `mustChangePassword=true`，可先用 `change-password` 改密并重新登录；这会修改维修系统的真实账户密码。

也可以运行交互脚本，不在命令行保存密码：

```powershell
.\scripts\read-permissions.ps1 -Permission order:read
```

脚本输入已有账户后，展示 `/me` 和权限检查结果，最后退出本次会话。它不会打印 Token。

## 3. 学习边界与共享数据

这是“RBAC + 支撑它的本地认证”的最小独立单元，包含用户/角色管理、权限授予、数据范围合并、JWT、刷新会话、CSRF、密码策略及审计。没有 React、Flowable、工单业务、库存、OSS、飞书登录和后台通知任务。

**连接的是维修系统真实库，并非数据副本。** 用户/角色/授权的写接口会直接影响维修系统；改密、禁用用户、变更用户角色也沿用原系统的会话撤销行为。登录会写入登录记录、会话和刷新令牌，并沿用清理 30 天前登录记录的逻辑。启动本身不写业务数据。

独立 issuer `rbac-demo`、audience `rbac-demo-client` 和密钥隔离访问 JWT；不同 Cookie 名称（`rbac_demo_csrf` / `rbac_demo_refresh`）避免浏览器自动混用。刷新令牌及会话仍共用数据库，不构成应用级隔离；手动转用有效刷新令牌仍可能影响同一会话。用户与角色管理操作也仍作用于共享数据。

`ASSIGNED` 是权限所带的数据范围，不表示已经有权访问某张工单。本 demo 返回范围供观察，不加载工单、不模拟工单负责人规则。原项目 `AuthorizationService.requireOrder()` 的负责人/测试任务/协助人判断留在业务模块，见 [迁移说明](docs/MIGRATION.md)。

## 4. IDE Debug

1. IntelliJ 打开本目录 `pom.xml`，项目 SDK 和 Maven Runner 设为 Java 21。
2. 在项目根目录运行 `.\init-local.ps1`，只生成本地密钥。
3. Debug 启动 `com.jiuze.repair.RbacDemoApplication`，Working directory 设为本项目根目录。应用自动加载 `.local-auth/jwt.properties`。
4. 打开 Swagger 发请求，按 [调试练习](docs/DEBUG.md) 设置断点。

远程附加也可用：`.\start-local.ps1 -EnableDebug`，IDE Remote JVM Debug 连接 `127.0.0.1:5005`。

## 5. 验证与打包

```powershell
.\mvn-local.cmd verify
# 仅在主动调整 Java 格式时执行
.\mvn-local.cmd spotless:apply
# 打包成功后，先 init-local，再从根目录启动 JAR
java -jar .\target\rbac-demo-0.1.0-SNAPSHOT.jar
```

测试全部使用独立 H2 内存数据库，测试数据随进程释放；不会连接维修库。H2 仅在 test scope，不进入运行 JAR。不要运行 `mvn clean` 或批量删除脚本；现有构建直接运行 `verify`。

## 6. 目录与 API

```text
src/main/java/com/jiuze/repair/
  RbacDemoApplication.java
  identity/    用户、角色、权限实体及管理
  auth/        本地密码登录、JWT、会话、授权
  audit/       管理变更审计及查询
  common/      SecurityFilterChain、异常响应、Swagger
  lab/         只读权限探针
  repair/api/  仅保留通用 PagedResponse，无工单业务
src/test/      认证、管理、权限探针集成测试
docs/          调试步骤、迁移来源、验证记录
```

| 接口 | 用途 / 权限 |
|---|---|
| `/api/v1/auth/csrf` | 获取 CSRF |
| `/api/v1/auth/login`、`refresh`、`logout` | 登录、轮换刷新、撤销当前会话 |
| `/api/v1/auth/me`、`change-password` | 查看本人、修改本人密码 |
| `/api/v1/users`、`/{id}`、`/{id}/roles`、`/{id}/reset-password` | 用户管理，`user:manage` |
| `/api/v1/roles`、`/{id}`、`/{id}/permissions` | 角色与授权管理；角色列表支持 `role:manage` 或 `user:manage`，其余需 `role:manage` |
| `/api/v1/permissions` | 权限目录，`role:manage` |
| `/api/v1/audit-events` | 审计查询，`audit:read` |
| `/api/v1/lab/check?permission=order:read` | 检查当前用户指定权限及数据范围，不写数据 |

具体 HTTP 方法、请求体和版本字段以 Swagger 为准。DB 密码、JWT 密钥、日志不应提交到版本库；相应本地目录已经忽略。
