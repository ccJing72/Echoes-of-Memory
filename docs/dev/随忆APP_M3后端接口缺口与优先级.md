# 随忆 APP M3 后端接口缺口与优先级

## 1. 结论口径

本文档基于 `docs/随忆APP第一阶段后端接口清单.md`、`docs/随忆APP第一阶段研发任务拆解.md` 以及 `services/api/src/main/java/com/suiyi/api`、`services/api/src/test/java/com/suiyi/api` 当前代码梳理。

M3 的目标是打通以下闭环：

```text
手机号登录 -> 记录 -> 选择素材 -> AI 图文生成 -> 回忆编辑保存 -> 公开分享
```

当前 Spring Boot API 已具备统一响应、基础鉴权拦截、健康检查、短信登录骨架、记录创建、记录/位置内存态 CRUD、记录文件/地点绑定、记录/位置/文件仓储边界、文件上传凭证、完成确认、下载 URL、软删除、生成任务创建与查询、公开分享读取与举报等雏形。主要缺口不是路由数量，而是 M3 闭环所需的数据持久化实库验证、对象级授权落库、真实对象存储校验、任务状态流转、回忆与分享管理还没有业务闭环。

## 2. 已实现接口与测试覆盖

### 2.1 通用基础能力

| 能力 | 当前实现 | 测试覆盖 | M3 风险 |
|---|---|---|---|
| 统一成功响应 | `ApiResponse.success` 返回 `success`、`data`、`meta.requestId`、`meta.serverTime`。 | `HealthControllerTest` 校验健康检查响应和 `meta` 字段。 | 可用。 |
| 统一错误响应 | `GlobalExceptionHandler` 处理业务异常、参数异常、请求参数类型错误、缺失请求头、未知路径和兜底异常。 | `GlobalExceptionHandlerTest` 覆盖未知路径、缺少幂等键、未登录、错误 token；记录和位置列表测试覆盖非法时间查询参数返回 `common.invalid_request`。 | `ApiError.details` 固定为空；后续业务错误需要补充结构化详情。 |
| 用户端鉴权拦截 | `AppAuthenticationInterceptor` 拦截 `/api/v1/app/**`，排除认证、健康检查、配置、合规接口；Service 层通过 `AuthContext.currentUserRequired()` 防止绕过拦截器时静默使用默认用户。 | `GlobalExceptionHandlerTest`、`AccessTokenVerifierTest`、`AuthControllerTest` 和 Service 直接调用测试覆盖未带 token、非 Bearer、非法 token、研发态默认用户 UUID、命名用户稳定 UUID、危险命名 token 拒绝、超长命名 token 拒绝、未知 `access_*` 拒绝、短信登录 token 与响应 `userId` 一致，以及空 `AuthContext` 返回 `common.unauthorized`。 | `AccessTokenVerifier` 当前只是研发态 UUID 兼容映射，未验证真实 token、设备、账号状态；后续必须限制到 `local/test` profile 或替换为真实鉴权。 |
| 日志脱敏 | `SensitiveDataMasker` 支持手机号、token、password 脱敏。 | `SensitiveDataMaskerTest` 覆盖基础脱敏。 | 未看到请求日志接入与审计日志落库。 |

### 2.2 App 侧接口

| 方法 | 路径 | 当前实现 | 测试覆盖 | M3 缺口 |
|---|---|---|---|---|
| `GET` | `/api/v1/app/health` | 返回服务状态、服务名、检查时间。 | `HealthControllerTest.shouldReturnUnifiedHealthResponse`。 | 无核心业务风险。 |
| `POST` | `/api/v1/app/auth/sms/send` | 返回随机 `smsRequestId` 和 300 秒有效期。 | `AuthControllerTest.shouldSendSmsCode`。 | 未接短信服务、验证码存储、场景校验、手机号/IP/设备限流。 |
| `POST` | `/api/v1/app/auth/sms/login` | 返回随机用户 ID、`access_` token、`refresh_` token。 | `AuthControllerTest.shouldLoginWithSmsCode`。 | 未校验验证码、协议版本状态、账号状态、设备登录态、refresh token。 |
| `POST` | `/api/v1/app/records` | 支持创建文字记录，支持绑定 `fileIds`、`locationId`；空文本返回 `record.content_empty`；相同用户和 `Idempotency-Key` 重复提交返回同一记录；已抽出 `RecordRepository` 仓储边界。 | `RecordControllerTest` 覆盖成功创建、空文本失败、幂等重复提交、可用文件/地点绑定、待上传文件、他人文件、已删除文件和已删除地点拒绝；`InMemoryRecordRepositoryTest` 覆盖记录与幂等映射存取。 | 当前仓储实现仍为内存态；后续需替换为数据库持久化，并将 `record_files` 关系落库。 |
| `GET` | `/api/v1/app/records` | 支持查询当前用户未删除记录列表，支持 `type`、`startAt`、`endAt`、`cursor` 和 `limit`。 | `RecordControllerTest` 覆盖基础列表、跨用户隔离、发生时间范围过滤、非法时间范围、游标分页、非法游标和非法游标载荷。 | 当前为内存态仓储；后续需升级为数据库持久化、索引验证和跨进程稳定游标。 |
| `GET` | `/api/v1/app/records/{recordId}` | 支持查询当前用户记录详情，当前返回 `fileIds`、`locationId`。 | `RecordControllerTest.shouldReturnRecordDetail`、`shouldNotReadOtherUsersRecord` 和记录绑定详情测试。 | 当前非本人、已删除和不存在记录统一返回 `common.not_found`；后续需接数据库归属校验，并补完整 `files`、`location` 摘要响应。 |
| `PATCH` | `/api/v1/app/records/{recordId}` | 支持编辑文字内容、发生时间、`fileIds` 和 `locationId`，并复用素材归属和可用性校验；更新后显式写回仓储。 | `RecordControllerTest.shouldUpdateTextRecord`、`shouldUpdateRecordBindings` 和 `RecordServiceTest` 快照型仓储写回测试。 | 当前为内存态更新；后续需在数据库事务内重建 `record_files` 排序并保证失败回滚。 |
| `DELETE` | `/api/v1/app/records/{recordId}` | 支持软删除记录；删除后显式写回仓储。 | `RecordControllerTest.shouldSoftDeleteTextRecord` 和 `RecordServiceTest` 快照型仓储写回测试。 | 当前软删除只在内存态生效；生成任务已在内存态排除已删除记录，后续需接数据库 `deleted_at` 并保留同等校验。 |
| `POST` | `/api/v1/app/files/upload-token` | 返回私有桶、对象 key、模拟上传 URL；`fileId` 为纯 UUID；校验文件类型、MIME、大小；应用层已提供 `photo -> image` 数据库类型映射；已抽出 `FileRepository` 仓储边界，`db` profile 下可通过 `JdbcFileRepository` 写入 `files` 和幂等映射。 | `FileControllerTest` 覆盖成功、`fileId` UUID 格式、MIME 非法、照片超限、音频超限；`FileServiceTest` 覆盖 `photo -> image`、`audio -> audio`、上传凭证仓储原子创建和缺失上传过期时间拒绝；`JdbcFileRepositoryTest` 覆盖文件 upsert 与幂等映射 SQL 契约。 | 缺对象存储真实签名、上传存在性校验和 PostgreSQL/Flyway 实库验证。 |
| `POST` | `/api/v1/app/files/complete` | 通过仓储校验 `fileId`、归属、过期、大小、checksum，返回 `available`，迁移 uploading 状态，并让文件可用于生成任务校验。 | `FileControllerTest` 覆盖成功、checksum 不一致、大小不一致；`FileServiceTest` 覆盖完成上传显式保存；`GenerationTaskControllerTest` 覆盖已完成文件进入生成任务。 | 未查对象存储；未生成缩略图；未支持 EXIF 地点字段；完成接口幂等重放口径仍待补齐。 |
| `GET` | `/api/v1/app/files/{fileId}/download-url` | 返回当前用户可用文件的短期下载 URL，支持 `original` 和 `thumbnail` 变体；未完成上传返回 `file.upload_not_completed`，他人、不存在或已删除文件返回 `common.not_found`。 | `FileControllerTest` 覆盖可用文件下载 URL、待上传文件拒绝、他人文件拒绝和删除后拒绝。 | 当前为开发占位 URL；未接真实对象存储签名、缩略图生成和 CDN/代理策略。 |
| `DELETE` | `/api/v1/app/files/{fileId}` | `confirm=true` 时软删除当前用户可用文件；删除后下载 URL 不可获取，且不能进入新的生成任务；默认 profile 使用内存仓储，`db` profile 下可写回 `files.storage_status='deleted'` 和 `deleted_at`。 | `FileControllerTest` 覆盖成功删除、缺少确认拒绝和他人文件拒绝；`FileServiceTest` 覆盖软删除显式保存；`GenerationTaskControllerTest` 覆盖已删除文件拒绝生成。 | 仍需 PostgreSQL/Flyway 实库验证、对象存储清理和补偿队列。 |
| `POST` | `/api/v1/app/generation-tasks` | 创建任务 ID，状态固定 `queued`，无输入时报 `generation.input_empty`；已校验 `recordIds`、`fileIds`、`locationIds` 归属和可用性；相同用户和 `Idempotency-Key` 重复提交返回同一任务，并覆盖并发首次请求只创建一个任务；默认 profile 使用内存仓储，`db` profile 下可写入 `generation_tasks` 和 `idempotency_keys`。 | `GenerationTaskControllerTest` 覆盖成功、空输入失败、当前用户记录/文件/地点、他人记录/文件/地点、已删除记录/文件/地点、不存在记录/文件、省略 `recordIds`、未完成文件、跨用户幂等隔离、幂等命中前输入校验和并发幂等；`JdbcGenerationTaskRepositoryTest` 覆盖 JDBC 创建、查询、幂等映射和状态结果字段写回。 | 仍需真实 PostgreSQL/Flyway 实库验证；`recordIds`、`fileIds`、`locationIds` 后续需补数据库层批量校验；未校验额度、时间范围、照片数量；未写 Redis Stream；未接 Worker 状态流转。 |
| `GET` | `/api/v1/app/generation-tasks/{taskId}` | 返回传入 `taskId`，状态固定 `queued`，进度 0；已校验任务归属。 | `GenerationTaskControllerTest.shouldGetGenerationTaskStatus` 和 `shouldRejectOtherUsersGenerationTaskStatus`。 | 无真实状态机、错误码、结果回忆 ID；任务归属校验后续需迁移为数据库查询条件。 |
| `POST` | `/api/v1/app/locations` | 支持创建地点；相同用户和 `Idempotency-Key` 重复提交返回同一地点；校验经纬度和时间范围。 | `LocationControllerTest` 覆盖创建、幂等、跨用户幂等隔离、非法经纬度、缺失坐标、时间倒置和失败更新不污染原数据。 | 当前为内存态仓储；未持久化；未校验枚举；生成任务已有内存态 `locationIds` 校验，数据库持久化后仍需落库校验。 |
| `GET` | `/api/v1/app/locations` | 支持查询当前用户未删除地点列表，支持 `placeType`、`startAt`、`endAt`、`cursor` 和 `limit`。 | `LocationControllerTest` 覆盖当前用户列表、游标分页、非法游标、非法游标载荷、非法 cursor ID 和非法时间参数。 | 当前为内存态仓储；后续需升级为数据库持久化、索引验证和跨进程稳定游标。 |
| `PATCH` | `/api/v1/app/locations/{locationId}` | 支持编辑地点字段；非本人、已删除和不存在地点统一返回 `common.not_found`。 | `LocationControllerTest.shouldUpdateLocation` 和 `shouldNotUpdateOtherUsersLocation`。 | 当前未持久化，后续需在数据库层保留对象级授权和软删除过滤。 |
| `DELETE` | `/api/v1/app/locations/{locationId}` | 支持软删除地点；删除后列表不返回。 | `LocationControllerTest.shouldSoftDeleteLocation` 和 `shouldNotDeleteOtherUsersLocation`。 | 当前软删除只在内存态生效；后续需接数据库 `deleted_at` 并确保新生成任务排除已删除地点。 |

### 2.3 Web 公开分享接口

| 方法 | 路径 | 当前实现 | 测试覆盖 | M3 缺口 |
|---|---|---|---|---|
| `GET` | `/api/v1/web/shares/{shareToken}` | 返回固定的公开分享内容，状态固定 `active`。 | `PublicShareControllerTest.shouldReturnPublicShareByToken`。 | 未校验 token、分享状态、过期、回忆软删除、用户注销；未做公开字段白名单。 |
| `POST` | `/api/v1/web/shares/{shareToken}/reports` | 返回随机举报 ID，状态 `pending`。 | `PublicShareControllerTest.shouldSubmitShareReport`。 | 未校验分享 token 是否可解析、举报原因枚举、幂等重放、限流、后台处理队列。 |

## 3. M3 仍缺的 P0 接口优先级

### P0-1：补齐记录读写闭环

记录是素材入口，也是生成任务的输入基础。下一批优先完成记录列表、详情、编辑、删除，并把创建记录从临时返回升级为持久化。

| 方法 | 路径 | 用途 |
|---|---|---|
| `GET` | `/api/v1/app/records` | 查询当前用户记录列表。 |
| `GET` | `/api/v1/app/records/{recordId}` | 查询记录详情。 |
| `PATCH` | `/api/v1/app/records/{recordId}` | 编辑记录内容、关联文件和地点。 |
| `DELETE` | `/api/v1/app/records/{recordId}` | 软删除记录。 |

建议请求字段：

| 接口 | 请求字段 |
|---|---|
| `GET /records` | `type`、`startAt`、`endAt`、`cursor`、`limit`。 |
| `GET /records/{recordId}` | 路径参数 `recordId`。 |
| `PATCH /records/{recordId}` | `textContent`、`fileIds`、`locationId`、`occurredAt`。 |
| `DELETE /records/{recordId}` | `confirm`。 |

建议响应字段：

| 接口 | 响应字段 |
|---|---|
| `GET /records` | `items[].recordId`、`type`、`textContent`、`files`、`location`、`occurredAt`、`createdAt`、`pageInfo.nextCursor`、`pageInfo.hasMore`。 |
| `GET /records/{recordId}` | `recordId`、`type`、`textContent`、`transcript`、`files`、`location`、`occurredAt`、`createdAt`、`updatedAt`。 |
| `PATCH /records/{recordId}` | `recordId`、`updatedAt`。 |
| `DELETE /records/{recordId}` | `recordId`、`deletedAt`。 |

鉴权要求：必须登录；所有 `recordId`、`fileIds`、`locationId` 必须归属当前用户。

幂等要求：创建接口继续要求 `Idempotency-Key`；编辑和删除可不强制幂等键，但删除重复提交应返回同一删除状态或 `common.not_found`，口径需统一。

错误码：

| 错误码 | HTTP | 触发条件 |
|---|---:|---|
| `common.unauthorized` | 401 | 未登录或 token 无效。 |
| `common.invalid_request` | 400 | 时间范围、分页参数、字段格式非法。 |
| `record.content_empty` | 400 | 文字记录无有效内容。 |
| `common.forbidden` | 403 | 访问其他用户记录、文件或地点。 |
| `common.not_found` | 404 | 记录不存在或已软删除。 |
| `record.deleted` | 409 | 已删除记录被用于编辑或生成。 |

### P0-2：补齐位置接口

位置是 M3 生成素材之一。当前已落地内存态位置 CRUD 和生成任务 `locationIds` 归属/软删除校验，可用于客户端和生成任务前置联调；但生成任务仍无法可靠校验数据库中的 `locationIds` 归属和软删除状态，后续必须升级为 PostgreSQL 持久化。

| 方法 | 路径 | 用途 |
|---|---|---|
| `POST` | `/api/v1/app/locations` | 创建基础地点或手动地点。 |
| `GET` | `/api/v1/app/locations` | 查询地点列表。 |
| `PATCH` | `/api/v1/app/locations/{locationId}` | 编辑地点。 |
| `DELETE` | `/api/v1/app/locations/{locationId}` | 软删除地点。 |

建议请求字段：`name`、`latitude`、`longitude`、`address`、`placeType`、`source`、`startedAt`、`endedAt`；列表支持 `startAt`、`endAt`、`placeType`、`cursor`、`limit`。

建议响应字段：`locationId`、`name`、`latitude`、`longitude`、`address`、`placeType`、`source`、`startedAt`、`endedAt`、`createdAt`、`updatedAt`、`deletedAt`。

鉴权要求：必须登录；所有地点只允许当前用户访问。

幂等要求：创建接口要求 `Idempotency-Key`；编辑、删除不强制，但删除要能承受重复请求。

错误码：

| 错误码 | HTTP | 触发条件 |
|---|---:|---|
| `common.invalid_request` | 400 | 经纬度越界、时间范围非法、枚举非法。 |
| `common.unauthorized` | 401 | 未登录。 |
| `common.forbidden` | 403 | 地点不归属当前用户。 |
| `common.not_found` | 404 | 地点不存在或已软删除。 |

### P0-3：文件仓储边界已落地，后续升级真实对象存储与实库验证

文件上传安全切片已完成大小限制、下载 URL、软删除、生成任务 `fileIds` 输入校验、`FileRepository` 仓储边界和首个 `JdbcFileRepository` 切片；下一批文件 P0 重点应升级真实对象存储签名、对象存在性校验、PostgreSQL/Flyway 实库验证、缩略图和删除补偿，便于后续接入记录、回忆、分享。

| 方法 | 路径 | 用途 |
|---|---|---|
| `GET` | `/api/v1/app/files/{fileId}/download-url` | 获取私密文件短期下载 URL。 |
| `DELETE` | `/api/v1/app/files/{fileId}` | 删除文件元数据和对象存储引用。 |

建议请求字段：下载 URL 使用 `variant`，可取 `original`、`thumbnail`；删除使用 `confirm`。

建议响应字段：下载 URL 返回 `fileId`、`downloadUrl`、`expiresAt`；删除返回 `fileId`、`deletedAt`。

鉴权要求：必须登录；文件必须归属当前用户且状态为 `available`。

幂等要求：下载 URL 不要求幂等；当前内存态删除重复提交返回 `common.not_found`，后续落库时可按产品口径决定是否返回同一删除状态。

错误码：

| 错误码 | HTTP | 触发条件 |
|---|---:|---|
| `common.invalid_request` | 400 | `variant` 或 `confirm` 非法。 |
| `common.unauthorized` | 401 | 未登录。 |
| `common.forbidden` | 403 | 文件不归属当前用户。 |
| `common.not_found` | 404 | 文件不存在或已软删除。 |
| `file.upload_not_completed` | 400 | 文件未完成上传或状态不可用。 |

### P0-4：补齐生成任务重试、取消和真实状态流转

当前生成任务只返回固定状态，尚未形成 AI 闭环。下一批应优先把任务持久化、输入快照、状态流转和用户操作补齐。

| 方法 | 路径 | 用途 |
|---|---|---|
| `POST` | `/api/v1/app/generation-tasks/{taskId}/retry` | 重试失败任务。 |
| `POST` | `/api/v1/app/generation-tasks/{taskId}/cancel` | 取消排队中任务。 |

建议请求字段：重试使用 `retryReason`；取消使用 `cancelReason`。

建议响应字段：重试返回 `taskId`、`status`、`retryCount`、`quotaCharged`、`queuedAt`；取消返回 `taskId`、`status`、`quotaRefunded`、`cancelledAt`。

鉴权要求：必须登录；`taskId` 必须归属当前用户。

幂等要求：重试要求 `Idempotency-Key`；取消接口可按 `taskId + 用户 + 目标状态` 幂等处理，重复取消返回当前取消结果。

错误码：

| 错误码 | HTTP | 触发条件 |
|---|---:|---|
| `common.invalid_request` | 400 | 请求字段非法。 |
| `common.unauthorized` | 401 | 未登录。 |
| `common.forbidden` | 403 | 任务不归属当前用户。 |
| `common.not_found` | 404 | 任务不存在。 |
| `generation.input_empty` | 400 | 输入快照无可用素材。 |
| `generation.quota_insufficient` | 402 | 额度不足。 |
| `generation.task_running` | 409 | 同输入范围已有运行中任务或幂等冲突。 |
| `generation.task_timeout` | 504 | Worker 超时后查询到超时失败。 |

### P0-5：补齐回忆接口

回忆接口是“生成结果可编辑保存”的核心，目前完全缺失。没有回忆接口，M3 闭环无法进入分享设置。

| 方法 | 路径 | 用途 |
|---|---|---|
| `GET` | `/api/v1/app/memories` | 查询回忆列表。 |
| `GET` | `/api/v1/app/memories/{memoryId}` | 查询回忆详情。 |
| `PATCH` | `/api/v1/app/memories/{memoryId}` | 编辑回忆标题、正文、时间线、照片和封面。 |
| `POST` | `/api/v1/app/memories/{memoryId}/save` | 保存 AI 生成草稿。 |
| `DELETE` | `/api/v1/app/memories/{memoryId}` | 软删除回忆并使分享失效。 |

建议请求字段：列表使用 `startDate`、`endDate`、`visibility`、`cursor`、`limit`；编辑使用 `title`、`summary`、`content`、`timeline`、`fileIds`、`coverFileId`；保存和删除使用 `confirm`。

建议响应字段：`memoryId`、`title`、`summary`、`content`、`timeline`、`files`、`coverFile`、`locationSummary`、`visibility`、`status`、`generatedAt`、`savedAt`、`updatedAt`、`deletedAt`、`publicShareSynced`、`shareDisabled`。

鉴权要求：必须登录；`memoryId`、`fileIds`、`coverFileId` 必须归属当前用户。

幂等要求：保存草稿要求 `Idempotency-Key`；删除按 `memoryId + 用户 + deleted` 幂等处理。

错误码：

| 错误码 | HTTP | 触发条件 |
|---|---:|---|
| `common.invalid_request` | 400 | 内容结构、时间线、文件列表非法。 |
| `common.unauthorized` | 401 | 未登录。 |
| `common.forbidden` | 403 | 回忆或文件不归属当前用户。 |
| `common.not_found` | 404 | 回忆不存在或已软删除。 |
| `common.conflict` | 409 | 草稿状态不可保存、公开同步冲突。 |

### P0-6：补齐 App 侧公开分享管理

当前只有 Web 侧公开读取和举报，没有 App 侧创建、查询、更新、关闭分享。M3 需要用户主动生成分享链接。

| 方法 | 路径 | 用途 |
|---|---|---|
| `POST` | `/api/v1/app/memories/{memoryId}/public-share` | 创建或开启公开分享。 |
| `GET` | `/api/v1/app/public-shares/{shareId}` | 查询分享配置。 |
| `PATCH` | `/api/v1/app/public-shares/{shareId}` | 更新公开范围。 |
| `POST` | `/api/v1/app/public-shares/{shareId}/disable` | 用户关闭分享。 |

建议请求字段：创建和更新使用 `title`、`description`、`coverFileId`、`publicFileIds`、`expiresAt`；关闭使用 `reason`。

建议响应字段：`shareId`、`memoryId`、`shareToken`、`shareUrl`、`status`、`viewCount`、`expiresAt`、`updatedAt`、`disabledAt`。

鉴权要求：必须登录；回忆、分享、封面和公开文件都必须归属当前用户。

幂等要求：创建接口要求 `Idempotency-Key`；关闭接口按 `shareId + disabled` 幂等。

错误码：

| 错误码 | HTTP | 触发条件 |
|---|---:|---|
| `common.invalid_request` | 400 | 公开字段非法、过期时间非法。 |
| `common.unauthorized` | 401 | 未登录。 |
| `common.forbidden` | 403 | 分享、回忆或文件不归属当前用户。 |
| `common.not_found` | 404 | 分享或回忆不存在。 |
| `share.inactive` | 410 | 分享已关闭、过期、下架或回忆已删除。 |

### P0-7：补齐 Web 分享失效页、社交预览和访问计数

Web 分享读取已存在固定返回，但 M3 公开传播闭环需要失效页和预览字段，至少要保证关闭分享、删除回忆、账号注销后的访问不会泄露内容。

| 方法 | 路径 | 用途 |
|---|---|---|
| `GET` | `/api/v1/web/shares/{shareToken}/inactive` | 读取失效页展示信息。 |
| `GET` | `/api/v1/web/shares/{shareToken}/open-graph` | 获取社交预览字段。 |
| `POST` | `/api/v1/web/shares/{shareToken}/view` | 记录分享页访问。 |

建议请求字段：失效页和社交预览使用路径参数 `shareToken`；访问计数使用 `visitorDeviceId`、`referer`、`userAgent`。

建议响应字段：失效页返回 `reasonCode`、`reasonText`、`downloadAppUrl`；社交预览返回 `title`、`description`、`coverImageUrl`、`url`、`siteName`；访问计数返回 `viewRecorded`、`viewCount`。

鉴权要求：无需登录；必须校验 `shareToken` 状态和公开白名单。

幂等要求：访问计数可按 `shareToken + visitorDeviceId + 时间窗口` 去重；失效页和社交预览不要求幂等。

错误码：

| 错误码 | HTTP | 触发条件 |
|---|---:|---|
| `common.invalid_request` | 400 | `visitorDeviceId` 缺失或字段超长。 |
| `common.not_found` | 404 | token 不存在且不能解析为历史分享。 |
| `share.inactive` | 410 | 分享关闭、过期、下架、回忆删除或账号注销。 |
| `common.rate_limited` | 429 | 访问计数或预览抓取触发限流。 |

### P0-8：补齐账号信息、刷新登录态、退出和注销入口

账号注销是 M3 后到 M4 的提审关键路径，但它会影响分享失效和新生成禁用，建议在 M3 后半段提前接入核心状态。

| 方法 | 路径 | 用途 |
|---|---|---|
| `POST` | `/api/v1/app/auth/token/refresh` | 刷新登录态。 |
| `POST` | `/api/v1/app/auth/logout` | 退出登录。 |
| `GET` | `/api/v1/app/account/me` | 获取当前账号信息。 |
| `PATCH` | `/api/v1/app/account/me` | 修改昵称和头像。 |
| `GET` | `/api/v1/app/account/deletion/status` | 查询账号注销状态。 |
| `POST` | `/api/v1/app/account/deletion/request` | 发起账号注销。 |
| `POST` | `/api/v1/app/account/deletion/cancel` | 取消注销请求。 |

建议请求字段：刷新使用 `refreshToken`、`deviceId`；退出使用 `deviceId`；账号编辑使用 `nickname`、`avatarFileId`；注销请求使用 `reason`、`smsCode`、`smsRequestId`；取消使用 `requestId`。

建议响应字段：账号返回 `userId`、`nickname`、`avatarUrl`、`phoneMasked`、`memberLevel`、`status`；注销返回 `requestId`、`status`、`requestedAt`、`scheduledDeleteAt`、`canCancel`、`cancelledAt`。

鉴权要求：刷新接口使用 refresh token；其他账号接口必须登录；注销请求需要二次短信校验。

幂等要求：注销请求建议用 `userId + active deletion request` 幂等，重复请求返回已有进行中请求；取消按 `requestId` 幂等。

错误码：

| 错误码 | HTTP | 触发条件 |
|---|---:|---|
| `common.invalid_request` | 400 | 字段格式非法。 |
| `common.unauthorized` | 401 | token 无效或过期。 |
| `auth.sms_code_invalid` | 400 | 二次验证码错误或过期。 |
| `account.deleting` | 403 | 注销处理中禁止发起新生成、新分享等操作。 |
| `common.conflict` | 409 | 已存在进行中注销请求或取消窗口已过。 |

### P0-9：补齐客户端配置与合规只读接口

这些接口不直接形成 AI 闭环，但会影响登录协议版本、权限说明和提审材料一致性。建议作为低复杂度 P0 穿插实现。

| 方法 | 路径 | 用途 |
|---|---|---|
| `GET` | `/api/v1/app/config/client` | 获取客户端远程配置。 |
| `GET` | `/api/v1/app/config/policies` | 获取协议和隐私政策链接。 |
| `POST` | `/api/v1/app/compliance/consent` | 记录用户协议同意。 |
| `GET` | `/api/v1/app/compliance/permissions` | 获取权限说明。 |

建议请求字段：配置接口使用 `platform`、`appVersion`、`channel`；协议和权限说明使用 `platform`、`appVersion`；同意记录使用 `privacyPolicyVersion`、`userAgreementVersion`、`personalInfoListVersion`、`sdkListVersion`、`deviceId`。

建议响应字段：配置返回 `maxPhotoCount`、`maxDateRangeDays`、`enabledLoginProviders`、`styleOptions`、`policyVersions`；协议返回各政策 URL；权限返回 `permissions`、`updatedAt`；同意记录返回 `consentId`、`consentedAt`。

鉴权要求：配置、协议、权限说明可无登录；同意记录可无登录，登录后绑定当前用户。

幂等要求：同一 `deviceId + policyVersions` 可幂等返回已有 `consentId`。

错误码：

| 错误码 | HTTP | 触发条件 |
|---|---:|---|
| `common.invalid_request` | 400 | 平台、版本、协议版本非法。 |
| `common.not_found` | 404 | 无匹配配置或政策版本。 |

## 4. 后端边界提醒

### 4.1 跨用户访问

- 所有 App 侧资源查询和写操作必须以 `AuthContext.currentUserRequired().userId()` 为边界，不允许信任请求体中的 `userId`；缺少认证上下文时必须返回 `common.unauthorized`。
- `recordId`、`fileId`、`locationId`、`taskId`、`memoryId`、`shareId` 在 Service 层必须统一做归属校验；Controller 层只负责参数接收。
- 列表接口必须默认带 `user_id = 当前用户` 和 `deleted_at is null` 条件，避免游标分页跨用户串数据。
- Web 公开分享接口不得复用 App 私密详情响应，只能读取公开分享快照或公开字段白名单。

### 4.2 软删除

- 记录、地点、文件、回忆建议使用 `deleted_at` 软删除；被软删除的数据不得进入新的生成任务输入快照。
- 删除回忆必须同步关闭或失效对应公开分享，并刷新公开缓存。
- 删除文件时要区分私密原始素材和公开分享副本；公开副本的清理要按分享状态和合规保留要求处理。
- 生成任务创建时要冻结输入快照，后续源数据删除时应让新任务拒绝，已运行任务按快照版本和状态规则处理。

### 4.3 分享失效

- 分享页读取必须同时校验 `public_share.status`、`expires_at`、`memory.deleted_at`、`user.status`。
- 分享关闭、过期、后台下架、回忆删除、账号注销后，Web 接口应统一返回 `share.inactive` 或失效页信息，不能泄露原回忆标题、正文、图片、昵称。
- 分享 token 需要不低于 128 bit 随机熵，不能由 `shareId`、`memoryId`、手机号等可推断数据派生。
- 社交预览接口也必须遵循分享失效逻辑，不能在正文接口失效后仍返回封面、标题或摘要。

### 4.4 账号注销

- 账号进入 `deleting` 后，应禁止新生成任务、新公开分享、新文件上传凭证等会扩大数据面的操作。
- 注销生效时必须让所有公开分享立即失效，并触发 CDN 或公开缓存刷新。
- 私密记录、素材、位置、回忆应按合规策略删除或匿名化；审计日志和投诉处理记录如需保留，必须脱敏且不得反向识别用户。
- refresh token 和所有设备 access token 必须吊销，注销完成后不允许通过短信或第三方登录重新激活同一账号，除非产品明确设计恢复窗口。

## 5. 下一批建议排序

| 顺序 | 建议批次 | 目标 | 原因 |
|---:|---|---|---|
| 1 | 记录数据库持久化、`record_files` 落库和数据库层游标分页 | 基于已抽出的 `RecordRepository` 契约新增 JDBC/Flyway/PostgreSQL 实现，把当前内存态记录 CRUD 与绑定契约升级为可跨进程、可联调、可支撑生成任务的真实仓储。 | 当前已具备最小接口闭环、内存态文件/地点绑定、时间范围/游标分页、仓储边界和 `recordIds` 内存态生成输入校验，但没有数据库持久化、完整素材摘要响应和关系表落库。 |
| 2 | 位置持久化、数据库层游标分页与生成输入数据库校验 | 将当前内存态地点仓储升级为 PostgreSQL，并让生成任务创建时基于数据库校验 `locationIds` 归属和软删除状态。 | 位置 CRUD、内存态游标分页和内存态生成输入校验已可联调，但仍不能作为真实生成输入授权依据。 |
| 3 | 文件实库验证、真实对象存储签名和删除补偿 | 让记录详情、回忆详情能展示真实素材，并让生成任务基于持久化文件状态做输入校验。 | 当前已具备 UUID `fileId`、仓储边界、首个 JDBC 切片、下载 URL、软删除和 `fileIds` 校验，但仍缺真实对象存储、PostgreSQL/Flyway 实库验证、缩略图、清理补偿和完整状态机。 |
| 4 | 生成任务持久化、重试、取消、状态机 | 让 AI 任务从固定返回进入真实闭环。 | 直接影响 M3 核心价值验证和次数返还。 |
| 5 | 回忆列表、详情、编辑、保存、删除 | 承接 Worker 结果并支持用户二次编辑。 | 没有回忆接口就无法进入分享管理。 |
| 6 | App 侧公开分享管理 | 生成分享链接、更新公开范围、关闭分享。 | 当前只有 Web 读取，没有用户创建分享入口。 |
| 7 | Web 失效页、社交预览、访问计数 | 补齐传播链路和失效保护。 | 分享关闭、删除、注销后不能泄露内容。 |
| 8 | 账号信息、刷新、退出、注销状态 | 建立账号状态对生成和分享的约束。 | 注销会影响分享失效和新操作禁用。 |
| 9 | 配置和合规接口 | 补齐登录协议版本、权限说明和客户端配置。 | 低复杂度，但影响提审和客户端初始化。 |

## 6. 暂不建议放入下一批的内容

- 管理后台完整 RBAC、MFA、用户查询、任务查询、投诉处理和审计日志查询可进入 M4；M3 只需保证举报进入可持久化队列。
- AI 成本看板、运营数据看板和配置修改属于 P1/M4，不应阻塞 M3 闭环。
- 微信登录、QQ 登录可以保留契约和占位，M3 内部体验优先保证手机号登录真实可用。
## 7. 2026-06-05 P0-4 状态更新

- P0-4 中“生成任务持久化仓储边界”子切片已完成：新增生成任务仓储接口、默认内存仓储、`db` profile JDBC 仓储和 profile 隔离测试。
- 创建任务已通过仓储原子入口写入任务和幂等映射；JDBC 路径写入 `generation_tasks` 后在同一事务写入 `idempotency_keys`，并保留 `generation_tasks.user_id + idempotency_key` 的唯一索引兜底。
- 当前 `POST /api/v1/app/generation-tasks` 和 `GET /api/v1/app/generation-tasks/{taskId}` 的返回行为保持不变：创建返回 `queued`、`quotaCharged=true`、`queuedAt`，查询按当前用户范围返回或统一 `common.not_found`。
- P0-4 剩余内容继续保留：Redis Stream 写入、Worker 消费、状态机推进、重试、取消、超时治理、额度扣减补偿和真实 PostgreSQL/Flyway 实库验证。
