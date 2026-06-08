# 项目知识库

## 随忆 APP 文档决策记录

- 第一阶段产品范围聚焦“低成本记录 + 云端 AI 图文回忆生成 + 公开分享页”，不把视频生成、第三方硬件录音、复杂社交和 Google Play 上架纳入首版硬范围。
- 第一阶段主后端采用 Java Spring Boot，匹配当前主要 Java 开发背景；后端采用模块化单体优先，并拆分 Spring Boot API 与 Spring Boot Worker 两类运行进程。
- AI 图文生成、语音转写、图片摘要等高成本任务通过异步 Worker 处理；MVP 阶段任务队列优先使用 Redis Stream，后续按规模评估 RabbitMQ 或 RocketMQ。
- Go 不作为第一阶段主后端，但可作为后续视频生成、音频预处理、批量媒体转码等高性能 Worker 候选。
- 会员、支付和广告 SDK 第一阶段以字段和配置能力预留为主，不作为提审版本阻塞项；首版优先做好生成次数控制、失败返还、AI 成本监控和合规材料。

## 随忆 APP 第一阶段产品设计决策

- 第一阶段产品设计闭环确定为“登录 → 低成本记录 → 选择素材 → 云端 AI 图文回忆 → 编辑保存 → 公开分享页传播”。
- App 底部导航固定为“首页、记录、回忆、我的”；“生成”不作为底部一级导航，而是在首页、记录页、回忆页中作为上下文操作入口。
- 生成中、生成失败、分享成功等作为流程状态、弹层或反馈状态处理，不作为独立一级页面。
- 第一阶段视觉气质为轻松、真实、可信、温柔整理；主色为 `#2F8F83`，背景色为 `#F7F4EF`。
- 会员、广告、支付、视频生成不作为第一阶段视觉重点；公开分享页、回忆详情、生成配置、记录入口是高保真优先级最高的体验区域。

## 随忆 APP 研发前技术确认决策

- 研发前确认已由 Backend Architect、Mobile App Builder、Database Optimizer、Security Engineer 四个角色完成，结论沉淀在 `docs\随忆APP研发前技术确认.md`。
- 服务端确认采用 Java Spring Boot 模块化单体，API 与 Worker 分进程部署；第一阶段不拆微服务。
- Flutter 客户端确认采用 Clean Architecture、Riverpod、go_router、Dio、`flutter_secure_storage` 和 SQLite/Drift。
- 数据库确认第一阶段以 PostgreSQL 为主，不启用 PostGIS；MySQL 8 仅作为团队已有成熟运维经验时的替代方案。
- 安全确认把公开分享、对象存储、IDOR 越权、AI/ASR 第三方外发、账号注销清理列为一阶段上线前重点验收项。

## 随忆 APP 第一阶段研发启动文档

- 第一阶段后端接口清单沉淀在 `docs\随忆APP第一阶段后端接口清单.md`，覆盖用户端 API、公开分享 API、管理后台 API 和 Worker 内部任务契约。
- 第一阶段数据库 DDL 沉淀在 `docs\随忆APP第一阶段数据库DDL.md`，采用 PostgreSQL、`uuid`、enum、`jsonb`、软删除、部分索引和高熵分享 token 约束。
- 第一阶段 Flutter 工程结构沉淀在 `docs\随忆APP第一阶段Flutter工程结构.md`，明确 `app/core/shared/features` 目录、依赖、启动流程、模块拆分、本地缓存、路由和测试策略。
- 第一阶段研发任务拆解沉淀在 `docs\随忆APP第一阶段研发任务拆解.md`，按 14 到 18 周、M0 到 M5、P0/P1/P2 和各角色并行路径组织。

## 随忆 APP 第一阶段 M3 研发推进记录

- M3 第一批接口桩已覆盖短信发送、短信登录、文字记录创建、文件上传凭证、文件完成确认、生成任务创建/查询、公开分享读取和公开分享举报。
- Spring Boot 3 的未知路径异常需要处理 `NoResourceFoundException`，否则会被通用异常兜底成 500；缺失必填请求头需要处理 `MissingRequestHeaderException`，统一返回 `common.invalid_request`。
- 当前本机默认 `java -version` 仍为 Java 8，但可临时使用 `C:\Users\jingc\.vscode\extensions\redhat.java-1.54.0-win32-x64\jre\21.0.10-win32-x86_64` 作为 JDK 21 运行 API 和 Worker 测试。
- 数据库迁移已将公开分享 token 调整为只保存 `share_token_hash`，并新增 `privacy_consents` 记录隐私协议、用户协议、个人信息清单和 SDK 清单同意版本。
- Flutter 网络层已建立 `Dio` API client 占位并对齐 `/api/v1/app`、`/api/v1/web` 契约；本机缺 Flutter/Dart SDK，暂不能运行客户端测试。
- M3 最小鉴权切片使用 `AppAuthenticationInterceptor` 保护 `/api/v1/app/**`，排除短信登录、健康检查、配置和合规公开接口；研发态 `AccessTokenVerifier` 仅接受 `access_test-token` 和合法 `access_user_<key>`，并映射为稳定 UUID 字符串，未知 `access_*` 必须拒绝；后续必须限制到 `local/test` profile 或替换真实 JWT 校验。
- 文件上传大小限制必须按 `fileType` 显式配置，不允许只校验图片类型；当前 `photo` 上限为 30MB，`audio` 上限为 50MB，新增文件类型时必须同步增加大小上限和回归测试。
- M3 下一批研发确认文档已沉淀到 `docs/dev/随忆APP_M3后端接口缺口与优先级.md`、`docs/dev/随忆APP_M3Flutter客户端任务拆解.md`、`docs/dev/随忆APP_M3数据库模型复核与迁移建议.md` 和 `docs/security/随忆APP_M3安全验收关口.md`。
- M3 记录模块已落地内存态最小 CRUD：创建幂等、列表、详情、编辑、软删除和跨用户不可读；记录创建和编辑已支持 `fileIds`、`locationId` 绑定，并复用文件/地点模块归属、可用状态和软删除校验；`PATCH` 中 `fileIds: []` 表示清空文件绑定，`locationId: null` 表示清空地点绑定，`fileIds` 按传入顺序稳定去重；记录列表已支持 `type`、`startAt`、`endAt`、`cursor` 和 `limit`，游标使用 `occurredAt + recordId` 生成并按倒序稳定翻页；该实现用于联调前闭环验证，后续必须替换为 PostgreSQL 仓储并保留同等测试覆盖。
- 研发期 `AccessTokenVerifier` 支持 `access_user_` 测试用户映射时，后缀必须限制为 `[A-Za-z0-9_-]{1,64}`，并通过 `UUID.nameUUIDFromBytes("suiyi-dev-user:" + userKey)` 转为稳定 UUID，避免测试用户 ID 进入对象存储路径、幂等 scope 或日志时携带路径/分隔符等危险字符。
- 研发态短信登录签发的 `accessToken` 必须能被 `AccessTokenVerifier` 解析回登录响应里的同一 `userId`，避免登录用户在后续受保护接口中被错误归到默认研发用户。
- Service 层不得在 `AuthContext` 为空时回退默认研发用户；文件、地点、记录和生成任务 Service 必须通过 `AuthContext.currentUserRequired()` 显式拒绝无上下文调用，直接调用测试要覆盖 `common.unauthorized`。
- M3 位置模块已落地内存态最小 CRUD：创建幂等、列表、编辑、软删除、用户隔离、经纬度校验、时间范围校验、失败更新原子性校验和列表游标分页；位置列表已支持 `placeType`、`startAt`、`endAt`、`cursor` 和 `limit`，游标使用 `createdAt + locationId` 生成并按倒序稳定翻页；当前用于联调切片，后续必须接 PostgreSQL、幂等键落库，并在记录和生成任务引用 `locationIds` 前做归属和软删除校验。
- M3 文件模块已补齐下载 URL 与软删除接口，并抽出 `FileRepository` 仓储边界和首个 `JdbcFileRepository` 切片；完成上传后 uploading 状态会迁移为 available 并保存 objectKey，下载 URL 只允许当前用户可用文件获取，未完成上传返回 `file.upload_not_completed`，他人、不存在或已删除文件返回 `common.not_found`。
- 对内存态或数据库态 PATCH 更新，要先合并候选值并完成跨字段校验，再一次性写回，避免失败请求留下部分字段更新；对应回归测试应验证失败后原数据不变。
- 生成任务使用 `locationIds` 前必须调用位置模块统一校验当前用户归属和未软删除状态；当前内存态已覆盖，他人地点、已删除地点和不存在地点统一返回 `common.not_found`，避免资源枚举。
- 生成任务使用 `recordIds` 前必须调用记录模块统一校验当前用户归属和未软删除状态；当前内存态已覆盖他人记录、已删除记录、不存在记录和省略 `recordIds` 的边界，后续切 PostgreSQL 时必须保留同等对象级授权。
- 生成任务使用 `fileIds` 前必须调用文件模块统一校验当前用户归属和可用状态；当前仓储边界已覆盖当前用户已完成文件、他人文件、已删除文件、未完成文件和不存在文件，未完成文件返回 `file.upload_not_completed`，他人、已删除或不存在文件返回 `common.not_found`；切到 `db` profile 后应继续通过用户范围 `available/uploading` 查询保留同等对象级授权。
- 生成任务创建必须先完成输入素材归属和可用性校验，再处理幂等返回；当前内存态仓储已用 `userId + Idempotency-Key` 做幂等 scope，并补并发首次请求只创建一个任务的回归测试，后续落 PostgreSQL 时必须用事务和唯一约束保留同等语义。
- 记录持久化第一刀建议先落 `records` 与 `record_files`，复用 `files`、`locations` 做只读校验；研发态用户 ID 已输出 UUID 兼容字符串，落库前仍需补 `users` 种子或真实账号记录、JDBC/Flyway/PostgreSQL 依赖，并用事务保证 `record_files` 与 `records/files` 的用户归属一致。
- 记录持久化接入数据库前应先稳定仓储边界：`RecordService` 负责鉴权、业务校验、游标和响应映射，`RecordRepository` 负责记录与幂等映射存取；后续用 `JdbcRecordRepository` 替换内存实现时必须保留现有幂等、软删除、跨用户隔离和 `occurredAt + recordId` 游标语义。
- 仓储契约不能隐含“返回可变活对象”语义；`RecordService` 更新或软删除记录后必须显式调用 `recordRepository.save(record)`，并用快照型 fake repository 测试防止 JDBC 仓储实现时出现写回遗漏。
- 创建记录落库时，`RecordService` 必须调用 `RecordRepository.saveCreatedRecord(record, idempotencyScope)`；JDBC 实现必须在同一事务里完成 `records` upsert、`record_files` 重建和 `idempotency_keys` 映射写入，避免记录已提交但幂等映射缺失导致重复创建。
- 本地真实 PostgreSQL 联调可启用 `db,db-dev` profiles；`db-dev` 会额外加载 `database/dev-seeds/R__dev_users.sql`，为 `access_test-token` 和 `access_user_other-user` 对应的稳定 UUID 写入 `users` 种子，避免研发态记录落库被 `users.id` 外键阻塞。
- 文件 ID 需要与数据库 `uuid` 主键保持一致，API 返回的 `fileId` 不应带 `file_` 等前缀；如果产品层需要可读前缀，应新增单独 `public_id` 字段，不要污染内部外键。
- API 层的 `fileType=photo` 与数据库枚举 `file_type='image'` 不一致时，优先在应用层做显式映射；当前 `FileService.toDatabaseFileType("photo")` 返回 `image`，后续 JDBC/Flyway 落库实现需复用该边界，不要临时手写映射。
- 文件上传凭证的幂等映射应通过 `FileRepository.saveCreatedFile(file, idempotencyScope)` 原子写入；JDBC 实现当前将上传过期时间存入 `files.metadata.uploadExpiresAt`，真实对象存储签名接入前不要为研发态签名字段新增迁移。
- 生成任务仓储切片已落地：`GenerationTaskService` 通过 `GenerationTaskRepository` 创建和查询任务，默认 profile 使用 `InMemoryGenerationTaskRepository`，`db` profile 使用 `JdbcGenerationTaskRepository` 写入 `generation_tasks` 和 `idempotency_keys`。
- 生成任务创建顺序必须保持为先校验输入素材，再处理幂等返回；同用户同 `Idempotency-Key` 应返回同一任务，跨用户同 key 必须隔离。
- 生成任务内部幂等 scope 使用 `userId:generation_task:Idempotency-Key`，避免和记录、文件、地点等其他资源复用同一请求头时冲突。
- 生成任务数据库仓储切片不等同于 AI 异步闭环完成；Redis Stream、Worker 状态流转、重试、取消、真实 PostgreSQL/Flyway 实库验证仍是后续任务。
