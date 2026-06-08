# 随忆 APP 研发前技术确认

## 1. 文档目的

本文档用于在正式研发前统一确认随忆 APP 第一阶段的服务端架构、Flutter 客户端架构、数据模型和安全威胁建模，作为后续概要设计、接口设计、数据库设计、任务拆解和上线验收的输入。

确认日期：2026-06-04。

确认角色：

- Backend Architect：确认服务端架构。
- Mobile App Builder：确认 Flutter 客户端架构。
- Database Optimizer：确认数据模型。
- Security Engineer：完成威胁建模。

## 2. 研发前总确认结论

第一阶段继续聚焦以下核心闭环：

```text
登录 → 低成本记录 → 选择素材 → 云端 AI 图文回忆 → 编辑保存 → 公开分享页传播
```

研发前确认后的技术栈如下：

| 层级 | 确认技术方案 | 说明 |
|---|---|---|
| 移动端 | Flutter | 一套代码覆盖 iOS 中国区和国内 Android 渠道。 |
| 客户端架构 | Clean Architecture + Riverpod + go_router + Dio | 按业务模块组织，状态、路由、网络和本地缓存统一治理。 |
| 服务端 | Java Spring Boot | 模块化单体优先，降低第一阶段复杂度。 |
| 异步任务 | Spring Boot Worker + Redis Stream | API 与 Worker 分进程部署，承载 AI 生成、ASR、图片摘要和补偿任务。 |
| Web | Next.js | 负责公开分享页、社交预览抓取和管理后台前端。 |
| 数据库 | PostgreSQL | 第一阶段主数据库，使用 `jsonb`、部分索引和时间查询能力。 |
| 空间能力 | 第一阶段不启用 PostGIS | 先使用普通经纬度字段，后续旅行地图或轨迹分析再启用。 |
| 文件存储 | 国内对象存储 | 使用私有桶、短期签名 URL、公开资源隔离。 |
| AI/ASR | 云端服务 | 服务端统一封装，优先摘要后调用，控制成本和隐私外发范围。 |

第一阶段明确不进入硬研发范围的能力：

- 视频生成。
- 第三方硬件录音设备接入。
- Google Play 上架。
- 完整会员购买。
- 支付闭环。
- 广告 SDK 正式接入。
- 复杂社交关系和公共内容社区。

## 3. Backend Architect 确认：服务端架构

### 3.1 架构结论

第一阶段服务端采用 **Java Spring Boot 模块化单体 + 独立 Worker 进程**，不拆微服务。

- Spring Boot API 负责登录鉴权、用户请求、记录管理、素材元数据、生成任务创建、回忆编辑保存、公开分享开关、后台接口和系统配置。
- Spring Boot Worker 负责消费 Redis Stream 任务，执行语音转写、图片摘要、AI 图文生成、失败重试、超时补偿，并回写任务状态和回忆草稿。
- Next.js 负责公开分享页 SSR、社交预览抓取和管理后台前端，不直接承载核心业务规则，不直接写业务库，统一通过 Spring Boot API 访问数据。

### 3.2 服务端模块边界

| 模块 | 第一阶段职责 |
|---|---|
| 认证模块 | 手机号验证码、微信登录、QQ 登录、登录态刷新、退出登录、账号注销、审核测试账号、管理员登录。 |
| 记录模块 | 文字、语音、照片、位置记录；记录编辑、删除、筛选；删除后禁止进入新生成任务。 |
| 素材模块 | 上传凭证、上传完成确认、文件元数据、缩略图、照片 EXIF、音频文件、文件软删除。 |
| AI 生成模块 | 生成次数校验、输入范围校验、素材聚合、任务入队、任务状态机、重试与次数返还。 |
| 回忆模块 | 回忆草稿、标题和正文编辑、照片编辑、保存、删除、私密状态、公开状态。 |
| 分享模块 | 不可猜测分享 token、公开范围快照、分享页状态、失效页、投诉举报、管理员下架。 |
| 通知模块 | 第一阶段以站内状态和客户端轮询为主，预留 App 推送能力。 |
| 运营后台模块 | 用户查询、生成任务查询、投诉处理、分享页下架、基础数据看板、审计日志。 |
| 系统配置模块 | 免费生成次数、照片数量上限、时间范围上限、AI 服务开关、成本阈值、广告和会员预留配置。 |

### 3.3 关键接口与任务流

**记录上传流**

```text
客户端创建记录
  ↓
如有文件，先向 API 获取上传凭证
  ↓
客户端直传对象存储
  ↓
客户端调用上传完成确认接口
  ↓
API 保存 records、files、locations 元数据
```

**AI 生成任务流**

```text
客户端选择时间范围、数据来源、照片、地点、风格
  ↓
API 校验登录态、素材归属、删除状态、次数额度、成本限制
  ↓
API 创建 generation_tasks
  ↓
API 写入 Redis Stream
  ↓
Worker 消费任务并标记处理中
  ↓
Worker 聚合文字、语音转写、图片摘要、地点摘要
  ↓
Worker 调用云端 AI
  ↓
Worker 保存回忆草稿并标记成功
  ↓
客户端轮询任务状态并进入回忆详情
```

**公开分享访问流**

```text
用户在 App 内主动开启公开分享
  ↓
API 生成高熵 share_token
  ↓
Next.js 通过 token 查询公开内容
  ↓
仅展示用户确认公开的标题、正文、照片、昵称、生成时间
  ↓
关闭分享、删除回忆、账号注销或后台下架后统一展示失效页
```

### 3.4 服务端工程约束

- 创建生成任务必须支持客户端请求幂等键，避免重复点击导致重复扣次数和重复入队。
- 短信、登录、上传凭证、生成任务创建、分享页举报接口必须按用户、IP、设备做限流。
- Worker 重试必须有次数上限；系统原因失败不扣次数或返还次数。
- 生成任务必须有最大执行时长，超时后进入失败或补偿流程。
- 需要补偿扫描卡在 `queued`、`processing`、`retrying` 的任务，避免 Worker 宕机后任务长期悬挂。
- 删除记录后不得进入新生成任务；删除回忆或关闭公开分享后分享页立即失效。
- 账号注销后按规则清理或匿名化用户数据、记录、素材引用、位置、回忆和分享。

### 3.5 部署架构

| 组件 | 部署确认 |
|---|---|
| Spring Boot API | 独立部署，提供用户端 API、后台 API 和分享管理 API。 |
| Spring Boot Worker | 独立部署，消费 Redis Stream，执行 AI/ASR/图片摘要任务。 |
| Next.js Web | 独立部署，负责公开分享页和管理后台前端。 |
| PostgreSQL | 使用云数据库托管，配置备份、监控和慢查询分析。 |
| Redis | 使用云 Redis，承载验证码频控、缓存、Redis Stream。 |
| 对象存储 | 使用 OSS/COS/OBS 等国内对象存储，私有桶优先。 |
| CDN | 公开分享页静态资源、公开图片资源接入国内 CDN。 |
| 日志监控 | 监控 API 成功率、响应时间、队列堆积、AI 失败率、对象存储失败率、分享页访问性能。 |

## 4. Mobile App Builder 确认：Flutter 客户端架构

### 4.1 客户端架构结论

确认采用 Flutter 单客户端覆盖 iOS 中国区与国内 Android 渠道。客户端采用按业务模块组织的 Clean Architecture，避免页面、接口、缓存逻辑混杂。

推荐目录结构：

```text
lib/
  app/
    app.dart
    router.dart
    theme.dart
  core/
    network/
    storage/
    auth/
    permissions/
    upload/
    config/
    error/
  shared/
    widgets/
    utils/
    models/
  features/
    auth/
      data/
      domain/
      presentation/
    records/
    media/
    location/
    generation/
    memories/
    sharing/
    settings/
    compliance/
```

分层确认：

- `presentation`：页面、组件、状态展示、表单校验。
- `domain`：实体、业务规则、用例，例如创建记录、发起生成、保存回忆。
- `data`：API、DTO、Repository 实现、本地缓存、上传队列。

关键技术确认：

- 状态管理使用 Riverpod，页面级使用 `AsyncValue`，流程级使用 `Notifier` 或 `AsyncNotifier`。
- 路由使用 `go_router`，通过 `ShellRoute` 承载首页、记录、回忆、我的四个底部导航。
- 网络层使用 Dio + 拦截器 + Repository，统一处理 token、超时、重试、错误码映射。
- 安全存储使用 `flutter_secure_storage` 保存 token。
- 本地持久化使用 SQLite/Drift 保存草稿、上传队列、生成任务本地镜像、失败重试记录。

### 4.2 页面与导航架构

底部导航固定为四项：

- 首页：今日一句、按住说话、添加照片、最近回忆、生成建议、地点摘要提示。
- 记录：文字、语音、照片、地点记录列表，支持时间筛选、类型筛选、编辑和删除。
- 回忆：历史回忆列表、公开状态、生成中任务入口、空状态生成入口。
- 我的：账号信息、权限管理、隐私政策、用户协议、生成次数、账号注销、客服反馈。

“生成”不进入底部导航，作为上下文动作出现：

- 首页从今日记录、最近记录或 AI 生成建议进入生成配置。
- 记录页从已选记录或时间范围进入生成配置。
- 回忆页从空状态、历史回忆或重新生成入口进入生成配置。

公开分享页是 Web 能力，客户端只负责生成公开链接、预览公开范围、唤起微信、QQ 和系统分享。

### 4.3 客户端关键能力实现

| 能力 | 实现确认 |
|---|---|
| 手机号登录 | 短信验证码登录；登录前必须勾选用户协议与隐私政策。 |
| 微信/QQ 登录 | 客户端授权后交给服务端换取登录态；入口可由远程配置控制。 |
| 文字记录 | 先写入本地草稿，保存成功后创建服务端记录，网络异常保留草稿。 |
| 语音录制 | 首次点击语音入口时申请麦克风权限；按住说话；录音后进入上传队列。 |
| 语音转写 | 云端处理；转写失败时保留原始音频。 |
| 照片选择 | 只读取用户明确选择的照片，不全量扫描相册。 |
| 照片上传 | 上传前展示本次照片范围确认；压缩图、缩略图和原图策略由服务端配置控制。 |
| 地点权限 | 只申请前台定位，不做后台持续定位；生成前展示是否使用地点数据。 |
| AI 任务状态 | 保存 `taskId`，支持轮询、后台等待、失败原因展示、重试和返回配置。 |
| 回忆编辑 | 在回忆详情内编辑标题、正文和照片；已公开回忆编辑后同步公开页展示。 |
| 分享唤起 | 先创建分享 token，再展示公开内容预览；支持复制链接、微信、QQ、系统分享。 |

### 4.4 端侧缓存与离线策略

- 文字记录、回忆编辑、未完成生成配置必须保存为本地草稿。
- 音频和照片上传进入持久化上传队列，记录本地路径、文件类型、重试次数、上传状态、服务端文件 ID。
- 网络失败自动延迟重试；对象存储上传失败展示明确原因。
- 离线状态下可以继续写文字草稿、整理待上传照片和语音。
- AI 生成、语音转写、公开分享必须联网。
- token 只进入安全存储。
- 精确位置、音频、照片缓存设置过期清理。
- 普通日志不得记录手机号、token、原始语音文本和精确经纬度。
- 退出登录清理本地用户数据，账号注销后触发本地与服务端清理流程。

### 4.5 国产 Android 与 iOS 上架适配

- 启动页、引导页、首页不一次性申请权限。
- 麦克风、相册、位置、通知均在用户触发具体功能前展示业务说明，再调用系统权限。
- 首次登录前主动展示隐私政策和用户协议，不得默认勾选。
- 微信、QQ、推送、统计、崩溃监控等 SDK 在用户同意隐私政策后初始化。
- 同意隐私政策前不得采集设备标识、位置、应用列表等信息。
- 小米、vivo、OPPO、华为渠道需重点检查权限用途说明、第三方 SDK 清单、个人信息收集清单、账号注销入口、隐私政策一致性。
- 第一阶段不依赖后台持续定位和后台常驻任务。

## 5. Database Optimizer 确认：数据模型

### 5.1 数据库选型

确认第一阶段采用 PostgreSQL 作为主数据库。原因是随忆第一阶段存在 JSON 结构化输入、AI 生成摘要、时间范围查询、审计日志、公开分享状态流转等需求，PostgreSQL 的 `jsonb`、部分索引、表达式索引和时间查询能力更适合。

MySQL 8 可作为替代方案，但仅建议在团队已有成熟 MySQL 运维、备份、监控经验时使用。若使用 MySQL 8，需要把 `jsonb` 改为 `json`，部分索引改为生成列索引，状态约束主要交给应用层和迁移脚本保证。

第一阶段不启用 PostGIS。位置能力以用户确认上传的基础地点、照片 EXIF 地点、手动地点为主，不做持续轨迹、附近搜索、空间聚合。第一阶段使用 `latitude NUMERIC(9,6)` 和 `longitude NUMERIC(9,6)` 足够；第二阶段出现旅行地图回放、轨迹聚合、附近地点分析时再启用 PostGIS。

### 5.2 核心表确认

| 表名 | 作用 | 关键字段 | 关键索引与约束 |
|---|---|---|---|
| `users` | 用户主表 | `id`、`phone`、`phone_country_code`、`nickname`、`avatar_file_id`、`status`、`member_level`、`registered_at`、`last_login_at`、`deleted_at` | `phone_country_code + phone` 在未删除条件下唯一；按 `status`、`created_at`、`last_login_at` 建索引。 |
| `oauth_accounts` | 微信/QQ 账号绑定 | `user_id`、`provider`、`open_id`、`union_id`、`status`、`unbound_at` | `provider + open_id` 唯一；`provider + union_id` 条件唯一。 |
| `records` | 文字、语音、照片、位置记录 | `user_id`、`type`、`text_content`、`audio_file_id`、`transcript`、`location_id`、`occurred_at`、`status`、`deleted_at` | `user_id + occurred_at`、`user_id + type + occurred_at` 条件索引。 |
| `files` | 素材和文件元数据 | `user_id`、`bucket`、`object_key`、`file_type`、`mime_type`、`size_bytes`、`width`、`height`、`duration_ms`、`taken_at`、`thumbnail_file_id`、`storage_status` | `bucket + object_key` 唯一；按用户、类型、创建时间、拍摄时间建索引。 |
| `record_files` | 记录与素材关联 | `record_id`、`file_id`、`user_id`、`role`、`sort_order` | `record_id + file_id + role` 唯一。 |
| `locations` | 地点信息 | `user_id`、`name`、`latitude`、`longitude`、`address`、`place_type`、`source`、`started_at`、`ended_at`、`deleted_at` | `user_id + started_at`、`user_id + place_type + started_at` 索引。 |
| `generation_tasks` | AI 生成任务 | `user_id`、`task_type`、`style`、`status`、`start_date`、`end_date`、`input_snapshot`、`input_record_ids`、`input_file_ids`、`input_location_ids`、`result_memory_id`、`error_code`、`retry_count`、`quota_charged` | `user_id + created_at`、`status + created_at`、`user_id + status + created_at` 索引。 |
| `memories` | 回忆内容 | `user_id`、`generation_task_id`、`title`、`summary`、`content`、`timeline_json`、`location_summary`、`style`、`start_date`、`end_date`、`visibility`、`status`、`cover_file_id`、`deleted_at` | `generation_task_id` 唯一；`user_id + created_at` 条件索引。 |
| `memory_files` | 回忆与素材关联 | `memory_id`、`file_id`、`user_id`、`visibility`、`sort_order` | `memory_id + file_id` 唯一；公开素材按 `memory_id + visibility + sort_order` 查询。 |
| `public_shares` | 公开分享 | `memory_id`、`user_id`、`share_token`、`status`、`title`、`description`、`cover_file_id`、`view_count`、`expires_at`、`disabled_at` | `share_token` 唯一；每个回忆同一时间只允许一个活跃分享。 |
| `share_reports` | 分享投诉 | `public_share_id`、`reason`、`description`、`contact`、`status`、`handled_by`、`handled_at` | `status + created_at`、`public_share_id` 索引。 |
| `user_quotas` | 用户额度和会员预留 | `user_id`、`period`、`free_generation_limit`、`used_generation_count`、`bonus_generation_count`、`membership_plan`、`membership_status`、`period_start`、`period_end` | `user_id + period_start + period_end` 唯一。 |
| `audit_logs` | 审计日志 | `actor_type`、`actor_id`、`action`、`target_type`、`target_id`、`ip_address`、`user_agent`、`metadata`、`created_at` | 按操作者、目标对象、动作和时间建索引。 |
| `account_deletion_requests` | 账号注销请求 | `user_id`、`status`、`reason`、`requested_at`、`scheduled_delete_at`、`completed_at`、`cancelled_at`、`operator_id`、`metadata` | 同一用户只能存在一个进行中的注销请求。 |

### 5.3 状态枚举确认

| 对象 | 状态枚举 |
|---|---|
| 用户 | `active`、`disabled`、`deleting`、`deleted` |
| 第三方账号 | `bound`、`unbound` |
| 记录 | `draft`、`active`、`deleted` |
| 文件 | `uploading`、`available`、`deleted`、`archived` |
| 生成任务 | `pending`、`queued`、`processing`、`succeeded`、`failed`、`cancelled` |
| 回忆 | `draft`、`saved`、`deleted` |
| 回忆可见性 | `private`、`public` |
| 公开分享 | `active`、`disabled_by_user`、`disabled_by_admin`、`expired`、`memory_deleted` |
| 投诉 | `pending`、`processing`、`resolved`、`rejected` |
| 会员状态 | `none`、`trial`、`active`、`expired`、`cancelled` |
| 注销请求 | `requested`、`processing`、`completed`、`cancelled`、`failed` |

### 5.4 数据生命周期

- `records`、`files`、`locations`、`memories` 使用 `deleted_at` 软删除。
- 软删除后的记录、位置和素材不得进入新的 `generation_tasks`。
- 数据库只保存对象存储的 `bucket`、`object_key`、`mime_type`、尺寸、时长、缩略图关系和删除状态，不保存长期外链 URL。
- 私密素材访问时由服务端生成短期签名 URL。
- 公开分享页只暴露用户确认公开的图片资源。
- 用户发起注销后，`users.status` 进入 `deleting`，新登录、新生成、新分享能力关闭。
- 注销完成后个人可识别字段匿名化，私密记录、素材、位置、回忆按规则软删除或物理清理。
- 用户关闭分享、删除回忆或管理员下架时，`public_shares.status` 立即改为非活跃状态。
- 分享页查询时必须同时校验分享状态、回忆状态和用户状态。
- 成功生成任务长期保留用于质量分析和成本核算；失败任务保留错误信息和摘要输入，不保留不必要的原始敏感内容。

### 5.5 查询性能确认

- 首页时间线走 `records.user_id + occurred_at DESC`、`memories.user_id + created_at DESC`、`generation_tasks.user_id + status + created_at DESC`。
- 回忆列表使用游标分页，避免深分页。
- 生成任务轮询按主键查询并校验 `user_id`。
- Worker 拉任务按 `status + created_at` 查询，避免全表扫描。
- 公开分享页只按 `share_token` 查询，再联查回忆、公开素材和文件元数据。
- 管理后台查询必须有状态和时间索引，管理员查看敏感信息必须写入审计日志。

## 6. Security Engineer 确认：威胁建模

### 6.1 资产与信任边界

| 资产/组件 | 保护对象 | 信任边界 | 关键安全要求 |
|---|---|---|---|
| Flutter 客户端 | 手机号、登录态、照片、语音、位置、草稿 | 用户设备到 API | 不保存明文长期 token；权限按需申请；本地缓存保护；禁止把第三方密钥放客户端。 |
| Spring Boot API | 账号、记录、回忆、分享配置 | 公网到服务端 | 全接口鉴权；对象级授权；请求限流；统一输入校验。 |
| Spring Boot Worker | AI/ASR 任务、摘要、生成结果 | API/Redis 到 Worker 到第三方 | 任务归属校验；重试上限；敏感数据最小化外发。 |
| 对象存储/CDN | 原图、缩略图、语音文件、分享封面 | 服务端到云存储/CDN 到访问者 | 私有桶；签名 URL；禁止公开原始素材目录。 |
| 数据库 | 用户、OAuth、记录、位置、回忆、分享 token | 服务端到数据库 | 行级归属校验；敏感字段加密；软删与注销清理。 |
| AI/ASR 第三方 | 语音、照片摘要、文字摘要 | Worker 到第三方服务 | 数据脱敏或摘要后调用；供应商不用于训练；传输加密。 |
| 公开分享页 | 用户主动公开的标题、正文、图片、昵称 | 互联网访问者到 Next.js | 高熵 token；默认私密；失效即时生效；基础内容安全。 |
| 运营后台 | 用户查询、任务查询、投诉处理、下架 | 内部人员到后台 API | 独立后台账号；MFA；RBAC；敏感访问审计；禁止默认批量导出。 |

### 6.2 STRIDE 威胁清单

| 类别 | 本产品场景 | 风险等级 | 控制措施 |
|---|---|---:|---|
| 伪造 | 短信验证码撞库、微信/QQ OAuth 回调伪造、盗用分享管理接口 | 高 | 短信登录限频；OAuth `state` 和授权码一次性校验；登录态绑定过期时间；敏感操作二次校验。 |
| 篡改 | 修改 `recordId`、`memoryId`、`fileId` 访问他人数据；篡改生成任务数据源；伪造上传完成 | 高 | 所有资源按 `user_id` 做对象级授权；服务端重新校验文件归属、任务归属、分享归属。 |
| 抵赖 | 用户或管理员否认删除、公开分享、下架、查看敏感内容 | 中 | 记录不可篡改审计日志，包含操作者、目标 ID、动作、时间、IP、设备、结果。 |
| 信息泄露 | 对象存储桶公开、分享 token 可猜、公开页暴露原始语音或精确位置、日志记录手机号或 AI 输入 | 高 | 私有桶；签名 URL；分享 token 高熵随机；公开字段白名单；日志脱敏。 |
| 拒绝服务 | 短信轰炸、上传大文件、批量 AI 生成消耗成本、公开分享页被刷 | 高 | 手机号/IP/设备限流；上传大小和 MIME 校验；生成次数、照片数、时间范围和重试次数限制；CDN/WAF。 |
| 权限提升 | 普通用户调用后台接口；运营人员越权导出隐私数据；Worker 消费跨用户任务 | 高 | 后台独立域名和权限体系；RBAC 最小权限；后台 MFA；Worker 消费前校验任务所有者和状态。 |

### 6.3 核心安全控制措施

- 手机号、微信、QQ 登录统一落到服务端账号体系。
- 所有 `records/files/locations/memories/generation_tasks/public_shares` 接口必须做登录态校验和对象归属校验。
- 客户端相册、麦克风、位置只在用户触发场景申请。
- 后台角色拆分为客服、审核、运营、管理员，默认不能查看原始语音、精确位置和完整素材。
- 对象存储桶必须私有；上传使用短有效期单次签名。
- 下载原始文件仅登录用户可取短时签名；公开分享页只使用公开副本或受控图片代理。
- 全站 HTTPS；数据库备份加密；密钥放云 KMS 或 Secrets Manager。
- 日志脱敏手机号、token、对象 key、AI 输入摘要。
- 短信、登录、上传、AI 生成、分享访问、投诉提交分别限流。
- 公开分享页上线前接入文本和图片基础审核。
- 分享 token 不少于 128 bit 随机熵，不使用自增 ID。
- 关闭分享、删除回忆、注销账号、管理员下架后分享 token 立即失效。
- 注销后停止登录、关闭分享、删除或匿名化记录、位置、文件、生成任务，并清理对象存储和 CDN 缓存。

### 6.4 第三方 SDK 与合规风险

| 第三方 | 风险 | 上线要求 |
|---|---|---|
| 微信/QQ 登录 | SDK 采集设备信息、回调被伪造、开放平台审核延迟 | 隐私政策列明 SDK 名称、用途、收集字段；OAuth 回调校验 `state`；手机号登录可独立提审。 |
| ASR/AI | 语音、照片摘要、位置文本进入第三方；供应商留存或训练风险 | 合同或控制台关闭训练用途；发送摘要优先于原始数据；记录调用供应商、任务 ID、数据类型和删除策略。 |
| 对象存储/CDN | 桶公开、URL 长期有效、CDN 缓存删除不及时 | 私有桶；短签名；分享图与原始素材隔离；关闭分享时刷新 CDN 缓存。 |
| 广告 SDK | 读取设备标识、位置、应用列表，触发国产 Android 隐私检测 | 第一阶段不接入；接入前更新 SDK 清单、权限说明、隐私政策；禁止在记录、授权、注销页展示。 |
| 国产 Android 隐私检测 | 启动即索权、未同意隐私政策前初始化 SDK、权限用途不一致 | 未同意协议前不初始化非必要 SDK；权限按场景申请；提供个人信息收集清单、第三方 SDK 清单、账号注销说明。 |

### 6.5 一阶段上线前安全验收清单

必须完成项：

- 登录、记录、文件、位置、回忆、生成任务、分享管理接口全部完成对象级授权测试。
- 对象存储桶私有，上传和下载均为短期签名 URL，公开页不引用原始私密对象地址。
- 公开分享默认关闭，token 高熵随机，关闭分享、删除回忆、注销账号、后台下架后立即失效。
- AI/ASR 调用前展示本次使用的数据类型，服务端只提交必要摘要或必要素材。
- 后台独立登录、RBAC、MFA、敏感查看审计，不提供默认批量导出用户隐私数据。
- 短信、登录、上传、AI 生成、投诉、分享页访问完成限流。
- 隐私政策、用户协议、权限说明、个人信息收集清单、第三方 SDK 清单、账号注销说明可访问。
- 删除与注销链路覆盖数据库、对象存储、分享页、AI 任务队列、CDN 缓存。

建议完成项：

- 接入 WAF/CDN 防刷策略和基础 Bot 防护。
- 对手机号、经纬度、OAuth 标识做字段级加密。
- 对公开分享内容接入文本和图片审核与敏感词策略。
- 安全测试覆盖 IDOR、越权、上传绕过、XSS、CSRF、短信轰炸、分享 token 枚举。
- 建立安全运营看板，覆盖验证码失败率、AI 队列堆积、分享举报量、后台敏感查看次数。

## 7. 研发前风险分级

### 7.1 高风险

- Worker 任务治理会直接影响生成成功率、次数扣减和用户体验，必须优先完成入队、消费、状态回写、重试、超时和补偿闭环。
- 公开分享页存在隐私泄露风险，必须以公开字段白名单、高熵 token、即时失效、CDN 清理作为上线门槛。
- 对象存储误公开会导致原图、语音和缩略图泄露，所有原始素材默认私有。
- IDOR 越权风险高，所有按 ID 查询、编辑、删除、生成、分享接口必须校验 `user_id` 归属。
- AI/ASR 外发涉及语音、照片、位置摘要，默认发送摘要，原始数据仅在必要任务中短期使用。
- AI 成本失控风险需要通过免费次数、照片数量、时间范围、重试次数和后台开关控制。

### 7.2 中风险

- 微信/QQ 登录审核可能影响进度，手机号登录必须独立支撑内测和提审。
- AI 生成质量不稳定，需要先结构化摘要，输出引用真实时间、地点、照片或用户原始记录。
- 分享页访问稳定性依赖 SSR、稳定域名和社交预览配置，需要提前验证微信、QQ 抓取效果。
- 上传稳定性受移动网络影响明显，需要持久化上传队列、失败重试和本地草稿保护。
- 国产 Android 渠道在权限、推送、后台保活、隐私检测口径上存在差异，首版不依赖后台持续任务。
- 后台滥用查看隐私数据需要通过权限分级、敏感字段遮罩、查看理由和审计控制。

### 7.3 低风险

- 第三方硬件录音第一阶段不接入，仅保留音频来源枚举和上传入口抽象。
- 视频生成第一阶段不展示主入口，仅保留回忆内容结构扩展空间。
- 会员、广告、支付第一阶段只做字段和配置预留，不接入广告 SDK 和支付闭环。
- 微服务拆分第一阶段不需要推进，后续根据 AI 任务规模、媒体处理瓶颈或通知能力再演进。

## 8. 研发启动前验收门槛

研发启动前，需要把以下事项纳入任务拆解：

- 服务端仓库按 API 与 Worker 双进程设计工程结构。
- 后端模块至少拆出认证、记录、素材、生成任务、回忆、分享、后台、系统配置。
- Flutter 客户端按 `app/core/shared/features` 目录组织，并确定 Riverpod、go_router、Dio、Drift 的基础封装。
- 数据库迁移脚本覆盖核心表、枚举、唯一约束和索引。
- 对象存储采用私有桶，上传和下载接口只发短期签名。
- 生成任务状态机覆盖 `pending`、`queued`、`processing`、`succeeded`、`failed`、`cancelled`，并补充重试、超时、补偿逻辑。
- 公开分享默认关闭，创建分享时生成高熵 token，关闭分享、删除回忆、账号注销、后台下架后立即失效。
- 客户端权限申请必须按场景触发，并在系统弹窗前展示业务说明。
- 第三方 SDK 必须在用户同意隐私政策后初始化。
- 后台必须独立鉴权，支持 RBAC、MFA、敏感查看审计。
- 隐私政策、用户协议、个人信息收集清单、第三方 SDK 清单、账号注销说明进入上线材料。

## 9. 结论

四个研发前确认角色的结论一致：随忆 APP 第一阶段可以进入“Flutter 客户端 + Spring Boot API + Spring Boot Worker + Next.js 分享页/后台 + PostgreSQL + Redis Stream + 国内对象存储”的工程设计阶段。

第一阶段的关键不是扩展更多功能，而是把记录、上传、AI 生成、回忆编辑、公开分享、安全合规和任务补偿做稳。只要上述上线门槛进入研发任务，当前技术方案可以支撑 MVP 提审和第一批真实用户验证。
