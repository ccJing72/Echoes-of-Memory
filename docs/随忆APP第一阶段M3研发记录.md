# 随忆 APP 第一阶段 M3 研发记录

## 1. 当前推进范围

记录时间：2026-06-04。

补充记录时间：2026-06-05。

本轮推进 M3 MVP 核心闭环的第一批可联调切片，重点覆盖：

- 后端 App API 最小接口桩。
- 后端 App API 最小鉴权上下文。
- 后端 Web 公开分享 API 最小接口桩。
- Flutter 客户端网络契约占位。
- PostgreSQL 初始迁移的隐私同意、分享 token 哈希和外键索引补齐。
- PostgreSQL V2 静态迁移已新增记录、文件、地点组合归属约束，作为后续 JDBC/Flyway/PostgreSQL 记录落库的数据库级兜底。
- 安全测试清单补齐。
- 记录和位置模块的最小 CRUD 联调切片，记录模块已支持文件和地点绑定，位置模块已抽出仓储边界并新增首个 JDBC 仓储切片。
- 文件模块已将接口返回的 `fileId` 收敛为纯 UUID 字符串，避免后续落入 PostgreSQL `files.id uuid` 和 `record_files.file_id uuid` 时出现类型阻塞。
- 记录模块已抽出 `RecordRepository` 仓储边界和 `InMemoryRecordRepository` 实现，为后续 JDBC/Flyway/PostgreSQL 持久化替换做前置隔离。
- 记录模块已新增 `JdbcRecordSql` 契约常量和测试，提前锁定后续 JDBC 仓储必须固定 `user_id`、`status = 'active'`、`deleted_at IS NULL`、发生时间 keyset 分页和 `record_files` 按用户重建绑定。
- API 已新增 `db` profile，默认 profile 继续排除 DataSource/Flyway 自动配置，避免本地无 PostgreSQL 时启动失败；`db` profile 下启用 JDBC、Flyway 和 PostgreSQL 连接配置。
- API 已新增 `db-dev` profile，额外加载 `database/dev-seeds`，用于本地 PostgreSQL 联调时写入研发态默认用户和跨用户测试用户，不污染主业务迁移。
- PostgreSQL V3 静态迁移已新增 `idempotency_keys` 通用幂等键表，用于记录创建等资源创建接口落库后的幂等映射。
- 记录模块已新增 `JdbcRecordRepository` 首个 JDBC 仓储切片：`db` profile 启用 JDBC 实现，默认 profile 启用内存实现；创建记录会在同一事务中 upsert `records`、重建 `record_files` 并写入 `idempotency_keys` 幂等映射，详情和列表查询固定用户归属、active 状态、软删除过滤和发生时间 keyset 分页。
- 位置模块已新增 `LocationRepository`、`InMemoryLocationRepository` 和 `JdbcLocationRepository` 首个 JDBC 仓储切片：`db` profile 启用 JDBC 实现，默认 profile 启用内存实现；创建地点会在同一事务中 upsert `locations` 并写入 `idempotency_keys` 幂等映射，详情和列表查询固定用户归属、软删除过滤和创建时间 keyset 分页；`source` 已按 PostgreSQL `location_source` 枚举做服务层校验，缺省为 `manual`。
- 文件模块已新增 `FileRepository`、`InMemoryFileRepository` 和 `JdbcFileRepository` 首个 JDBC 仓储切片：`db` profile 启用 JDBC 实现，默认 profile 启用内存实现；创建上传凭证会在同一事务中 upsert `files` 并写入 `idempotency_keys` 幂等映射，完成上传、下载 URL、软删除和生成任务 `fileIds` 校验统一通过仓储按当前用户和文件状态查询；上传过期时间当前写入 `files.metadata.uploadExpiresAt`，避免为研发态签名字段新增迁移。
- 记录和位置列表已补非法 `limit` 参数绑定回归覆盖，确认 Spring 参数转换错误统一返回 `common.invalid_request`。
- 生成任务 `recordIds`、`fileIds`、`locationIds` 内存态归属与可用性校验。
- 生成任务内存态任务仓储和并发幂等创建校验。
- 研发态 `AccessTokenVerifier` 输出稳定 UUID 兼容用户 ID，将 `access_user_<key>` 后缀收紧为 1 到 64 位安全字符，拒绝未知 `access_*`，并保证短信登录签发 token 可解析回登录响应里的同一 `userId`，为后续 PostgreSQL `user_id uuid` 落库扫清类型和归属一致性阻塞。

本轮仍不接真实数据库、真实短信、真实 JWT、真实对象存储、Redis Stream 写入和 AI 服务调用。这些能力进入后续 M3 纵向切片。

## 2. 已落地接口

| 模块 | 接口 | 当前实现状态 |
|---|---|---|
| 认证 | `POST /api/v1/app/auth/sms/send` | 内存桩返回 `smsRequestId` 和 300 秒有效期。 |
| 认证 | `POST /api/v1/app/auth/sms/login` | 内存桩返回用户 ID、access token、refresh token 和新用户状态。 |
| 记录 | `POST /api/v1/app/records` | 支持创建文字记录并绑定 `fileIds`、`locationId`；空文本返回 `record.content_empty`；相同用户和 `Idempotency-Key` 重复提交返回同一记录。 |
| 记录 | `GET /api/v1/app/records` | 支持查询当前用户未删除记录列表，支持 `type`、`startAt`、`endAt`、`cursor` 和 `limit`，当前为内存态最小仓储。 |
| 记录 | `GET /api/v1/app/records/{recordId}` | 支持查询当前用户记录详情，返回 `fileIds`、`locationId`；不存在、已删除或非本人记录返回 `common.not_found`。 |
| 记录 | `PATCH /api/v1/app/records/{recordId}` | 支持编辑文字内容、发生时间、`fileIds` 和 `locationId`；空文本返回 `record.content_empty`。 |
| 记录 | `DELETE /api/v1/app/records/{recordId}` | 支持软删除记录；删除后详情不可读、列表不返回。 |
| 位置 | `POST /api/v1/app/locations` | 支持创建地点；校验经纬度范围和来源枚举；相同用户和 `Idempotency-Key` 重复提交返回同一地点；`db` profile 下通过 JDBC 仓储写入 `locations` 和幂等映射。 |
| 位置 | `GET /api/v1/app/locations` | 支持查询当前用户未删除地点列表，支持 `placeType`、`startAt`、`endAt`、`cursor` 和 `limit`，默认内存仓储，`db` profile 下使用用户范围 SQL 和创建时间 keyset 分页。 |
| 位置 | `PATCH /api/v1/app/locations/{locationId}` | 支持编辑地点名称、地址、类型、来源、经纬度和时间范围；非法经纬度、来源枚举或时间范围返回 `common.invalid_request`。 |
| 位置 | `DELETE /api/v1/app/locations/{locationId}` | 支持软删除地点；删除后列表不返回。 |
| 文件 | `POST /api/v1/app/files/upload-token` | 返回开发占位 bucket、objectKey、uploadUrl、headers 和过期时间；`db` profile 下通过 JDBC 仓储写入 `files` 和幂等映射。 |
| 文件 | `POST /api/v1/app/files/complete` | 返回文件 `available` 状态和下载 URL 过期时间；完成上传会通过仓储显式写回文件状态和拍摄时间。 |
| 文件 | `GET /api/v1/app/files/{fileId}/download-url` | 返回当前用户可用文件的短期下载 URL；未完成上传文件返回 `file.upload_not_completed`，他人、不存在或已删除文件返回 `common.not_found`；`db` profile 下使用用户范围 available 查询。 |
| 文件 | `DELETE /api/v1/app/files/{fileId}` | 支持 `confirm=true` 软删除文件；删除后下载 URL 不可获取，且不能作为新的生成任务输入；`db` profile 下写回 `storage_status='deleted'` 和 `deleted_at`。 |
| 生成任务 | `POST /api/v1/app/generation-tasks` | 校验输入素材非空；校验 `recordIds`、`fileIds`、`locationIds` 属于当前用户且可用于生成；返回 `queued` 状态。 |
| 生成任务 | `GET /api/v1/app/generation-tasks/{taskId}` | 返回任务占位状态 `queued`、进度 0。 |
| 公开分享 | `GET /api/v1/web/shares/{shareToken}` | 返回公开分享页占位内容。 |
| 公开分享 | `POST /api/v1/web/shares/{shareToken}/reports` | 返回投诉 `pending` 状态。 |

## 3. 已修复问题

- Spring Boot 3 静态资源路径不存在时抛 `NoResourceFoundException`，原先会被通用异常处理吞成 500；现已统一返回 `common.not_found` 和 404。
- 必填请求头缺失时抛 `MissingRequestHeaderException`，原先会被通用异常处理吞成 500；现已统一返回 `common.invalid_request` 和 400。
- 记录、文件、生成任务等受保护 App API 已增加最小鉴权拦截器；缺失、伪造或非 `access_` 形态 token 统一返回 `common.unauthorized` 和 401。
- 鉴权拦截器会跳过不存在路径的静态资源兜底 handler，避免把未知路径误判为 401，未知路径仍返回 `common.not_found` 和 404。
- Flutter 网络层原先使用 `/v1/...` 占位路径，已对齐当前后端 `/api/v1/app` 和 `/api/v1/web` 前缀。
- 数据库迁移已改为公开分享 token 只落 `share_token_hash`，并在 DDL 文档中同步。
- Code Reviewer 发现文件上传大小上限只覆盖 `photo`，`audio` 可绕过大小限制；现已改为按 `fileType` 配置大小上限，`photo` 限制 30MB，`audio` 限制 50MB，并补充音频超限测试。
- 记录模块已从“仅创建文字记录”推进为内存态最小 CRUD 闭环，覆盖创建幂等、列表、详情、编辑、软删除和跨用户不可读；列表已支持发生时间范围过滤、游标分页、非法时间范围和非法游标错误处理；真实数据库持久化仍进入后续切片。
- 记录 CRUD Code Reviewer 未发现阻塞问题；已按建议收紧 `access_user_` 研发测试 token 后缀格式，并补充“他人记录不出现在当前用户列表”的对象级隔离测试。
- 位置模块已落地最小 CRUD 闭环，覆盖创建幂等、列表、编辑、软删除、跨用户隔离、经纬度越界、缺失坐标、时间倒置、失败更新不污染原数据、列表游标分页和非法游标错误处理；当前已抽出 `LocationRepository` 仓储边界，默认 profile 使用内存仓储，`db` profile 下可通过 `JdbcLocationRepository` 写入 `locations` 和 `idempotency_keys`。
- 生成任务创建时已对 `locationIds` 做内存态归属和软删除校验；他人地点、已删除地点和不存在地点统一返回 `common.not_found`，避免泄露资源存在性。
- 生成任务创建时已对 `recordIds` 做内存态归属和软删除校验；他人记录、已删除记录和不存在记录统一返回 `common.not_found`，避免泄露资源存在性。
- 记录列表排序和游标契约已从 `createdAt + recordId` 收敛为 `occurredAt + recordId`，与产品时间线和后续数据库索引口径保持一致；`startAt/endAt` 参数格式错误已统一返回 `common.invalid_request`。
- 位置列表已补严格游标校验，cursor payload 中的 `locationId` 必须是 UUID；`startAt/endAt/limit` 等参数绑定错误已统一返回 `common.invalid_request`。
- 文件模块已补下载 URL 和软删除接口，并抽出仓储边界；完成上传后会迁移 uploading 状态为 available，保存可下载对象路径；删除后的文件返回 `common.not_found`，且不能进入新的生成任务。
- 文件上传凭证返回的 `fileId` 已从 `file_<uuid>` 改为纯 UUID，并补充 UUID 格式断言，确保后续可直接映射 PostgreSQL `uuid` 主键；对象路径仍保留用户、文件类型和文件 ID 分层；API `photo` 到数据库 `image` 的文件类型映射已补显式函数和单元测试。
- 生成任务创建时已对 `fileIds` 做内存态归属和可用状态校验；他人文件、已删除文件和不存在文件统一返回 `common.not_found`，当前用户未完成上传文件返回 `file.upload_not_completed`。
- 生成任务已从固定占位状态推进为内存态任务仓储；创建任务按当前用户和 `Idempotency-Key` 幂等返回同一任务，并发首次请求也只创建一个任务；查询任务会校验当前用户归属，不存在或他人任务统一返回 `common.not_found`。
- 记录创建和编辑已支持内存态绑定 `fileIds`、`locationId`，并复用文件/地点模块的归属、可用状态和软删除校验；当前用户未完成上传文件返回 `file.upload_not_completed`，他人、不存在或已删除文件/地点返回 `common.not_found`；`PATCH` 支持 `fileIds: []` 清空文件绑定、`locationId: null` 清空地点绑定，`fileIds` 会按传入顺序稳定去重。
- 记录服务已完成数据库持久化前置重构：新增 `RecordRepository` 契约、`InMemoryRecordRepository` 内存实现和包内 `StoredRecord` 数据对象，`RecordService` 保留鉴权、校验、游标和响应映射职责；更新和删除已显式调用 `recordRepository.save(record)` 写回，避免后续 JDBC 仓储因返回快照对象导致接口成功但数据未更新。

## 4. Agent 执行结果

| Agent | 状态 | 主要结果 | 剩余风险 |
|---|---|---|---|
| Mobile App Builder | `DONE_WITH_CONCERNS` | 在 `apps/mobile/lib/core/network` 补充 API endpoints 和 `Dio` client，在 `test/core/network` 补充网络契约测试。 | 本机缺 Flutter/Dart SDK，未能执行 `flutter test`。 |
| Database Optimizer | `DONE_WITH_CONCERNS` | 在 `database/migrations/V1__initial_schema.sql` 补齐 `privacy_consents`、`share_token_hash` 和外键索引；更新 `database/README.md`。 | 本机缺 `psql`、Docker、Flyway，未能真实执行迁移。 |
| Security Engineer | `DONE_WITH_CONCERNS` | 更新 `docs/security/随忆APP第一阶段安全测试清单.md`，补齐鉴权、IDOR、上传、分享、举报、隐私同意、日志和 AI 内容安全测试项。 | 本次只改安全文档，后续仍需把安全项落实到 API 和自动化测试。 |
| Backend Architect | `DONE` | 复核 M3 后端接口推进顺序，确认位置 CRUD 位于记录闭环之后、生成任务输入校验之前是合理顺序。 | 内存态 CRUD 仅适合联调切片，后续必须升级为 PostgreSQL 持久化和对象级授权。 |
| Database Optimizer | `DONE` | 复核位置字段与 `locations` 表映射，建议后续保留 `user_id` 隔离、`deleted_at` 软删除、经纬度/时间约束和幂等键唯一约束。 | 当前代码仍未接数据库；后续迁移需补通用 `idempotency_keys` 表或业务表幂等索引。 |
| Database Optimizer | `DONE` | 复核记录持久化、文件/地点绑定和数据库层游标分页路径；确认 DDL 已覆盖 `records`、`record_files`、`files`、`locations`，第一刀可先落记录 CRUD 与绑定。 | 落库前必须统一当前字符串用户 ID 与 PostgreSQL `uuid`，并补 JDBC/Flyway/PostgreSQL 依赖；`record_files` 归属一致性需服务层事务兜底。 |
| Backend Architect | `DONE` | 复核研发态用户 ID UUID 兼容方案，确认保持 `AuthenticatedUser.userId` 为 `String`、仅让研发态 token 输出稳定 UUID 是当前最小风险路径。 | 真实账号/JWT 接入前仍需补签名、过期、吊销、账号状态、设备绑定、scope/role 和统一 401/403 边界。 |
| Database Optimizer | `DONE` | 复核 `user_id uuid` 覆盖范围和记录落库路径，确认研发态 UUID 映射解除类型阻塞。 | 真实落库仍需要对应 `users.id` 种子或真实账号记录；`record_files` 跨表归属一致性必须在事务内校验，V2 组合唯一键/组合外键仍待 PostgreSQL/Flyway 实库验证。 |
| Security Engineer | `DONE` | 复核研发态 UUID 映射安全边界，确认该变更只改善类型兼容，不代表真实鉴权完成；已推动未知 `access_*` 拒绝、短信登录 token 与鉴权用户一致、Service 空 `AuthContext` 显式拒绝。 | `AccessTokenVerifier` 仍是研发态认证桩，应限制到 `local/test` profile；真实 JWT、账号状态、设备绑定和 token 吊销仍待后续实现。 |
| Security Engineer | `DONE` | 复核位置 CRUD 安全边界，建议补齐跨用户编辑/删除、同幂等键跨用户隔离、非法经纬度和时间倒置测试；已转为自动化用例。 | 真实 token、位置持久化、生成任务输入的数据库层二次归属校验仍待后续补齐。 |
| Code Reviewer | `DONE` | 发现 `audio` 文件类型缺少大小上限校验，推动补充回归测试和实现修复。 | 后续仍需审查上传过期、跨用户完成确认和真实对象存储回调链路。 |
| Code Reviewer | `DONE` | 审查记录内存态 CRUD 切片，未发现阻塞问题；建议收紧测试用户 token 后缀并补列表隔离测试，已处理。 | 后续仍需审查数据库持久化、文件/地点绑定和生成任务输入校验。 |
| Code Reviewer | `DONE` | 审查位置内存态 CRUD 切片，发现 PATCH 失败会污染内存对象的阻塞问题；已补失败更新不改变原数据的回归测试，并改为候选值校验通过后再写回。 | 非阻塞建议为后续接数据库前补 `source` 枚举校验，并持续避免测试依赖列表顺序。 |
| Code Reviewer | `DONE` | 审查生成任务 `locationIds` 校验切片，未发现阻塞问题；确认创建任务前已拒绝他人、已删除和不存在地点。 | 非阻塞建议为后续补充 `useLocation=false` 但携带 `locationIds` 的契约测试，以及空白/不存在地点 ID 边界测试。 |
| Code Reviewer | `DONE` | 审查生成任务 `recordIds` 校验切片，未发现阻塞问题；确认记录校验职责下沉到 `RecordService`，生成任务只做编排。 | 建议补不存在记录和省略 `recordIds` 边界测试，已补齐并复验。 |
| Code Reviewer | `DONE` | 审查生成任务 `fileIds` 校验切片，未发现阻塞问题；确认已完成文件、他人文件、未完成文件和不存在文件分支正确。 | 建议补他人未完成文件防枚举测试，已补齐并复验；后续文件状态机需明确完成后是否移除 pending 态。 |
| Code Reviewer | `DONE` | 审查生成任务仓储并发幂等修复，未发现阻塞或重要问题；确认先资源校验、后幂等返回，同用户同 key 并发首次请求只创建一个任务。 | 后续迁移 PostgreSQL 时需用事务和复合唯一约束替代内存态 `computeIfAbsent`，并将反射型并发测试改为仓储契约测试。 |
| Code Reviewer | `DONE_WITH_CONCERNS` | 审查记录文件/地点绑定切片，未发现 Critical；指出 `PATCH` 无法清空 `locationId`、编辑绑定缺少安全负例、创建绑定缺少他人地点测试、`fileIds` 未去重。 | 已补 `locationId: null` 清空、PATCH 安全负例、他人地点创建拒绝和稳定去重；复审 agent 超时未返回，已关闭，当前以本地复核和 API 全量测试兜底。 |
| Backend Architect | `DONE` | 复核记录持久化下一刀，建议先抽 `RecordRepository` 边界并保持内存实现，再接 JDBC/Flyway，避免直接把数据库访问塞进 `RecordService` 扩大改动面。 | 已按建议完成仓储边界切片；下一步接 PostgreSQL 前仍需补 JDBC/Flyway/PostgreSQL 依赖、`users` 种子或真实账号记录。 |
| Security Engineer | `DONE` | 复核记录持久化和 `record_files` 落库安全边界，强调 SQL/事务必须固定 `user_id = 当前用户`，`record_files` 不得只依赖单列外键。 | 真实落库前必须在事务内校验 `records/files/locations` 归属一致，并将研发态 token 限制到 `local/test` profile 或替换真实 JWT。 |
| Database Optimizer | `DONE` | 复核记录落库事务和 DDL 兼容性，指出当前 `fileId` 前缀与 DDL `uuid` 类型不匹配，以及 API `photo` 与 DDL `file_type='image'` 枚举不一致。 | `fileId` 已改为纯 UUID；后续 JDBC 落库时仍需在应用层把 API `photo` 映射为数据库 `image`，并补 `users` seed 或真实用户创建链路。 |
| Code Reviewer | `DONE` | 审查记录仓储边界切片，指出 `update/delete` 不能依赖内存对象引用自动生效，否则后续 JDBC 仓储可能不会写回。 | 已新增快照型仓储回归测试，并在更新、删除后显式 `save`；复审确认原 Important 已闭环，无新的必须修复问题。 |
| Database Optimizer | `DONE_WITH_CONCERNS` | 已新增 `V2__record_owner_constraints.sql`，补齐 `records(id,user_id)`、`files(id,user_id)`、`locations(id,user_id)` 组合唯一索引，以及 `record_files`、`records.location_id` 组合外键；静态检查脚本已加入 V2 关键约束名断言。 | 本机缺 `psql`、Docker、Flyway，仍需 PostgreSQL/Flyway 实库验证；应用层 JDBC 事务仍必须先做 `user_id = 当前用户` 和素材状态校验。 |
| Backend Architect | `DONE` | 新增记录 JDBC SQL 契约前置，覆盖列表、详情和 `record_files` 绑定重建 SQL，确保后续仓储实现复用统一查询口径。 | 当前仍未连接真实数据库；下一步需要引入 JDBC/Flyway/PostgreSQL profile，并把 SQL 契约落入真实 `JdbcRecordRepository`。 |
| Backend Architect | `DONE` | 已新增 API `db` profile 和 JDBC/Flyway/PostgreSQL 依赖，默认 profile 继续不要求数据库，`db` profile 才启用 datasource 与 Flyway 迁移。 | 本机缺 PostgreSQL 实例和 Flyway CLI，暂只能通过 Spring 配置测试和静态迁移检查验证。 |
| Database Optimizer | `DONE_WITH_CONCERNS` | 已新增 `V3__idempotency_keys.sql`，记录创建幂等映射从内存态升级为可落库的通用幂等键表，并纳入 `scripts/check-migrations.ps1` 静态检查。 | 仍需 PostgreSQL/Flyway 实库验证唯一约束、check 约束和与 `users.id` 外键的真实执行结果。 |
| Backend Architect | `DONE_WITH_CONCERNS` | 已新增 `JdbcRecordRepository` 首个实现切片，覆盖记录 upsert、`record_files` 事务内重建、幂等映射落库、用户范围详情查询和列表 keyset 查询；`RecordService` 列表与详情已改为调用仓储用户范围方法。 | 当前 JDBC 测试以 mock 契约为主，尚无真实 PostgreSQL 集成测试；真实落库仍需要 `users` 种子或真实账号创建链路。 |
| Code Reviewer | `DONE_WITH_CONCERNS` | 当前会话没有可直接调度已安装 Code Reviewer 代理的工具，本轮改为本地只读审查 JDBC 记录仓储、V3 迁移和 profile 隔离；未发现会阻塞继续推进的代码级问题。 | 缺少独立子代理复审和实库集成验证，后续一旦代理调度可用，应补一次真实 Code Reviewer 审查。 |
| Backend Architect | `DONE_WITH_CONCERNS` | 已新增 `JdbcFileRepository` 首个实现切片，覆盖文件 upsert、上传凭证幂等映射落库、用户范围 uploading/available 查询、完成上传显式写回和软删除显式写回；`FileService` 已改为通过 `FileRepository` 统一管理上传中、可用和删除状态。 | 当前 JDBC 测试以 mock 契约为主，尚无真实 PostgreSQL 集成测试；真实对象存储签名、对象存在性校验、缩略图生成和删除补偿仍待后续实现。 |

## 5. M3 下一批确认文档

| Agent | 交付物 | 主要结论 |
|---|---|---|
| Backend Architect | `docs/dev/随忆APP_M3后端接口缺口与优先级.md` | 下一批优先补记录数据库持久化、位置持久化与生成输入校验、生成任务真实状态流转、回忆接口、App 侧公开分享管理。 |
| Mobile App Builder | `docs/dev/随忆APP_M3Flutter客户端任务拆解.md` | Flutter M3 拆成 13 个 P0 小任务，覆盖 API 契约、隐私持久化、短信登录、路由守卫、本地缓存、记录、上传、生成、回忆、分享和注销。 |
| Database Optimizer | `docs/dev/随忆APP_M3数据库模型复核与迁移建议.md` | 初始 DDL 暂无阻塞级问题；V2 已补记录/文件/地点组合归属约束静态迁移；M3 重点补 JDBC 落库事务、素材可用性校验、额度并发扣减、分享失效、初始化配置数据和 PostgreSQL/Flyway 实库验证。 |
| Security Engineer | `docs/security/随忆APP_M3安全验收关口.md` | M3 安全门禁聚焦真实 token、IDOR、上传、生成、公开分享、防枚举、XSS、限流、日志脱敏和隐私同意。 |
| Code Reviewer | 上传安全修复窄范围审查 | 未发现阻塞或建议级问题；确认 `photo` 与 `audio` 均有大小上限映射，音频 50MB + 1 回归测试覆盖原始问题。 |

## 6. Fresh 验证记录

| 模块 | 命令 | 结果 |
|---|---|---|
| API 文件下载、删除与 UUID 文件 ID 切片 | 临时设置 `JAVA_HOME=C:\Users\jingc\.vscode\extensions\redhat.java-1.54.0-win32-x64\jre\21.0.10-win32-x86_64` 后，在 `services/api` 执行 `mvn -Dtest=FileControllerTest test` | 13 个测试全部通过；已先观察到 `file_<uuid>` 不满足 UUID 断言的红灯，再改为纯 UUID 通过。 |
| API 文件仓储边界和 JDBC 契约 | 临时设置同一 JDK 21 后，在 `services/api` 执行 `mvn "-Dtest=FileServiceTest,JdbcFileRepositoryTest,FileRepositoryProfileTest,FileControllerTest,RecordControllerTest,GenerationTaskControllerTest" test` | 78 个测试全部通过；已先观察到缺少 `FileRepository`、`StoredFile`、`JdbcFileRepository` 和 `JdbcFileSql` 的编译红灯，以及缺失上传过期时间导致 NPE 的红灯，再补仓储边界、JDBC 契约和防御性校验通过。 |
| API 研发态用户 ID UUID 兼容 | 临时设置 `JAVA_HOME=C:\Users\jingc\.vscode\extensions\redhat.java-1.54.0-win32-x64\jre\21.0.10-win32-x86_64` 后，在 `services/api` 执行 `mvn -Dtest=AccessTokenVerifierTest test` | 5 个测试全部通过。 |
| API 短信登录 token 与鉴权用户一致性 | 临时设置 `JAVA_HOME=C:\Users\jingc\.vscode\extensions\redhat.java-1.54.0-win32-x64\jre\21.0.10-win32-x86_64` 后，在 `services/api` 执行 `mvn "-Dtest=AccessTokenVerifierTest,AuthControllerTest" test` | 7 个测试全部通过。 |
| API Service 空认证上下文防护 | 临时设置 `JAVA_HOME=C:\Users\jingc\.vscode\extensions\redhat.java-1.54.0-win32-x64\jre\21.0.10-win32-x86_64` 后，在 `services/api` 执行 `mvn "-Dtest=FileServiceTest,LocationServiceTest,RecordServiceTest,GenerationTaskServiceTest" test` | 4 个测试全部通过。 |
| API 位置切片 | 临时设置 `JAVA_HOME=C:\Users\jingc\.vscode\extensions\redhat.java-1.54.0-win32-x64\jre\21.0.10-win32-x86_64` 后，在 `services/api` 执行 `mvn -Dtest=LocationControllerTest test` | 21 个测试全部通过；新增 `source` 枚举非法拒绝和缺省 `manual` 覆盖。 |
| API 位置仓储边界和 JDBC 契约 | 临时设置同一 JDK 21 后，在 `services/api` 执行 `mvn "-Dtest=LocationServiceTest,JdbcLocationRepositoryTest" test` | 8 个测试全部通过；已先观察到缺少 `LocationRepository`、`StoredLocation`、`JdbcLocationRepository` 和 `JdbcLocationSql` 的编译红灯，再补仓储边界和 JDBC 契约通过。 |
| API 记录 CRUD、文件/地点绑定、时间范围和游标分页 | 临时设置 `JAVA_HOME=C:\Users\jingc\.vscode\extensions\redhat.java-1.54.0-win32-x64\jre\21.0.10-win32-x86_64` 后，在 `services/api` 执行 `mvn -Dtest=RecordControllerTest test` | 31 个测试全部通过。 |
| API 记录仓储边界 | 临时设置 `JAVA_HOME=C:\Users\jingc\.vscode\extensions\redhat.java-1.54.0-win32-x64\jre\21.0.10-win32-x86_64` 后，在 `services/api` 执行 `mvn -Dtest=InMemoryRecordRepositoryTest test` | 2 个测试全部通过；已先观察到缺少仓储契约的编译红灯，再实现通过。 |
| API 记录仓储写回与创建幂等原子入口 | 临时设置同一 JDK 21 后，在 `services/api` 执行 `mvn "-Dtest=RecordServiceTest,JdbcRecordRepositoryTest" test` | 10 个测试全部通过；已先观察到缺少 `saveCreatedRecord` 原子创建入口的编译红灯，再补齐 Service 调用和 JDBC 同事务写入。 |
| API 记录 JDBC SQL 契约 | 临时设置同一 JDK 21 后，在 `services/api` 执行 `mvn -Dtest=JdbcRecordSqlTest test` | 3 个测试全部通过；已先观察到缺少 `JdbcRecordSql` 的编译红灯，以及第一页无 cursor 条件缺失红灯，再补最小 SQL 契约通过。 |
| API 数据库 profile 与本地 dev seed 配置 | 临时设置同一 JDK 21 后，在 `services/api` 执行 `mvn "-Dtest=DatabaseProfileConfigurationTest" test` | 4 个测试全部通过；已先观察到缺少 `db-dev` profile 和 `database/dev-seeds/R__dev_users.sql` 的红灯，再补配置和种子通过。 |
| API 记录 JDBC 仓储切片 | 临时设置同一 JDK 21 后，在 `services/api` 执行 `mvn "-Dtest=JdbcRecordRepositoryTest,RecordRepositoryProfileTest,JdbcRecordSqlTest,RecordControllerTest,RecordServiceTest" test` | 43 个测试全部通过；覆盖 profile 隔离、事务内保存和回滚、幂等映射落库、详情与列表 SQL 契约，以及记录控制器和服务层回归。 |
| API 参数绑定错误覆盖 | 临时设置同一 JDK 21 后，在 `services/api` 执行 `mvn "-Dtest=RecordControllerTest,LocationControllerTest" test` | 50 个测试全部通过；记录和位置列表非法 `limit=abc` 均返回 `common.invalid_request`。 |
| API 生成任务记录/文件/位置输入校验、任务仓储和并发幂等 | 临时设置 `JAVA_HOME=C:\Users\jingc\.vscode\extensions\redhat.java-1.54.0-win32-x64\jre\21.0.10-win32-x86_64` 后，在 `services/api` 执行 `mvn -Dtest=GenerationTaskControllerTest test` | 23 个测试全部通过。 |
| API | 临时设置 `JAVA_HOME=C:\Users\jingc\.vscode\extensions\redhat.java-1.54.0-win32-x64\jre\21.0.10-win32-x86_64` 后，在 `services/api` 执行 `mvn test` | 145 个测试全部通过。 |
| Worker | 临时设置同一 JDK 21 后，在 `services/worker` 执行 `mvn test` | 4 个测试全部通过。 |
| Web 测试 | 在 `apps/web` 执行 `npm test` | 2 个测试文件、4 个测试全部通过。 |
| Web 构建 | 在 `apps/web` 执行 `npm run build` | Next.js 生产构建通过。 |
| 数据库迁移静态检查 | `powershell -NoProfile -ExecutionPolicy Bypass -File scripts\check-migrations.ps1` | 通过；V2 组合归属约束和 V3 幂等键迁移均纳入关键 token 检查。 |
| 占位和旧契约扫描 | 扫描常见未完成标记、旧版占位路径和明文分享 token DDL | 无命中。 |

## 7. 环境限制

| 工具 | 命令 | 当前结果 | 影响 |
|---|---|---|---|
| Flutter | `flutter --version` | 命令不可用。 | 不能运行 Flutter 客户端测试和构建。 |
| Dart | `dart --version` | 命令不可用。 | 不能单独运行 Dart 测试。 |
| Docker | `docker --version` | 命令不可用。 | 不能启动本地 PostgreSQL、Redis、MinIO 依赖。 |
| PostgreSQL 客户端 | `psql --version` | 命令不可用。 | 不能做真实数据库迁移执行验证。 |

## 8. 下一批 M3 建议

- 后端将当前研发态 `access_` 形态校验替换为真实 JWT 或服务端会话校验；当前研发态 token 已输出 UUID 兼容用户 ID，但仍未校验签名、过期、吊销、设备和账号状态，后续需限制到 `local/test` profile 或直接替换。
- 记录模块已完成首个 `JdbcRecordRepository` 切片，并补齐本地 `db-dev` 用户种子；下一步需要补真实 PostgreSQL/Flyway 集成测试、真实账号创建链路，并继续把生成任务仓储迁移到数据库。
- 记录 JDBC SQL 契约已落入 `JdbcRecordRepository`；后续必须补真实数据库下的 `record_files` 组合外键失败路径、枚举转换、事务回滚和 keyset 分页集成验证。
- 数据库落库前置类型阻塞已处理：当前研发态 `AuthContext` 返回 UUID 兼容字符串，可转换为 PostgreSQL DDL 的 `user_id uuid`；V2 已提供 `record_files` 与 `records.location_id` 组合归属约束静态迁移；真实落库仍需补 `users` 种子或真实账号记录、JDBC/Flyway/PostgreSQL 依赖，并在记录持久化中用事务校验 `record_files` 与 `records/files/locations` 归属一致。
- 文件模块已完成仓储边界和首个 `JdbcFileRepository` 切片：上传凭证返回的 `fileId` 已为纯 UUID，可对齐 `files.id uuid` 和 `record_files.file_id uuid`；API `fileType=photo` 到数据库 `file_type=image` 的映射已在服务层复用；下一步需要补真实 PostgreSQL/Flyway 集成测试，并让生成任务 `fileIds` 在数据库仓储下完成归属、状态和软删除校验。
- 位置模块已完成仓储边界和首个 JDBC 仓储切片；下一步需要补真实 PostgreSQL/Flyway 集成测试，并让生成任务 `locationIds` 在数据库仓储下完成归属和软删除校验。
- 文件模块继续补充真实对象存储签名、对象存在性校验、过期凭证、跨用户完成确认、缩略图生成、对象存储清理和删除补偿。
- 生成任务数据库仓储切片已完成；后续继续补重试、取消、Redis Stream 写入、真实状态流转和 Worker 消费。当前 `recordIds`、`fileIds`、`locationIds` 已具备输入校验，创建任务已具备同用户同幂等键并发只创建一个任务的回归覆盖，并已通过 `db` profile JDBC 仓储写入 `generation_tasks` 和 `idempotency_keys`。
- Worker 与 API 对齐 Redis Stream 名称，并补生成任务消息契约测试。
- Flutter 将 `SuiyiApiClient` 接入登录页和文字记录页的 Repository 层，保留隐私同意前不初始化非必要 SDK 的约束。
- 安装 Flutter SDK、Docker Desktop 和 PostgreSQL 客户端后补齐本地全链路验证。
## 9. 2026-06-05 生成任务数据库仓储切片补充

- 生成任务已新增 `StoredGenerationTask`、`GenerationTaskRepository`、`InMemoryGenerationTaskRepository`、`JdbcGenerationTaskSql` 和 `JdbcGenerationTaskRepository`。
- `GenerationTaskService` 已改为注入仓储；创建任务仍保持“输入非空校验 -> 当前用户鉴权 -> 记录/文件/地点素材校验 -> 幂等查询或原子创建”的顺序。
- 默认 profile 继续使用内存仓储；`db` profile 下使用 JDBC 仓储写入 `generation_tasks`，并在同一事务写入 `idempotency_keys` 通用幂等映射。
- `JdbcGenerationTaskRepository` 会显式写入 `queued`、`quota_charged=true`、原始 `Idempotency-Key`、输入 UUID 数组和 `queued_at`，不依赖 `generation_tasks.status` 的 `pending` 默认值。
- 本轮仍不包含 Redis Stream 写入、Worker 消费、重试、取消、真实状态机和真实 PostgreSQL/Flyway 实库验证。
- 验证记录：在 `services/api` 临时设置 JDK 21 后，`mvn "-Dtest=GenerationTaskServiceTest,JdbcGenerationTaskRepositoryTest,GenerationTaskRepositoryProfileTest,GenerationTaskControllerTest" test` 通过，32 个测试 0 失败；`mvn test` 通过，153 个测试 0 失败；`powershell -NoProfile -ExecutionPolicy Bypass -File scripts\check-migrations.ps1` 通过。
