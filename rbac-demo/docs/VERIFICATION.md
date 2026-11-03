# 验证记录

日期：2026-10-15（Australia/Sydney）。

- 最终目录：`C:\code\2026\java-lab\rbac-demo`。
- 在最终目录运行 `mvn-local.cmd -q verify`：退出码 0，格式检查、编译、测试和 Spring Boot 可执行 JAR 打包通过。
- 21 个测试通过，0 失败、0 错误、0 跳过：AuthFlowTest 5、ManagementApiTest 9、PermissionProbeTest 7。测试全部使用 H2 内存库。
- 最终目录 JAR 使用 `--spring.datasource.hikari.read-only=true` 启动，连接现有 PostgreSQL 13.22 的 `repair_system/public`；JPA validate 完成，九张映射表兼容。
- health 返回 UP，OpenAPI 包含权限探针，匿名探针请求返回 401，CSRF 返回 200 且使用 demo Cookie，Swagger 注入 CSRF 拦截器。
- 未执行真实账户登录或管理写接口，未运行建表、迁移或数据初始化。验证 JVM 已在检查结束时停止，端口可用于你的 IDE Debug。
- 独立只读审查未发现阻碍交付的问题；已修正文档中刷新令牌/会话仍共享的隔离边界说明。

构建日志：`.data/logs/verify.log`。真实库启动日志：`.data/logs/postgres-check.log`。测试报告：`target/surefire-reports/`。

覆盖边界：H2 行为测试与真实 PostgreSQL 启动/映射验证，不代表真实用户登录、并发授权修改或所有 PostgreSQL 约束路径都经过实机测试。