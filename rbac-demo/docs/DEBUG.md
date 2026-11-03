# 用断点掌握这份 RBAC

## 先看五张表

```text
app_users -- app_user_roles -- app_roles
                                  |
                         app_role_permissions (data_scope)
                                  |
                            app_permissions
```

用户可以有多个角色；角色可以有多个权限；同一权限的多个授权合并时 `ALL` 优先于 `ASSIGNED`。角色失效后不参加权限查询。

辅助表：`auth_sessions` 保存可撤销会话，`auth_refresh_tokens` 保存刷新令牌摘要及轮换关系，`auth_login_attempts` 支撑登录限流，`audit_events` 记录管理操作。

## 路线一：一次密码登录

在这些方法设置断点，然后执行 Swagger login：

1. `AuthController.login`：请求 DTO 和客户端地址。
2. `AuthService.login`：用户名规范化、密码 BCrypt 校验、登录限流。
3. `AuthSessionRepository.save` 前后：会话 ID 和有效期。
4. `JwtTokenService.issue`：JWT 的 subject（用户 ID）和 sid（会话 ID）。
5. `AuthUserViewFactory.create/merge`：角色与权限查询、同一权限范围合并。

先预测：密码正确但用户被禁用时会怎样？为什么 JWT 有效期和会话有效期不同？Refresh Token 为什么保存摘要？不要把真实密码/Token 放入日志或截图。

## 路线二：从 Token 到权限判断

登录后请求 `/api/v1/lab/check?permission=order:read`：

```text
Spring Security 校验 JWT 签名、issuer、audience、有效期
  → DatabaseJwtAuthenticationConverter.convert
    → 查询用户和会话，检查是否启用/撤销/过期
    → AppUserRoleRepository.findEnabledRoleCodesByUserId
    → AppRolePermissionRepository.findCurrentGrantsByUserId
    → mergePermissions
    → CurrentUserPrincipal
  → PermissionProbeController.check
  → AuthorizationService.require
  → 返回 dataScope，或者抛出 AuthException
```

观察 `jwt.subject`、`sid`、`roles`、`permissions`、`mustChangePassword` 和 `scope`。JWT 在这里用于证明身份，角色和权限会在每次认证转换中重新查询数据库。

## 路线三：隔离环境做七个实验

在 IDE 中 Debug `PermissionProbeTest` 的单个测试。数据在内存 H2 中生成，不动共享维修库。

| 测试方法 | 先预测，再看断点 |
|---|---|
| `anonymousCannotCheckPermissions` | 匿名为什么是 401，而不是 403？ |
| `assignedGrantIsReturnedWithoutClaimingAccessToAnySpecificOrder` | ASSIGNED 从哪张关联表读取？ |
| `absentPermissionIsForbidden` | 缺少权限在哪一步被拦截？ |
| `broaderGrantWinsAcrossRolesOnTheNextRequestWithSameToken` | 同一个 Token，增加第二个角色的 ALL 授权后为何结果变化？ |
| `disablingRoleRemovesPermissionOnNextRequest` | 禁用角色后 Token 仍有效，为何权限消失？ |
| `disablingUserInvalidatesToken` | 禁用用户后为什么变成 401？ |
| `passwordChangeRequiredBlocksGrantedPermission` | 已有权限为什么仍不能操作？ |

第二个阶段 Debug `ManagementApiTest`，理解用户管理权限、最后一个管理员保护、密码重置撤销会话、角色授予和审计。

注意：直接在测试中增删关联记录与通过用户管理 API 变更角色不同。原系统的 `setUserRoles()` 通常会撤销会话，客户端需要重新登录；首次无权限 VISITOR 开户授权是例外。调整角色的权限集合则由下一次请求重新加载。不要把“权限实时查库”误解为“所有管理变更后旧 Token 都可继续用”。

第三个阶段 Debug `AuthFlowTest`，理解 CSRF、刷新令牌重放检测、退出、改密和限流。用 `.\mvn-local.cmd -Dtest=PermissionProbeTest test` 可只跑第一组，完整验证仍使用 `verify`。

## 回到维修项目

在能解释以上行为后，回到来源项目 `AuthorizationService.requireOrder()`，比较操作权限与资源范围判断；再看 `RepairWorkflowService.command()` 如何同时检查任务、版本、幂等和业务权限。Demo 故意不复制这些业务依赖。
