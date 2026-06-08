# 随忆 APP M3 Flutter 客户端任务拆解

## 1. 文档目的

本文档面向 Mobile App Builder，基于当前 `apps/mobile` Flutter 工程骨架，拆解 M3 MVP 闭环下一批 P0 客户端任务。本文只定义后续可执行任务，不修改 Flutter 代码。

M3 客户端目标链路：

```text
隐私同意 → 登录会话 → 文字记录 → 素材上传 → 生成任务 → 回忆详情与编辑 → 公开分享
```

## 2. 当前 Flutter 已落地能力

### 2.1 工程与依赖

- `apps/mobile/pubspec.yaml` 已声明 Flutter 客户端基础依赖：`flutter_riverpod`、`go_router`、`dio`、`flutter_secure_storage`、`drift`、`sqlite3_flutter_libs`、`path_provider`、`path`。
- `apps/mobile/lib/main.dart` 调用 `bootstrap()` 启动应用。
- `apps/mobile/lib/bootstrap.dart` 已接入 `ProviderScope`，并明确中文注释：隐私同意前只初始化 Flutter、本地配置等必要能力，微信、QQ、统计、崩溃监控、推送等 SDK 必须在用户同意后初始化。
- `apps/mobile/lib/app/suiyi_app.dart` 已使用 `MaterialApp.router` 承载应用根组件。
- `apps/mobile/lib/app/app_theme.dart` 已启用 Material 3 主题。

### 2.2 路由与页面骨架

- `apps/mobile/lib/app/app_routes.dart` 已定义现有路由：`/`、`/login`、`/login/sms-code`、`/home`、`/records`、`/memories`、`/settings`。
- `apps/mobile/lib/app/app_router.dart` 已使用 `go_router`，并通过 `ShellRoute` 承载首页、记录、回忆、我的四个底部导航页。
- `apps/mobile/lib/shared/bottom_nav/suiyi_shell.dart` 已实现四个底部导航入口，且“生成”未作为底部导航项，符合第一阶段结构约束。
- `features/home`、`features/records`、`features/memories`、`features/settings` 已有基础占位页面。
- `features/generation` 与 `features/sharing` 已有生成页、分享设置页占位组件，但尚未挂入路由表。

### 2.3 隐私同意与登录页面

- `apps/mobile/lib/core/router/privacy_guard.dart` 已实现内存态 `hasAcceptedPrivacyPolicy` 与 `privacyRedirect`。
- `apps/mobile/lib/features/compliance/presentation/privacy_consent_page.dart` 已实现协议勾选后继续，未勾选时按钮不可用。
- `apps/mobile/lib/features/auth/presentation/login_page.dart` 已实现手机号输入、空手机号提示、跳转验证码页，以及微信/QQ 登录占位按钮。
- `apps/mobile/lib/features/auth/presentation/sms_code_page.dart` 已实现验证码输入骨架，目前登录按钮直接进入首页，真实短信校验需在 FL-03/M3 后续任务接入。

### 2.4 网络层

- `apps/mobile/lib/core/network/api_endpoints.dart` 已对齐当前后端前缀：
  - `POST /api/v1/app/auth/sms/send`
  - `POST /api/v1/app/auth/sms/login`
  - `POST /api/v1/app/records`
  - `GET /api/v1/web/shares/{shareToken}`
- `apps/mobile/lib/core/network/suiyi_api_client.dart` 已封装 `Dio` 基础客户端、`baseUrl`、连接超时和接收超时。
- 当前已提供方法：
  - `sendSmsCode`
  - `loginWithSms`
  - `createRecord`
  - `getPublicShare`
- 当前网络层尚未落地统一错误模型、token 自动注入、刷新 token、退出登录、上传凭证、文件完成确认、生成任务、回忆、公开分享管理等接口。

### 2.5 本地缓存与会话基础

- `apps/mobile/lib/core/auth/auth_session.dart` 已有最小 `AuthSession` 模型，只包含 `isLoggedIn` 与 `accessToken`。
- `apps/mobile/lib/core/storage/local_database.dart` 已有本地数据库配置：`suiyi_app.sqlite`、`schemaVersion = 1`。
- `apps/mobile/lib/core/storage/tables/local_table_names.dart` 已声明 `record_drafts`、`upload_queue`、`generation_task_mirrors` 三类本地表名。
- `apps/mobile/lib/core/storage/dao/local_cache_contract.dart` 已定义 `clearUserScopedCache()` 清理契约。
- 当前尚未落地 Drift 数据库、DAO、草稿持久化、上传队列、生成任务镜像和安全存储 token 数据源。

### 2.6 已有测试

- `apps/mobile/test/app/privacy_guard_test.dart` 已覆盖隐私同意默认关闭和路由常量。
- `apps/mobile/test/core/network/suiyi_api_client_test.dart` 已覆盖：
  - 可配置 `baseUrl`
  - 发送短信验证码请求契约
  - 短信登录请求契约
  - 创建文字记录时携带 `Authorization` 与 `Idempotency-Key`
  - 读取公开分享 token 路径
- 当前缺少 Widget 测试、路由跳转测试、登录状态测试、本地缓存测试、上传队列测试和生成任务轮询测试。

## 3. M3 下一批 P0 客户端任务

> 任务按依赖顺序排列。每个任务应作为一个可独立评审的小交付，实施时仍需遵守最小改动原则。

### M3-FL-P0-01：补齐客户端 API 契约与错误模型

**依赖**：当前 `SuiyiApiClient`、`docs/随忆APP第一阶段后端接口清单.md`。

**文件范围**：

- 修改：`apps/mobile/lib/core/network/api_endpoints.dart`
- 修改：`apps/mobile/lib/core/network/suiyi_api_client.dart`
- 建议新增：`apps/mobile/lib/core/network/api_result.dart`
- 建议新增：`apps/mobile/lib/core/network/api_error.dart`
- 修改或新增测试：`apps/mobile/test/core/network/suiyi_api_client_test.dart`

**需要对接的 API**：

- `POST /api/v1/app/files/upload-token`
- `POST /api/v1/app/files/complete`
- `POST /api/v1/app/generation-tasks`
- `GET /api/v1/app/generation-tasks/{taskId}`
- `POST /api/v1/app/generation-tasks/{taskId}/retry`
- `GET /api/v1/app/memories`
- `GET /api/v1/app/memories/{memoryId}`
- `PATCH /api/v1/app/memories/{memoryId}`
- `POST /api/v1/app/memories/{memoryId}/save`
- `DELETE /api/v1/app/memories/{memoryId}`
- `POST /api/v1/app/memories/{memoryId}/public-share`
- `GET /api/v1/app/public-shares/{shareId}`
- `POST /api/v1/app/public-shares/{shareId}/disable`

**验收标准**：

- 所有 M3 第一批 Flutter 需要调用的接口在客户端有明确方法或后续 Repository 可调用入口。
- 创建类接口支持 `Idempotency-Key` 请求头。
- 受保护接口支持传入或注入 `Bearer access_token`。
- 统一解析后端成功响应、错误响应中的 `code`、`message`、`requestId`。
- 网络错误不把手机号、token、对象存储 key、原始语音文本写入日志或 UI。

**测试建议**：

- 使用现有 `RecordingHttpClientAdapter` 扩展请求契约测试。
- 覆盖上传凭证、文件完成确认、生成任务创建、生成任务查询、回忆详情、开启分享、关闭分享。
- 增加错误响应解析测试，例如 `generation.quota_insufficient`、`common.unauthorized`、`share.inactive`。

### M3-FL-P0-02：隐私同意持久化与客户端配置启动

**依赖**：M3-FL-P0-01 的配置与合规 API 契约，现有 `privacy_guard.dart`。

**文件范围**：

- 修改：`apps/mobile/lib/core/router/privacy_guard.dart`
- 修改：`apps/mobile/lib/features/compliance/presentation/privacy_consent_page.dart`
- 修改：`apps/mobile/lib/bootstrap.dart`
- 建议新增：`apps/mobile/lib/features/compliance/data/compliance_repository.dart`
- 建议新增：`apps/mobile/lib/core/storage/secure_storage.dart`
- 测试：`apps/mobile/test/app/privacy_guard_test.dart`
- 建议新增 Widget 测试：`apps/mobile/test/features/compliance/privacy_consent_page_test.dart`

**需要对接的 API**：

- `GET /api/v1/app/config/client`
- `GET /api/v1/app/config/policies`
- `POST /api/v1/app/compliance/consent`
- `GET /api/v1/app/compliance/permissions`

**验收标准**：

- 隐私同意状态不再只存在内存变量，重启后可恢复。
- 同意前不拉取远程配置，不初始化非必要 SDK，不读取设备标识、位置、相册或麦克风。
- 同意时记录隐私政策、用户协议、个人信息清单、SDK 清单版本。
- 协议版本变化时能重新进入同意流程。
- 登录页、协议页、政策页在未登录状态可访问，受保护页仍被隐私守卫拦截。

**测试建议**：

- 单元测试覆盖同意前访问 `/home` 重定向到 `/`。
- 单元测试覆盖已同意访问 `/` 重定向到 `/login`。
- Widget 测试覆盖未勾选时继续按钮不可点，勾选后调用同意流程。
- 使用 fake secure storage 验证同意状态持久化。

### M3-FL-P0-03：短信登录接入真实会话与安全存储

**依赖**：M3-FL-P0-02 的隐私同意版本、M3-FL-P0-01 的认证 API。

**文件范围**：

- 修改：`apps/mobile/lib/features/auth/presentation/login_page.dart`
- 修改：`apps/mobile/lib/features/auth/presentation/sms_code_page.dart`
- 修改：`apps/mobile/lib/core/auth/auth_session.dart`
- 建议新增：`apps/mobile/lib/features/auth/data/auth_repository.dart`
- 建议新增：`apps/mobile/lib/features/auth/presentation/auth_controller.dart`
- 建议新增：`apps/mobile/lib/core/auth/auth_state_provider.dart`
- 建议新增：`apps/mobile/lib/core/auth/token_local_data_source.dart`
- 测试：`apps/mobile/test/core/network/suiyi_api_client_test.dart`
- 建议新增：`apps/mobile/test/features/auth/auth_controller_test.dart`

**需要对接的 API**：

- `POST /api/v1/app/auth/sms/send`
- `POST /api/v1/app/auth/sms/login`
- `POST /api/v1/app/auth/token/refresh`
- `POST /api/v1/app/auth/logout`

**验收标准**：

- 登录页点击获取验证码时调用发送短信接口，成功后携带 `smsRequestId` 进入验证码页。
- 验证码页提交时调用短信登录接口，不再直接跳首页。
- 成功登录后安全保存 `accessToken`、`refreshToken` 和登录态摘要。
- 登录失败展示后端标准错误文案，不泄露内部错误。
- 退出登录时吊销当前设备 token，并调用本地用户缓存清理契约。
- 微信/QQ 按钮继续保留为可控占位或远程配置开关，不在未完成接入时误导用户完成授权。

**测试建议**：

- Controller 单元测试覆盖发送验证码成功、验证码错误、登录成功、登录失败。
- 安全存储 fake 测试覆盖 token 写入和退出登录清理。
- Widget 测试覆盖空手机号不可提交、验证码为空不可提交、登录中按钮禁用。

### M3-FL-P0-04：路由登录守卫与会话恢复

**依赖**：M3-FL-P0-03 的 `authStateProvider` 和 token 数据源。

**文件范围**：

- 修改：`apps/mobile/lib/app/app_router.dart`
- 修改：`apps/mobile/lib/app/app_routes.dart`
- 修改：`apps/mobile/lib/core/router/privacy_guard.dart`
- 建议新增：`apps/mobile/lib/core/router/auth_guard.dart`
- 建议新增：`apps/mobile/lib/core/router/route_refresh_notifier.dart`
- 修改测试：`apps/mobile/test/app/privacy_guard_test.dart`
- 建议新增：`apps/mobile/test/app/app_router_test.dart`

**需要对接的 API**：

- `POST /api/v1/app/auth/token/refresh`
- `GET /api/v1/app/account/deletion/status`

**验收标准**：

- 路由守卫顺序为隐私同意检查、登录态检查、账号注销状态检查。
- `/home`、`/records`、`/memories`、`/settings` 未登录访问时跳转 `/login`。
- 登录后访问 `/login` 可回到 `/home` 或上一次目标页。
- 进程重启后能从安全存储恢复登录态，必要时刷新 token。
- 账号注销处理中禁止发起新记录、生成、分享操作。

**测试建议**：

- 路由测试覆盖未同意、已同意未登录、已登录三种状态。
- 单元测试覆盖 refresh token 成功和失败后的路由结果。
- 注销状态 fake 测试覆盖 `deleting` 时的受保护功能拦截。

### M3-FL-P0-05：本地缓存、草稿与清理基础

**依赖**：M3-FL-P0-03 的会话用户标识，当前本地表名和数据库配置。

**文件范围**：

- 修改：`apps/mobile/lib/core/storage/local_database.dart`
- 修改：`apps/mobile/lib/core/storage/tables/local_table_names.dart`
- 修改：`apps/mobile/lib/core/storage/dao/local_cache_contract.dart`
- 建议新增：`apps/mobile/lib/core/storage/dao/record_draft_dao.dart`
- 建议新增：`apps/mobile/lib/core/storage/dao/upload_queue_dao.dart`
- 建议新增：`apps/mobile/lib/core/storage/dao/generation_task_mirror_dao.dart`
- 建议新增测试：`apps/mobile/test/core/storage/local_cache_test.dart`

**需要对接的 API**：

- 本任务以本地能力为主，不直接调用后端 API。
- 后续会被记录、上传、生成任务调用。

**验收标准**：

- 至少落地文字记录草稿、上传队列、生成任务镜像三类本地表。
- 所有用户级缓存带 `userId` 或等价归属字段。
- `clearUserScopedCache()` 能清理当前用户草稿、上传队列、生成任务镜像。
- token 不进入 Drift、日志或崩溃上下文。
- 本地缓存支持弱网恢复，不要求本任务完成真实上传。

**测试建议**：

- DAO 测试覆盖新增、查询、更新状态、清理当前用户数据。
- 清理测试必须验证不会误删其他用户缓存。
- 静态扫描确认 token 字段不在 Drift 表中出现。

### M3-FL-P0-06：文字记录创建、草稿与记录列表

**依赖**：M3-FL-P0-04 的登录守卫、M3-FL-P0-05 的草稿能力。

**文件范围**：

- 修改：`apps/mobile/lib/features/home/presentation/home_page.dart`
- 修改：`apps/mobile/lib/features/records/presentation/records_page.dart`
- 修改：`apps/mobile/lib/app/app_routes.dart`
- 修改：`apps/mobile/lib/app/app_router.dart`
- 建议新增：`apps/mobile/lib/features/records/data/records_repository.dart`
- 建议新增：`apps/mobile/lib/features/records/presentation/text_record_page.dart`
- 建议新增：`apps/mobile/lib/features/records/presentation/records_controller.dart`
- 测试：`apps/mobile/test/core/network/suiyi_api_client_test.dart`
- 建议新增：`apps/mobile/test/features/records/text_record_page_test.dart`

**需要对接的 API**：

- `POST /api/v1/app/records`
- `GET /api/v1/app/records`
- `GET /api/v1/app/records/{recordId}`
- `PATCH /api/v1/app/records/{recordId}`
- `DELETE /api/v1/app/records/{recordId}`

**验收标准**：

- 首页 3 秒内可找到文字记录入口。
- 记录页展示列表空状态、加载状态、失败状态和至少一种记录卡片状态。
- 空内容不能保存。
- 网络失败时保存本地草稿，并提示用户稍后同步。
- 创建记录使用 `Idempotency-Key`。
- 删除记录前有二次确认，删除后不再进入后续生成输入。

**测试建议**：

- Widget 测试覆盖空内容不可保存、输入后保存按钮可用。
- Repository 测试覆盖创建成功、网络失败转草稿、删除确认。
- 路由测试覆盖 `/records/new/text` 从首页和记录页均可进入。

### M3-FL-P0-07：文件上传凭证、照片选择与上传队列

**依赖**：M3-FL-P0-05 的上传队列、M3-FL-P0-06 的记录归属。

**文件范围**：

- 修改：`apps/mobile/lib/core/network/api_endpoints.dart`
- 修改：`apps/mobile/lib/core/network/suiyi_api_client.dart`
- 建议新增：`apps/mobile/lib/features/media/data/media_repository.dart`
- 建议新增：`apps/mobile/lib/features/media/presentation/photo_picker_page.dart`
- 建议新增：`apps/mobile/lib/features/media/presentation/media_upload_controller.dart`
- 修改：`apps/mobile/lib/app/app_routes.dart`
- 修改：`apps/mobile/lib/app/app_router.dart`
- 测试：`apps/mobile/test/core/network/suiyi_api_client_test.dart`
- 建议新增：`apps/mobile/test/features/media/media_upload_controller_test.dart`

**需要对接的 API**：

- `POST /api/v1/app/files/upload-token`
- `POST /api/v1/app/files/complete`
- `GET /api/v1/app/files/{fileId}/download-url`
- `DELETE /api/v1/app/files/{fileId}`

**验收标准**：

- 只处理用户明确选择的照片。
- 首次访问相册前展示用途说明，不在启动页集中申请权限。
- 选择页展示缩略图、选中数量、数量上限和上传状态。
- 上传凭证过期、对象存储失败、完成确认失败均进入可重试状态。
- 上传队列离开页面后不丢失。
- 上传完成后只保存受控文件 ID 和必要缩略图信息，不在日志输出对象存储私密 key。

**测试建议**：

- API 契约测试覆盖上传凭证和完成确认。
- Controller 测试覆盖排队、上传中、失败重试、完成状态。
- Widget 测试覆盖未选择照片时不能继续。

### M3-FL-P0-08：语音记录、上传与转写状态入口

**依赖**：M3-FL-P0-07 的文件上传能力。

**文件范围**：

- 修改：`apps/mobile/lib/features/records/presentation/records_page.dart`
- 建议新增：`apps/mobile/lib/features/media/presentation/voice_record_page.dart`
- 建议新增：`apps/mobile/lib/features/media/presentation/audio_record_button.dart`
- 建议新增：`apps/mobile/lib/features/records/data/voice_record_repository.dart`
- 修改：`apps/mobile/lib/app/app_routes.dart`
- 修改：`apps/mobile/lib/app/app_router.dart`
- 建议新增测试：`apps/mobile/test/features/media/voice_record_page_test.dart`

**需要对接的 API**：

- `POST /api/v1/app/files/upload-token`
- `POST /api/v1/app/files/complete`
- `POST /api/v1/app/records`
- 后续如后端提供 ASR 独立任务接口，再补充对应契约；当前 M3 接口清单以文件上传和记录创建承载语音记录。

**验收标准**：

- 首次使用麦克风前展示用途说明。
- 用户拒绝麦克风权限后仍可返回文字记录或照片记录，不阻断核心链路。
- 录音完成后可回放、删除、重新录制。
- 转写失败时保留原始音频记录，并显示可理解的失败原因。
- 用户可删除语音记录，本地音频缓存按清理策略处理。

**测试建议**：

- Widget 测试覆盖未授权说明、录音中、录音完成、删除确认状态。
- Repository 测试覆盖音频上传成功、上传失败入队、创建语音记录。

### M3-FL-P0-09：位置说明、手动地点与生成前位置确认

**依赖**：M3-FL-P0-06 的记录链路、M3-FL-P0-10 的生成配置输入。

**文件范围**：

- 建议新增：`apps/mobile/lib/features/location/data/location_repository.dart`
- 建议新增：`apps/mobile/lib/features/location/presentation/location_permission_page.dart`
- 建议新增：`apps/mobile/lib/features/location/presentation/manual_location_sheet.dart`
- 修改：`apps/mobile/lib/features/generation/presentation/generation_page.dart`
- 修改：`apps/mobile/lib/app/app_routes.dart`
- 修改：`apps/mobile/lib/app/app_router.dart`
- 建议新增测试：`apps/mobile/test/features/location/location_permission_page_test.dart`

**需要对接的 API**：

- `POST /api/v1/app/locations`
- `GET /api/v1/app/locations`
- `PATCH /api/v1/app/locations/{locationId}`
- `DELETE /api/v1/app/locations/{locationId}`

**验收标准**：

- 位置权限只在用户触发地点能力时申请。
- 用户拒绝位置后仍可生成不含位置的回忆。
- 支持手动地点补充。
- 生成前必须明确展示是否使用地点数据。
- 默认不上传精确位置，除非用户确认本次使用地点数据。

**测试建议**：

- Widget 测试覆盖权限说明、拒绝权限、手动地点输入。
- Repository 测试覆盖创建地点、查询地点、删除地点。
- 生成页测试覆盖 `useLocation` 开关默认关闭或按产品确认态展示。

### M3-FL-P0-10：AI 生成配置、任务创建与轮询镜像

**依赖**：M3-FL-P0-06 的记录列表、M3-FL-P0-07 的文件素材、M3-FL-P0-09 的地点选择。

**文件范围**：

- 修改：`apps/mobile/lib/features/generation/presentation/generation_page.dart`
- 修改：`apps/mobile/lib/app/app_routes.dart`
- 修改：`apps/mobile/lib/app/app_router.dart`
- 建议新增：`apps/mobile/lib/features/generation/data/generation_repository.dart`
- 建议新增：`apps/mobile/lib/features/generation/presentation/generation_controller.dart`
- 建议新增：`apps/mobile/lib/features/generation/presentation/generation_status_view.dart`
- 修改：`apps/mobile/lib/core/storage/dao/generation_task_mirror_dao.dart`
- 测试：`apps/mobile/test/core/network/suiyi_api_client_test.dart`
- 建议新增：`apps/mobile/test/features/generation/generation_controller_test.dart`

**需要对接的 API**：

- `POST /api/v1/app/generation-tasks`
- `GET /api/v1/app/generation-tasks/{taskId}`
- `POST /api/v1/app/generation-tasks/{taskId}/retry`
- `POST /api/v1/app/generation-tasks/{taskId}/cancel`
- `GET /api/v1/app/quota/generation`
- `GET /api/v1/app/config/client`

**验收标准**：

- 未选择时间范围不能创建生成任务。
- 可选择数据来源、时间范围、风格和是否使用地点。
- 创建任务使用 `Idempotency-Key`。
- 任务创建后写入本地镜像，离开页面或杀进程后不丢失。
- 轮询展示 `queued`、`processing`、`succeeded`、`failed`、`timeout` 等状态。
- 系统原因失败展示重试入口，不重复扣次数或按后端返回展示返还结果。
- 素材不足、次数不足、任务运行中等错误有明确中文提示。

**测试建议**：

- Controller 测试覆盖创建任务、轮询成功、失败重试、取消排队任务。
- 本地镜像 DAO 测试覆盖任务状态恢复。
- Widget 测试覆盖未选时间不可生成、失败状态可重试。

### M3-FL-P0-11：回忆列表、详情、编辑保存与删除

**依赖**：M3-FL-P0-10 的生成任务成功结果。

**文件范围**：

- 修改：`apps/mobile/lib/features/memories/presentation/memories_page.dart`
- 修改：`apps/mobile/lib/app/app_routes.dart`
- 修改：`apps/mobile/lib/app/app_router.dart`
- 建议新增：`apps/mobile/lib/features/memories/data/memories_repository.dart`
- 建议新增：`apps/mobile/lib/features/memories/presentation/memory_detail_page.dart`
- 建议新增：`apps/mobile/lib/features/memories/presentation/memory_edit_controller.dart`
- 建议新增：`apps/mobile/lib/features/memories/presentation/memory_card.dart`
- 测试：`apps/mobile/test/core/network/suiyi_api_client_test.dart`
- 建议新增：`apps/mobile/test/features/memories/memory_detail_page_test.dart`

**需要对接的 API**：

- `GET /api/v1/app/memories`
- `GET /api/v1/app/memories/{memoryId}`
- `PATCH /api/v1/app/memories/{memoryId}`
- `POST /api/v1/app/memories/{memoryId}/save`
- `DELETE /api/v1/app/memories/{memoryId}`

**验收标准**：

- 回忆页展示空状态、加载、失败、列表卡片。
- 生成成功后可进入回忆详情。
- 用户可编辑标题、摘要、正文、时间线和照片范围。
- 保存 AI 草稿后状态变为已保存。
- 删除回忆前二次确认。
- 删除后公开分享立即失效的提示与后端返回一致。
- 已公开回忆编辑后，仅同步公开字段白名单。

**测试建议**：

- Repository 测试覆盖列表、详情、编辑、保存、删除。
- Widget 测试覆盖编辑入口、保存按钮、删除二次确认。
- 错误测试覆盖 `common.not_found`、`common.forbidden`、`share.inactive`。

### M3-FL-P0-12：公开分享设置、复制链接与系统分享

**依赖**：M3-FL-P0-11 的回忆详情。

**文件范围**：

- 修改：`apps/mobile/lib/features/sharing/presentation/share_settings_page.dart`
- 修改：`apps/mobile/lib/app/app_routes.dart`
- 修改：`apps/mobile/lib/app/app_router.dart`
- 建议新增：`apps/mobile/lib/features/sharing/data/sharing_repository.dart`
- 建议新增：`apps/mobile/lib/features/sharing/presentation/share_preview_card.dart`
- 建议新增：`apps/mobile/lib/features/sharing/presentation/share_result_sheet.dart`
- 测试：`apps/mobile/test/core/network/suiyi_api_client_test.dart`
- 建议新增：`apps/mobile/test/features/sharing/share_settings_page_test.dart`

**需要对接的 API**：

- `POST /api/v1/app/memories/{memoryId}/public-share`
- `GET /api/v1/app/public-shares/{shareId}`
- `PATCH /api/v1/app/public-shares/{shareId}`
- `POST /api/v1/app/public-shares/{shareId}/disable`
- `GET /api/v1/web/shares/{shareToken}`

**验收标准**：

- 公开分享默认关闭。
- 开启前展示公开范围预览，包括标题、摘要、封面和公开照片。
- 用户主动开启后生成 `shareUrl`。
- 支持复制链接和系统分享。
- 微信/QQ 分享若 SDK 未接入，应显示明确不可用或按远程配置隐藏入口。
- 关闭公开分享后链接失效。
- 分享设置页不展示未公开正文、原始语音或精确位置。

**测试建议**：

- Widget 测试覆盖默认关闭、开启确认、复制链接、关闭分享。
- Repository 测试覆盖创建分享、查询分享、更新范围、关闭分享。
- 网络契约测试覆盖分享 token URL 编码。

### M3-FL-P0-13：我的页、权限管理、隐私协议与账号注销入口

**依赖**：M3-FL-P0-04 的登录守卫和注销状态检查。

**文件范围**：

- 修改：`apps/mobile/lib/features/settings/presentation/settings_page.dart`
- 修改：`apps/mobile/lib/app/app_routes.dart`
- 修改：`apps/mobile/lib/app/app_router.dart`
- 建议新增：`apps/mobile/lib/features/settings/data/settings_repository.dart`
- 建议新增：`apps/mobile/lib/features/settings/presentation/permissions_page.dart`
- 建议新增：`apps/mobile/lib/features/settings/presentation/account_deletion_page.dart`
- 建议新增：`apps/mobile/lib/features/settings/presentation/privacy_policy_page.dart`
- 建议新增：`apps/mobile/lib/features/settings/presentation/user_agreement_page.dart`
- 建议新增测试：`apps/mobile/test/features/settings/settings_page_test.dart`

**需要对接的 API**：

- `GET /api/v1/app/account/me`
- `GET /api/v1/app/account/deletion/status`
- `POST /api/v1/app/account/deletion/request`
- `POST /api/v1/app/account/deletion/cancel`
- `GET /api/v1/app/config/policies`
- `GET /api/v1/app/compliance/permissions`
- `POST /api/v1/app/compliance/feedback`

**验收标准**：

- 我的页能进入隐私政策、用户协议、个人信息清单、SDK 清单、权限说明、账号注销。
- 隐私政策和用户协议允许未登录查看。
- 权限管理页只展示权限状态和用途说明，不主动集中申请权限。
- 注销前展示风险说明并要求身份验证。
- 注销请求成功后停止上传队列、生成轮询和分享操作，并清理本地用户缓存。
- 反馈入口可提交客服或合规反馈。

**测试建议**：

- Widget 测试覆盖所有合规入口可达。
- Controller 测试覆盖注销请求成功、本地缓存清理、注销状态展示。
- 路由测试覆盖未登录也可访问政策与协议页面。

## 4. Flutter/Dart 不可用时的验证替代方案

当前本机执行结果：

```powershell
flutter --version
dart --version
```

结果：`flutter` 与 `dart` 命令均不可识别。因此当前不能执行 `flutter pub get`、`flutter test`、`flutter run` 或 Dart 静态分析。

在 Flutter/Dart SDK 不可用期间，可采用以下替代验证：

- 静态读取验证：用 `Get-Content -Encoding UTF8` 检查目标 Dart 文件内容，确认未出现乱码、旧接口前缀或未授权 SDK 初始化。
- 路径扫描验证：用 `rg --files apps/mobile/lib apps/mobile/test` 确认新增文件落在预期模块。
- 接口契约比对：对照 `docs/随忆APP第一阶段后端接口清单.md` 与 `docs/dev/随忆APP接口契约索引.md`，确认路径、方法、鉴权和幂等头一致。
- 敏感信息扫描：用 `rg "accessToken|refreshToken|Authorization|objectKey|phone" apps/mobile/lib` 检查 token、对象存储 key、手机号是否只在必要位置出现，且不进入日志或本地数据库表。
- 文档一致性验证：确认 `apps/mobile/README.md` 中的本地验证说明仍与实际环境限制一致。
- 代码评审验证：由 Flutter 工程师在有 SDK 的环境中做一次最小编译前审查，重点看 import、路由命名、Provider 依赖和 async 状态处理。

## 5. SDK 安装后的后续补跑清单

安装 Flutter SDK 并加入 PATH 后，在 `apps/mobile` 目录补跑：

```powershell
flutter --version
dart --version
flutter doctor
flutter pub get
flutter test
```

按任务阶段补跑更细清单：

- M3-FL-P0-01 后：`flutter test test/core/network/suiyi_api_client_test.dart`
- M3-FL-P0-02 后：`flutter test test/app/privacy_guard_test.dart test/features/compliance/privacy_consent_page_test.dart`
- M3-FL-P0-03 后：`flutter test test/features/auth/auth_controller_test.dart`
- M3-FL-P0-04 后：`flutter test test/app/app_router_test.dart`
- M3-FL-P0-05 后：`flutter test test/core/storage/local_cache_test.dart`
- M3-FL-P0-06 后：`flutter test test/features/records/text_record_page_test.dart`
- M3-FL-P0-07 后：`flutter test test/features/media/media_upload_controller_test.dart`
- M3-FL-P0-08 后：`flutter test test/features/media/voice_record_page_test.dart`
- M3-FL-P0-09 后：`flutter test test/features/location/location_permission_page_test.dart`
- M3-FL-P0-10 后：`flutter test test/features/generation/generation_controller_test.dart`
- M3-FL-P0-11 后：`flutter test test/features/memories/memory_detail_page_test.dart`
- M3-FL-P0-12 后：`flutter test test/features/sharing/share_settings_page_test.dart`
- M3-FL-P0-13 后：`flutter test test/features/settings/settings_page_test.dart`

形成 M3 闭环后补跑：

```powershell
flutter test
flutter run
```

如后续补齐 `integration_test`，再执行：

```powershell
flutter test integration_test
```

## 6. 风险与注意事项

- 当前隐私同意状态是内存变量，未持久化，不能满足真实启动恢复和协议版本更新要求。
- 当前验证码页绕过真实登录接口直接进入首页，必须在接入 M3 闭环前修正。
- 当前 `AuthSession` 不包含 `refreshToken`、用户 ID、过期时间、注销状态，无法支撑真实鉴权恢复。
- 当前本地缓存只有配置和契约，没有 Drift 表与 DAO，弱网草稿、上传队列、生成任务镜像均待落地。
- 当前生成页、分享设置页尚未挂入路由，不能完成 M3 核心闭环。
- 当前网络层未实现统一错误映射和 token 刷新，联调时容易出现 UI 文案不一致和 401 处理分散。
- Flutter/Dart SDK 当前本机不可用，所有客户端测试和构建必须在安装 SDK 后补跑，不能把静态验证视为最终通过。
