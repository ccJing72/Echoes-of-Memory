# 随忆 APP 第一阶段 Flutter 工程结构

## 1. 文档目的

本文档用于指导随忆 APP 第一阶段 Flutter 客户端工程搭建。客户端技术口径为：Flutter + Clean Architecture + Riverpod + go_router + Dio + `flutter_secure_storage` + SQLite/Drift。

第一阶段 App 底部导航固定为：首页、记录、回忆、我的。“生成”不作为底部导航，而是从首页、记录页、回忆页进入的上下文流程。

## 2. 工程目录树

```text
suiyi_app/
  lib/
    main.dart
    bootstrap.dart
    app/
      suiyi_app.dart
      app_router.dart
      app_routes.dart
      app_theme.dart
      app_lifecycle_observer.dart
      app_startup_provider.dart
    core/
      config/
        app_flavor.dart
        app_env.dart
        remote_config.dart
        feature_flags.dart
      network/
        dio_client.dart
        auth_interceptor.dart
        retry_interceptor.dart
        api_error_mapper.dart
        api_result.dart
      storage/
        secure_storage.dart
        drift_database.dart
        tables/
        dao/
        local_cache_cleaner.dart
      auth/
        auth_session.dart
        auth_state_provider.dart
        token_refresher.dart
      router/
        auth_guard.dart
        privacy_guard.dart
        route_refresh_notifier.dart
      permissions/
        permission_service.dart
        permission_explainer.dart
      upload/
        upload_queue_manager.dart
        upload_worker.dart
        upload_retry_policy.dart
      logging/
        app_logger.dart
        crash_reporter.dart
        privacy_log_filter.dart
      error/
        app_exception.dart
        failure.dart
      utils/
        clock.dart
        idempotency_key.dart
        connectivity_observer.dart
    shared/
      widgets/
      dialogs/
      bottom_nav/
      models/
      validators/
      extensions/
    features/
      auth/
        data/
        domain/
        presentation/
      home/
        data/
        domain/
        presentation/
      records/
        data/
        domain/
        presentation/
      media/
        data/
        domain/
        presentation/
      location/
        data/
        domain/
        presentation/
      generation/
        data/
        domain/
        presentation/
      memories/
        data/
        domain/
        presentation/
      sharing/
        data/
        domain/
        presentation/
      settings/
        data/
        domain/
        presentation/
      compliance/
        data/
        domain/
        presentation/
      quota/
        data/
        domain/
        presentation/

  test/
    core/
    features/
      auth/
      records/
      generation/
      memories/
      sharing/
    helpers/
      fake_dio.dart
      fake_secure_storage.dart
      fake_database.dart

  integration_test/
    app_startup_test.dart
    auth_flow_test.dart
    record_generation_share_flow_test.dart
    permission_flow_test.dart
    channel_package_smoke_test.dart

  assets/
    images/
    icons/
    illustrations/
    animations/
    fonts/
    privacy/
      privacy_policy_snapshot.json
      sdk_list_snapshot.json

  flavors/
    dev/
      app_config.json
    staging/
      app_config.json
    prod/
      app_config.json
    channels/
      xiaomi.json
      huawei.json
      oppo.json
      vivo.json
      ios_cn.json
```

目录职责：

- `lib/app`：App 根组件、主题、路由和启动编排。
- `lib/core`：跨模块基础设施，包括网络、安全存储、本地数据库、权限、上传队列、远程配置、日志和错误模型。
- `lib/shared`：无业务归属的通用组件、弹窗、底部导航、校验器和工具扩展。
- `lib/features`：按业务模块拆分，每个模块固定使用 `data/domain/presentation`。
- `test`：与 `features` 结构对齐，便于模块独立测试。
- `integration_test`：覆盖启动、登录、记录、生成、分享、权限和渠道包自检。
- `assets/privacy`：保存隐私政策、SDK 清单、个人信息收集清单等版本快照，用于渠道包一致性校验。
- `flavors`：区分开发、测试、生产和国内 Android 渠道配置，渠道差异只放配置，不分叉业务代码。

## 3. 平台配置建议

- Android 使用 productFlavors 管理 `dev`、`staging`、`prod` 与渠道维度，包名、应用名、签名、渠道号、隐私合规开关通过 Gradle 注入。
- iOS 使用 `.xcconfig` 管理 Bundle ID、接口域名、分享 Scheme、微信/QQ 配置和崩溃监控开关。
- 所有第三方 SDK Key 不写死在 Dart 代码中，通过平台配置或安全构建变量注入。
- 第一阶段不接入广告 SDK；只保留配置读取能力，不初始化广告相关代码。
- 微信、QQ、统计、崩溃监控等 SDK 必须受隐私同意状态控制。

## 4. 依赖建议

| 类别 | 推荐依赖 | 用途 |
|---|---|---|
| 状态管理 | `flutter_riverpod`、`riverpod_annotation`、`riverpod_generator` | 页面状态、流程状态、依赖注入、异步状态管理。 |
| 路由 | `go_router` | 底部导航 `ShellRoute`、登录守卫、隐私守卫、深链跳转。 |
| 网络 | `dio`、`pretty_dio_logger` | API 请求、拦截器、超时、错误映射；日志仅限开发环境。 |
| 本地存储 | `drift`、`sqlite3_flutter_libs`、`path_provider`、`path` | 草稿、上传队列、任务镜像、缓存索引。 |
| 安全存储 | `flutter_secure_storage` | access token、refresh token、登录态摘要。 |
| 权限 | `permission_handler`、`app_settings` | 相册、麦克风、位置、通知权限申请与系统设置跳转。 |
| 图片 | `image_picker`、`photo_manager`、`flutter_image_compress`、`cached_network_image` | 用户明确选择照片、压缩、预览、缓存展示。 |
| 录音 | `record`、`audio_waveforms`、`just_audio` | 按住说话、音量反馈、录音回放。 |
| 定位 | `geolocator`、`geocoding` | 前台定位、基础地点摘要、地址解析。 |
| 分享 | `share_plus`、微信/QQ 官方 Flutter 插件或平台通道封装 | 系统分享、微信分享、QQ 分享。 |
| 日志监控 | `sentry_flutter`、云日志平台 SDK | 崩溃、性能、关键业务事件；隐私同意后初始化。 |
| 网络状态 | `connectivity_plus` | 离线草稿、上传队列恢复、生成任务轮询控制。 |
| 数据模型 | `freezed`、`json_serializable` | DTO、Entity、状态模型不可变建模。 |
| 测试 | `mocktail`、`golden_toolkit`、`integration_test` | 单元测试、Widget 测试、集成测试。 |

## 5. App 启动流程

```text
应用进程启动
  ↓
加载本地 flavor 配置与最小启动配置
  ↓
初始化 Flutter 绑定、主题、本地数据库、安全存储
  ↓
读取隐私同意状态
  ↓
未同意隐私政策：
  仅初始化必要本地能力
  不初始化微信、QQ、统计、崩溃监控、推送等 SDK
  不读取设备标识、位置、应用列表
  路由进入启动页、引导页、协议确认页或登录页
  ↓
用户同意隐私政策后：
  记录同意版本、时间与来源
  初始化允许启动的第三方 SDK
  拉取远程配置
  恢复登录态
  ↓
已登录：
  校验 token 有效性，必要时刷新 token
  加载用户额度、权限摘要、未完成上传队列、生成任务镜像
  路由进入底部导航 ShellRoute
  ↓
未登录：
  路由进入登录流程
```

启动约束：

- 隐私同意前只允许初始化 Flutter、主题、本地数据库、安全存储和本地配置。
- 崩溃监控如需提前捕获异常，只记录非个人信息，并在用户同意后再上报。
- 远程配置在隐私同意后拉取，控制微信/QQ 登录入口、生成次数、照片数量上限、AI 服务开关、渠道审核模式。
- 登录态恢复由 `authStateProvider` 管理，路由通过 `go_router` refresh notifier 响应状态变化。
- 路由守卫分两层：`PrivacyGuard` 先判断协议状态，`AuthGuard` 再判断登录态。
- 上传队列和生成任务轮询在登录态恢复后启动，退出登录或账号注销时立即停止并清理本地用户数据。

## 6. Feature 模块拆分

| 模块 | 职责 |
|---|---|
| `auth` | 手机号、微信、QQ 登录，token 管理，退出登录，账号注销入口协作。 |
| `home` | 首页记录入口、最近回忆、生成建议、地点摘要提示。 |
| `records` | 文字、语音、照片、地点记录的列表、详情、编辑、删除。 |
| `media` | 照片选择、图片压缩、音频录制、媒体上传、媒体缓存。 |
| `location` | 前台定位、地点权限说明、手动地点、照片 EXIF 地点读取。 |
| `generation` | 生成配置、素材确认、任务创建、任务轮询、失败重试。 |
| `memories` | 回忆列表、详情、编辑、保存、删除、公开状态展示。 |
| `sharing` | 公开分享开关、分享范围预览、复制链接、微信/QQ/系统分享。 |
| `settings` | 我的页、账号信息、权限管理、反馈客服、数据导出入口。 |
| `compliance` | 隐私政策、用户协议、SDK 清单、权限说明、隐私同意版本。 |
| `quota` | 免费生成次数、额度展示、会员与广告字段预留。 |

## 7. 各模块文件建议

| 模块 | `data` 建议 | `domain` 建议 | `presentation` 建议 |
|---|---|---|---|
| `auth` | `auth_api.dart`、`auth_repository_impl.dart`、`auth_dto.dart`、`token_local_data_source.dart` | `auth_repository.dart`、`login_with_sms.dart`、`login_with_oauth.dart`、`logout.dart`、`auth_session_entity.dart` | `login_page.dart`、`sms_code_page.dart`、`auth_controller.dart`、`agreement_checkbox.dart` |
| `home` | `home_api.dart`、`home_repository_impl.dart`、`home_summary_dto.dart` | `home_repository.dart`、`get_home_summary.dart`、`home_summary_entity.dart` | `home_page.dart`、`home_controller.dart`、`quick_record_panel.dart`、`generation_suggestion_card.dart` |
| `records` | `records_api.dart`、`records_dao.dart`、`records_repository_impl.dart`、`record_dto.dart` | `record_entity.dart`、`records_repository.dart`、`create_text_record.dart`、`delete_record.dart`、`watch_record_drafts.dart` | `records_page.dart`、`record_detail_page.dart`、`text_record_page.dart`、`records_controller.dart` |
| `media` | `media_api.dart`、`upload_dao.dart`、`media_repository_impl.dart`、`media_file_dto.dart` | `media_asset_entity.dart`、`media_repository.dart`、`pick_photos.dart`、`record_audio.dart`、`enqueue_upload.dart` | `photo_picker_page.dart`、`voice_record_page.dart`、`media_upload_controller.dart`、`audio_record_button.dart` |
| `location` | `location_dao.dart`、`location_repository_impl.dart`、`location_api.dart` | `location_entity.dart`、`location_repository.dart`、`request_foreground_location.dart`、`save_manual_location.dart` | `location_permission_page.dart`、`manual_location_sheet.dart`、`location_controller.dart` |
| `generation` | `generation_api.dart`、`generation_task_dao.dart`、`generation_repository_impl.dart`、`generation_task_dto.dart` | `generation_task_entity.dart`、`generation_repository.dart`、`create_generation_task.dart`、`poll_generation_task.dart`、`retry_generation_task.dart` | `generation_page.dart`、`generation_controller.dart`、`generation_status_view.dart`、`generation_failure_view.dart` |
| `memories` | `memories_api.dart`、`memories_dao.dart`、`memories_repository_impl.dart`、`memory_dto.dart` | `memory_entity.dart`、`memories_repository.dart`、`get_memories.dart`、`save_memory_edit.dart`、`delete_memory.dart` | `memories_page.dart`、`memory_detail_page.dart`、`memory_edit_controller.dart`、`memory_card.dart` |
| `sharing` | `sharing_api.dart`、`share_dao.dart`、`sharing_repository_impl.dart`、`public_share_dto.dart` | `public_share_entity.dart`、`sharing_repository.dart`、`create_public_share.dart`、`disable_public_share.dart`、`share_memory.dart` | `public_share_settings_page.dart`、`share_result_sheet.dart`、`share_preview_card.dart`、`sharing_controller.dart` |
| `settings` | `settings_api.dart`、`settings_repository_impl.dart`、`account_dto.dart` | `settings_repository.dart`、`get_account_profile.dart`、`request_account_deletion.dart`、`submit_feedback.dart` | `settings_page.dart`、`permissions_page.dart`、`account_deletion_page.dart`、`feedback_page.dart` |
| `compliance` | `compliance_local_data_source.dart`、`compliance_api.dart`、`compliance_repository_impl.dart` | `compliance_repository.dart`、`get_privacy_policy.dart`、`accept_privacy_policy.dart`、`check_policy_version.dart` | `privacy_policy_page.dart`、`user_agreement_page.dart`、`agreement_confirm_page.dart`、`compliance_controller.dart` |
| `quota` | `quota_api.dart`、`quota_dao.dart`、`quota_repository_impl.dart` | `quota_entity.dart`、`quota_repository.dart`、`get_user_quota.dart`、`check_generation_quota.dart` | `quota_badge.dart`、`quota_page.dart`、`quota_controller.dart` |

## 8. 本地缓存与上传队列

### 8.1 Drift 表建议

| 表名 | 关键字段 | 用途 |
|---|---|---|
| `local_record_drafts` | `id`、`user_id`、`type`、`text_content`、`local_audio_path`、`occurred_at`、`status`、`created_at`、`updated_at` | 保存文字、语音、照片记录草稿。 |
| `local_media_assets` | `id`、`user_id`、`local_path`、`media_type`、`mime_type`、`size_bytes`、`width`、`height`、`duration_ms`、`taken_at`、`exif_latitude`、`exif_longitude`、`created_at` | 保存用户明确选择的本地媒体索引。 |
| `upload_queue_items` | `id`、`user_id`、`local_media_asset_id`、`record_id`、`upload_url_expires_at`、`server_file_id`、`status`、`retry_count`、`next_retry_at`、`last_error_code`、`created_at`、`updated_at` | 持久化上传队列，支持失败重试。 |
| `local_locations` | `id`、`user_id`、`name`、`latitude`、`longitude`、`address`、`source`、`started_at`、`ended_at`、`expires_at` | 保存用户确认使用的地点摘要。 |
| `generation_task_mirrors` | `id`、`user_id`、`server_task_id`、`status`、`style`、`start_date`、`end_date`、`input_snapshot`、`retry_count`、`last_polled_at`、`created_at` | 保存生成任务本地镜像，支持后台等待和恢复轮询。 |
| `memory_edit_drafts` | `id`、`user_id`、`memory_id`、`title`、`content`、`selected_file_ids`、`updated_at` | 保存回忆编辑未提交内容。 |
| `public_share_cache` | `id`、`user_id`、`memory_id`、`share_id`、`share_url`、`status`、`updated_at` | 缓存公开分享状态和链接。 |
| `quota_cache` | `id`、`user_id`、`period`、`free_limit`、`used_count`、`bonus_count`、`synced_at` | 缓存生成次数展示。 |
| `compliance_acceptance` | `id`、`policy_version`、`agreement_version`、`accepted_at`、`source` | 保存隐私政策和用户协议同意记录。 |
| `cache_cleanup_jobs` | `id`、`user_id`、`target_type`、`target_id`、`reason`、`scheduled_at`、`status` | 记录本地敏感缓存清理任务。 |

### 8.2 上传队列状态

```text
created → waiting_for_token → uploading → confirming → completed
                                 ↓
                              failed_retryable → uploading
                                 ↓
                              failed_final
```

### 8.3 敏感数据清理策略

- token 只存入 `flutter_secure_storage`，不得进入 Drift、日志或崩溃上下文。
- 退出登录时清理当前用户的草稿、任务镜像、上传队列、公开分享缓存、额度缓存和敏感媒体索引。
- 账号注销提交成功后，立即停止上传队列和任务轮询，清理本地用户数据，并等待服务端完成对象存储、分享页、CDN、数据库清理。
- 精确经纬度、原始音频、本地照片缓存设置过期时间；完成上传并确认服务端可访问后，按配置删除临时压缩文件。
- 日志过滤手机号、token、对象存储 key、原始语音文本、精确经纬度、AI 输入摘要。
- 公开分享缓存只保存分享 URL 和状态，不保存未公开正文、原始语音或精确位置。

## 9. 路由表

| 路径 | 页面 | 是否需要登录 | 入口来源 |
|---|---|---:|---|
| `/splash` | 启动页 | 否 | App 启动 |
| `/onboarding` | 引导页 | 否 | 首次打开 |
| `/agreement` | 协议确认页 | 否 | 首次登录前、协议版本更新 |
| `/login` | 登录页 | 否 | 未登录访问受保护页面 |
| `/login/sms` | 手机号验证码页 | 否 | 登录页 |
| `/home` | 首页 | 是 | 底部导航 |
| `/records` | 记录页 | 是 | 底部导航 |
| `/records/new/text` | 文字记录页 | 是 | 首页、记录页 |
| `/records/new/voice` | 语音记录页 | 是 | 首页、记录页 |
| `/records/:recordId` | 记录详情页 | 是 | 记录列表、首页最近记录 |
| `/media/photos/select` | 照片选择页 | 是 | 首页、记录页、生成配置页 |
| `/location/permission` | 位置权限说明页 | 是 | 首页、生成配置页、权限管理页 |
| `/generation/new` | 生成回忆页 | 是 | 首页生成建议、记录页、回忆页 |
| `/generation/tasks/:taskId` | 生成任务状态 | 是 | 生成回忆页、回忆页生成中入口 |
| `/memories` | 回忆页 | 是 | 底部导航 |
| `/memories/:memoryId` | 回忆详情页 | 是 | 回忆列表、生成成功 |
| `/memories/:memoryId/edit` | 回忆编辑模式 | 是 | 回忆详情页 |
| `/memories/:memoryId/share` | 公开分享设置 | 是 | 回忆详情页 |
| `/settings` | 我的页 | 是 | 底部导航 |
| `/settings/permissions` | 权限管理页 | 是 | 我的页 |
| `/settings/privacy-policy` | 隐私政策页 | 否 | 登录页、协议确认页、我的页 |
| `/settings/user-agreement` | 用户协议页 | 否 | 登录页、协议确认页、我的页 |
| `/settings/account-deletion` | 账号注销页 | 是 | 我的页 |
| `/settings/feedback` | 反馈与客服页 | 是 | 我的页 |
| `/settings/data-export` | 数据导出说明页 | 是 | 我的页 |
| `/quota` | 生成次数页 | 是 | 我的页、生成次数不足状态 |

路由实现建议：

- 使用 `ShellRoute` 承载 `/home`、`/records`、`/memories`、`/settings` 四个底部导航。
- “生成”不进入底部导航，只作为 `/generation/new` 上下文流程。
- `/settings/privacy-policy` 与 `/settings/user-agreement` 允许未登录访问，满足登录前查看协议要求。
- 路由守卫顺序为隐私同意检查、登录态检查、账号注销中状态检查。
- 微信、QQ 分享回流可通过 deep link 定位到 `/memories/:memoryId` 或 `/memories/:memoryId/share`。

## 10. 测试策略

### 10.1 单元测试

- 覆盖 `domain` 用例：创建记录、删除记录、生成任务创建、任务重试、额度校验、回忆编辑、公开分享关闭。
- 覆盖网络错误映射：token 过期、限流、素材不足、生成次数不足、服务端失败。
- 覆盖上传重试策略：断网、上传凭证过期、对象存储失败、确认上传失败。
- 覆盖敏感日志过滤：手机号、token、经纬度、对象 key、语音文本不进入日志。

### 10.2 Widget 测试

- 首页空状态、已有记录、生成建议状态。
- 登录页未勾选协议不可登录。
- 文字记录空内容不可保存，网络异常保留草稿。
- 语音记录未授权时展示用途说明。
- 生成配置页未选择时间不可生成，数据来源可取消勾选。
- 回忆详情可进入编辑，删除前二次确认。
- 公开分享默认关闭，开启前展示公开范围预览。
- 我的页中隐私政策、用户协议、账号注销入口可达。

### 10.3 集成测试

- 新用户首次使用：启动页 → 引导页 → 登录页 → 协议确认 → 首页 → 第一条记录。
- 图文回忆生成：首页 → 生成配置 → 照片选择 → 位置说明 → 生成中 → 回忆详情 → 编辑保存。
- 公开分享：回忆详情 → 公开分享设置 → 复制链接或唤起分享 → 关闭公开分享。
- 离线恢复：断网创建草稿 → 恢复网络 → 上传队列继续执行。
- 登录态恢复：杀进程重启后恢复 token、上传队列和生成任务镜像。
- 权限流程：相册、麦克风、位置、通知均按场景触发，不在启动页集中申请。

### 10.4 渠道包自检

- 校验 Android 包名、应用名、版本号、渠道号、签名证书、隐私政策链接、用户协议链接。
- 校验 iOS Bundle ID、URL Scheme、Associated Domains、隐私权限描述。
- 校验微信、QQ 配置只在隐私同意后初始化。
- 校验广告 SDK 第一阶段未接入，相关配置仅作为服务端或本地配置预留。
- 校验小米、vivo、OPPO、华为渠道的权限说明、第三方 SDK 清单、个人信息收集清单、账号注销入口一致。
- 校验启动页、引导页、首页不会主动申请相册、麦克风、位置、通知权限。
- 校验日志与崩溃上报不包含手机号、token、精确经纬度、原始语音文本和对象存储私密 key。
