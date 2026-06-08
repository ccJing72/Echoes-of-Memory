# 随忆 APP M3 数据库模型复核与迁移建议

## 1. 复核结论

本次复核范围为 `database/migrations/V1__initial_schema.sql`、`database/migrations/V2__record_owner_constraints.sql`、`database/README.md`、`docs/随忆APP第一阶段数据库DDL.md`、`docs/随忆APP第一阶段研发任务拆解.md` 和 `docs/security/随忆APP第一阶段威胁模型.md`。

结论：`V1__initial_schema.sql` 已覆盖第一阶段 M3/M4 所需的核心业务表、主要状态枚举、外键、唯一约束和核心查询索引；`V2__record_owner_constraints.sql` 已补齐记录、文件、地点与 `record_files` 的组合归属约束静态迁移；`V3__idempotency_keys.sql` 已补齐资源创建幂等映射表。未发现必须直接修改 `V1__initial_schema.sql` 的阻塞级 DDL 问题；但 M3 继续推进前，仍必须完成 PostgreSQL/Flyway 实库验证，并补齐用户种子或真实账号创建链路、更多 JDBC 仓储集成测试、素材可用性校验、额度并发扣减、分享失效校验和初始化配置数据。

## 2. 当前表结构覆盖度

| 表名 | 覆盖状态 | 复核意见 |
|---|---|---|
| `users` | 已覆盖 | 支持手机号、头像、状态、会员等级、软删除。注销流程必须同步设置 `status`、`deleted_at` 并匿名化手机号，避免 `ux_users_phone_active` 持续占用手机号。 |
| `oauth_accounts` | 已覆盖 | 支持微信、QQ、`open_id`、`union_id`。当前唯一索引覆盖所有状态，解绑后重绑策略需要在应用层明确：复用原记录或新增部分唯一索引。 |
| `records` | 已覆盖 | 支持文字、语音、照片、位置、混合记录和软删除。M3 查询和生成入口必须同时过滤 `status = 'active'` 与 `deleted_at IS NULL`。 |
| `files` | 已覆盖 | 保存对象存储元数据、缩略图、状态和软删除。生成任务只能使用 `storage_status = 'available'` 且 `deleted_at IS NULL` 的文件；API 返回的 `fileId` 已改为纯 UUID，可对齐 `files.id uuid`，但客户端 `photo` 类型落库时仍需映射为数据库枚举 `image`。 |
| `record_files` | 已覆盖 | 支持记录与文件多对多绑定。V2 已新增组合唯一索引和组合外键，静态迁移层可以约束 `record_id`、`file_id`、`user_id` 三者归属一致；M3 JDBC 落库仍必须在服务层事务内先校验归属和素材状态，并补 PostgreSQL 实库验证。 |
| `locations` | 已覆盖 | 支持普通经纬度、来源、时间范围和软删除。生成任务只能使用当前用户且未删除的位置。 |
| `generation_tasks` | 已覆盖 | 支持状态机、幂等键、输入快照、输入 ID 数组、重试、Worker 锁和进度。输入数组无法用外键约束，创建任务时必须落库前校验所有输入素材状态。 |
| `memories` | 已覆盖 | 支持生成任务关联、内容、时间线、可见性、封面和软删除。删除回忆后必须同步使公开分享失效。 |
| `memory_files` | 已覆盖 | 支持回忆素材和公开可见性。公开分享接口只能读取 `visibility = 'public'` 的素材。 |
| `public_shares` | 已覆盖 | 已使用 `share_token_hash bytea` 和 32 字节检查，优于威胁模型中“后续迁移为哈希存储”的旧表述。公开页必须联查分享、回忆、用户状态和过期时间。 |
| `share_reports` | 已覆盖 | 支持投诉原因、联系方式、处理状态和处理记录。M4 后台处理需要管理员模型或应用层管理员 ID 来源。 |
| `user_quotas` | 已覆盖 | 支持周期额度、已用次数、赠送次数和会员状态。M3 必须使用行级锁或原子更新防止并发超扣。 |
| `audit_logs` | 已覆盖 | 支持主体、动作、目标、IP、UA 和元数据。M4 后台敏感操作必须写入；生产库建议通过权限或触发器强化只追加。 |
| `account_deletion_requests` | 已覆盖 | 支持注销状态机、计划删除时间、操作人和唯一活跃请求。注销执行器必须同步用户、分享、任务、对象存储和 CDN。 |
| `privacy_consents` | 已覆盖 | 支持用户或设备维度留痕、协议版本、IP 和 UA。应用层必须在登录和 SDK 初始化前检查当前版本同意状态。 |
| `idempotency_keys` | 已覆盖 | V3 已新增通用幂等键表，记录 `idempotency_scope`、`user_id`、`resource_type`、`resource_id` 和可选 `request_hash`。当前记录 JDBC 仓储已具备幂等映射落库切片；后续生成任务、地点、文件等创建接口应复用同一幂等口径。 |

补充：`system_configs` 与 `memory_style_configs` 也已在 V1 建表，但 V1 未包含初始化数据。M3 风格选择、免费次数、照片数量、日期范围和 AI 开关依赖这些配置，建议进入下一批迁移。

## 3. 索引和约束复核

| 场景 | 当前支撑 | 结论与缺口 |
|---|---|---|
| 首页时间线 | `idx_records_user_timeline (user_id, occurred_at DESC, id DESC) WHERE deleted_at IS NULL` | 支持游标分页。查询条件建议固定为 `user_id = ? AND status = 'active' AND deleted_at IS NULL`，否则草稿或状态删除记录可能混入。 |
| 记录筛选 | `idx_records_user_type_time`、`idx_records_audio_file_id`、`idx_records_location_id` | 按类型筛选可用。若 M3 首页频繁按状态筛选，可新增 `(user_id, status, occurred_at DESC, id DESC)` 部分索引。 |
| 任务轮询 | `idx_generation_tasks_user_created`、`idx_generation_tasks_user_status` | 支持 App 查询个人任务列表和按状态轮询。建议接口限制页大小，避免用户维度深分页。 |
| Worker 拉任务 | `idx_generation_tasks_status_created`、`idx_generation_tasks_processing_heartbeat` | 支持按状态取最早任务和扫描超时心跳。Worker 应使用 `FOR UPDATE SKIP LOCKED` 或基于 Redis Stream 的单消费者确认，并以数据库状态为最终事实。 |
| 记录文件归属 | V2 新增 `ux_records_id_user_id`、`ux_files_id_user_id`、`ux_locations_id_user_id`、`fk_record_files_record_user`、`fk_record_files_file_user`、`fk_records_location_user` | 静态迁移已具备数据库级归属兜底；仍需在 PostgreSQL 实库执行 Flyway 迁移，并在 JDBC 事务里固定 `user_id = 当前用户`。 |
| 幂等键映射 | V3 新增 `idempotency_keys`、`ux_idempotency_keys_user_resource`、`idx_idempotency_keys_user_created` | 支持资源创建接口按 scope 查询、按用户资源反查和避免重复资源映射。仍需实库验证外键、唯一约束和 request hash 检查约束。 |
| 分享 token hash 查询 | `ux_public_shares_token_hash`、`chk_public_shares_token_hash` | 支持按哈希单点查询。公开页还必须校验 `status = 'active'`、`expires_at`、`memories.status`、`memories.deleted_at`、`users.status`。 |
| 投诉处理 | `idx_share_reports_status_created`、`idx_share_reports_public_share_id` | 支持后台按状态队列处理和按分享查看投诉。M4 如按处理人筛选，再补 `handled_by` 相关索引。 |
| 账号注销 | `ux_account_deletion_user_active`、`idx_account_deletion_user`、`idx_account_deletion_status_schedule` | 支持单用户单活跃注销请求和按计划扫描。注销执行必须有应用层状态机，不能依赖外键级联。 |

## 4. 数据生命周期规则

### 4.1 软删除

`records`、`files`、`locations`、`memories` 已具备 `deleted_at`，`records` 和 `memories` 还具备状态字段。M3 应统一采用“双条件”查询规则：业务可见数据必须满足状态可见且 `deleted_at IS NULL`。删除接口应在同一事务内更新状态、`deleted_at`、`updated_at`，并写入 `audit_logs` 或业务日志。

### 4.2 账号注销

注销请求表和用户状态已覆盖，但注销不是单表操作。执行链路至少包括：

- 将 `users.status` 置为 `deleting`，完成后置为 `deleted`，并设置 `deleted_at`。
- 匿名化 `phone_country_code`、`phone`、`nickname`、第三方账号标识等可识别字段，或确保新注册不被旧唯一索引阻塞。
- 将用户所有 `public_shares` 置为失效状态，公开页立即不可访问。
- 禁止新增记录、上传、生成任务和公开分享。
- 清理或标记删除私密记录、素材、位置、回忆，并触发对象存储与 CDN 清理。

### 4.3 分享失效

`public_shares.status` 已覆盖用户关闭、管理员下架、过期、回忆删除等状态。公开页接口不能只按 `share_token_hash` 返回内容，必须联查并验证：

```sql
public_shares.status = 'active'
AND (public_shares.expires_at IS NULL OR public_shares.expires_at > now())
AND memories.status <> 'deleted'
AND memories.deleted_at IS NULL
AND users.status = 'active'
AND users.deleted_at IS NULL
```

同时，公开素材只能来自 `memory_files.visibility = 'public'`，不能返回原始语音、私密照片、精确位置或对象存储长期 URL。

### 4.4 素材删除后不进入生成任务

`generation_tasks.input_record_ids`、`input_file_ids`、`input_location_ids` 是数组，数据库无法直接外键约束每个元素。M3 创建任务接口必须在同一事务内完成以下校验后再写入任务：

- 记录属于当前用户，且 `records.status = 'active'`、`records.deleted_at IS NULL`。
- 文件属于当前用户，且 `files.storage_status = 'available'`、`files.deleted_at IS NULL`。
- 记录文件关系属于当前用户，且 `record_files.user_id` 与记录、文件归属一致。
- 位置属于当前用户，且 `locations.deleted_at IS NULL`。
- 生成时写入的 `input_snapshot` 只包含必要字段，并进行敏感信息最小化。

## 5. M3 下一批建议迁移或应用层约束

| 优先级 | 类型 | 建议项 | 原因 |
|---|---|---|---|
| P0 | 应用层约束 | 所有记录、文件、位置、回忆、分享接口统一做 `user_id` 归属校验。 | 威胁模型将 IDOR 列为 M3 阻塞风险；现有 DDL 不能完全阻止跨用户关联写入。 |
| P0 | 应用层约束 | 记录持久化已通过 `JdbcRecordRepository` 完成首个 JDBC 切片，继续保持 Service 层鉴权、绑定校验、幂等语义和游标契约不变。 | 当前已完成 mock 契约测试；下一步需要真实 PostgreSQL/Flyway 集成测试证明事务、枚举转换、组合外键和 keyset 查询在实库中成立。 |
| P0 | 应用层约束 | 文件落库时保持 `fileId` 为数据库 `uuid`，并显式维护 API `photo` 到数据库 `image` 的类型映射。 | DDL 使用 `files.id uuid` 和 `file_type='image'`；当前 API 仍以 `photo` 表达图片入口，不能直接写入 enum。 |
| P0 | 应用层约束 | 创建生成任务前，对 `input_record_ids`、`input_file_ids`、`input_location_ids` 做状态、归属、删除和可用性校验，并在事务内写入任务。 | 防止已删除记录、已删除素材或他人素材进入 AI 输入快照。 |
| P0 | 应用层约束 | 额度扣减使用 `SELECT ... FOR UPDATE` 或原子 `UPDATE ... WHERE used_generation_count < free_generation_limit + bonus_generation_count`。 | 避免并发创建任务导致免费次数超扣或重复返还。 |
| P0 | 迁移 | 新增初始化配置数据，至少写入 `memory_style_configs` 四种风格和 `system_configs` 中免费次数、照片数量、日期范围、重试次数、任务超时、AI 开关、分享默认有效期、当前合规版本。 | V1 只建表未 seed，M3 生成配置和成本控制接口会依赖默认值。 |
| P0 | 应用层约束 | 公开分享查询固定联查 `public_shares`、`memories`、`users`，并校验状态、过期时间和公开素材白名单。 | 防止分享关闭、回忆删除、账号注销后仍能访问内容。 |
| P0 | 应用层约束 | 账号注销状态机落地：申请、处理中、完成、失败、取消均写库；注销后关闭登录、新生成、新分享能力。 | 注销是 M4 提审阻塞项，且涉及数据库、对象存储、AI 队列和 CDN。 |
| P1 | 迁移 | V2 和 V3 已新增强一致归属约束与通用幂等键表；下一步是在 PostgreSQL/Flyway 实库执行并补 JDBC 仓储集成测试。 | 静态迁移已经把跨用户关联错误和幂等映射约束前移到数据库层，但只有实库迁移和事务测试通过后才能作为 M3 放行证据。 |
| P1 | 迁移 | 视查询量新增 `idx_records_user_status_timeline`：`(user_id, status, occurred_at DESC, id DESC) WHERE deleted_at IS NULL`。 | 首页若固定过滤 `status = 'active'`，该索引比当前时间线索引更贴近查询谓词。 |
| P1 | 迁移 | 新增分享过期扫描索引：`public_shares(expires_at) WHERE status = 'active' AND expires_at IS NOT NULL`。 | 支持定时任务批量标记过期分享，避免全表扫描。 |
| P1 | 迁移 | 明确 OAuth 解绑重绑策略；如允许解绑后重新绑定，可把唯一约束调整为仅约束 `status = 'bound'` 的账号，或强制复用原账号记录。 | 当前 `provider + open_id` 全局唯一会保留历史记录，但可能阻塞重新绑定流程。 |
| P2 | 迁移 | M4 后台能力补充管理员账号、角色权限或管理员身份来源表，并让 `share_reports.handled_by`、`audit_logs.actor_id` 能追溯管理员。 | 当前 DDL 只存管理员 ID，不定义管理员模型，M4 RBAC/MFA 需要独立数据模型。 |
| P2 | 运维约束 | 开启慢查询采集和 `pg_stat_statements`，M3 压测后再决定是否补更多后台统计索引。 | 避免在数据量不足时提前堆叠低价值索引。 |

## 6. M3 放行条件

- 生成任务创建接口完成素材归属、状态、软删除、额度和幂等校验。
- 公开分享接口完成 token 哈希查询、状态联查、过期校验和公开素材白名单。
- 账号注销接口至少能进入状态机，并立即禁止新生成和新分享。
- 初始化配置数据可在新环境重复迁移，且 App/Worker 不依赖空配置启动。
- `V2__record_owner_constraints.sql` 通过 PostgreSQL/Flyway 实库验证，并有测试证明 `record_files` 不能绑定他人记录、文件或地点。
- `V3__idempotency_keys.sql` 通过 PostgreSQL/Flyway 实库验证，并有测试证明同一幂等 scope 不会重复创建资源映射。
- 接口测试覆盖 IDOR、删除素材生成、分享关闭访问、并发额度扣减和注销后访问。
