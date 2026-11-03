# RBAC 最小单元迁移计划

目标：将维修系统现有 RBAC 迁移为可单独启动、连接同一 PostgreSQL 数据库和表、可在 IDE Debug 的 Maven 工程。

1. 保留 identity 实体、Repository、管理 Service/Controller；保留密码登录、JWT、会话、刷新、CSRF 和审计。沿用原包名和接口路径。
2. 移除飞书、自动管理员初始化、演示数据、Flyway、Flowable、工单、库存、存储、通知。业务专用 requireOrder 不纳入 RBAC 基础单元。
3. 默认连接 localhost:5432/repair_system，JPA validate，SQL 初始化关闭；单独监听 127.0.0.1:18081；独立 JWT issuer/audience/密钥和 Cookie 名称。
4. 增加 GET /api/v1/lab/check?permission=order:read，通过真实认证和 AuthorizationService 返回当前权限的数据范围。
5. 迁移 AuthFlowTest、ManagementApiTest，使用隔离 H2；先运行缺少权限探针的失败场景，再补实现。补充权限合并、禁用角色/用户、强制改密和匿名访问场景。
6. 执行 Maven verify；真实 PostgreSQL 使用只读连接启动并验证表映射、health、Swagger 和匿名拒绝。验证期间不修改真实用户、角色或会话。
7. 附上启动脚本、调试步骤、来源清单；复制到用户指定目录后，在目标目录复验。

核查重点：数据表名称不变、用户改角色时原会话撤销策略不变、ALL 合并优先于 ASSIGNED、初始密码限制不变、脚本不清库/不自动创建账户。
