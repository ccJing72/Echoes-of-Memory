# 随忆 APP 数据库迁移

## 1. 目录说明

本目录用于存放随忆 APP 第一阶段 PostgreSQL 数据库迁移脚本。

```text
database/
  migrations/
    V1__initial_schema.sql
    V2__record_owner_constraints.sql
    V3__idempotency_keys.sql
  dev-seeds/
    R__dev_users.sql
```

## 2. 数据库版本建议

- PostgreSQL 15 或更高版本。
- 第一阶段启用 `pgcrypto` 扩展，用于 `gen_random_uuid()`。
- 第一阶段不启用 PostGIS，地点数据使用普通经纬度字段保存；后续进入旅行地图、轨迹聚合或附近地点分析后再评估 PostGIS。

## 3. 迁移执行方式

可使用 Flyway、Liquibase 或平台自带迁移工具执行。以 Flyway 为例：

```powershell
flyway -url="jdbc:postgresql://localhost:5432/suiyi" -user="suiyi" -password="suiyi_dev_password" -locations="filesystem:database/migrations" migrate
```

本地静态检查：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts\check-migrations.ps1
```

本地开发如需让研发态 `access_test-token` 对应的用户可被真实 PostgreSQL 外键识别，可同时启用 `db` 和 `db-dev` profile。`db-dev` 会额外加载 `database/dev-seeds`，不影响主业务迁移：

```powershell
$env:SPRING_PROFILES_ACTIVE="db,db-dev"
mvn spring-boot:run
```

## 4. 初始迁移覆盖

`V1__initial_schema.sql` 覆盖：

- `users`
- `oauth_accounts`
- `privacy_consents`
- `files`
- `locations`
- `records`
- `record_files`
- `generation_tasks`
- `memories`
- `memory_files`
- `public_shares`
- `share_reports`
- `user_quotas`
- `audit_logs`
- `account_deletion_requests`
- `system_configs`
- `memory_style_configs`

`V2__record_owner_constraints.sql` 覆盖：

- 为 `records(id, user_id)`、`files(id, user_id)`、`locations(id, user_id)` 增加组合唯一索引。
- 为 `record_files(record_id, user_id)`、`record_files(file_id, user_id)` 增加组合外键，防止记录与文件跨用户错误绑定。
- 为 `records(location_id, user_id)` 增加组合外键，防止记录绑定他人地点。

`V3__idempotency_keys.sql` 覆盖：

- 新增 `idempotency_keys` 通用幂等键表。
- 记录 `idempotency_scope`、`user_id`、`resource_type`、`resource_id`、`request_hash` 和 `created_at`。
- 通过 `ux_idempotency_keys_user_resource` 防止同一用户同一资源被多个幂等 scope 重复映射。
- 通过 scope、resource type 和 request hash 检查约束，降低空键和非法 hash 写入风险。

## 5. 约束和索引重点

- 主键统一使用 `uuid`。
- 用户内容型表保留 `deleted_at` 软删除字段。
- `record_files` 和 `records.location_id` 已通过 V2 迁移增加数据库级组合归属兜底；应用层仍必须在事务内固定 `user_id = 当前用户` 并校验素材状态。
- `idempotency_keys` 已通过 V3 迁移提供资源创建幂等映射；应用层仍必须在创建资源和保存幂等映射时保持同一事务或可补偿的一致性策略。
- `database/dev-seeds/R__dev_users.sql` 只用于 `db-dev` profile，为本地研发态默认用户和跨用户测试用户补 `users` 种子，避免记录落库联调被 `users.id` 外键阻塞。
- 公开分享接口接收高熵 `share_token`，数据库仅保存 `share_token_hash`，不落明文 token。
- 记录、回忆、任务、分享、投诉均包含按用户或状态筛选的索引。
- 账号注销、后台敏感操作和配置变更写入审计日志。

## 6. 后续迁移规则

- 新迁移文件遵循 `V数字__英文说明.sql` 命名。
- 禁止在业务迁移中直接执行 `DROP DATABASE`、`DROP SCHEMA`、`TRUNCATE TABLE`。
- 涉及用户数据删除、匿名化、分享失效的迁移必须经过安全审查。
