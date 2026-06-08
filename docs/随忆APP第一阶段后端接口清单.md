# 随忆 APP 第一阶段后端接口清单

## 1. 文档目的

本文档用于指导随忆 APP 第一阶段后端 API、公开分享 Web API、管理后台 API 与 Worker 内部任务契约设计。接口范围服务于第一阶段核心闭环：

```text
登录 → 低成本记录 → 选择素材 → 云端 AI 图文回忆 → 编辑保存 → 公开分享页传播
```

技术口径保持为：Flutter + Java Spring Boot API + Spring Boot Worker + Next.js + PostgreSQL + Redis Stream + 国内对象存储。

## 2. API 设计原则

| 原则 | 设计 |
|---|---|
| 版本前缀 | 用户端：`/api/v1/app`；Web 公开分享：`/api/v1/web`；管理后台：`/api/v1/admin`；内部任务：`/internal/v1/worker`。 |
| 认证方式 | 用户端使用 `Bearer access_token`；刷新使用 `refresh_token`；管理后台使用独立管理员账号、MFA 与 `Bearer admin_token`；公开分享读取接口无需登录但必须校验 `share_token` 状态。 |
| 错误响应 | 所有失败响应使用统一 JSON，包含 `code`、`message`、`requestId`、`details`；业务错误不暴露第三方服务原始错误。 |
| 分页 | 用户端列表优先使用游标分页：`cursor`、`limit`、`nextCursor`、`hasMore`；后台复杂查询可使用 `page`、`pageSize`，限制最大页大小。 |
| 幂等 | 创建记录、上传确认、创建生成任务、重试生成任务、创建分享、投诉提交使用 `Idempotency-Key` 请求头。 |
| 限流 | 短信、登录、上传凭证、生成任务、分享访问、投诉提交按用户、IP、设备限流；后台接口按管理员账号和 IP 限流。 |
| 对象级授权 | 所有 `recordId`、`fileId`、`locationId`、`taskId`、`memoryId`、`shareId` 必须校验归属用户；后台访问敏感数据必须校验 RBAC 并写审计日志。 |

## 3. 通用响应与错误码

### 3.1 成功响应

```json
{
  "success": true,
  "data": {},
  "meta": {
    "requestId": "req_202606041200000001",
    "serverTime": "2026-06-04T12:00:00+08:00"
  }
}
```

### 3.2 分页响应

```json
{
  "success": true,
  "data": {
    "items": [],
    "pageInfo": {
      "nextCursor": "eyJjcmVhdGVkQXQiOiIyMDI2LTA2LTA0VDEyOjAwOjAwKzA4OjAwIn0",
      "hasMore": true,
      "limit": 20
    }
  },
  "meta": {
    "requestId": "req_202606041200000001",
    "serverTime": "2026-06-04T12:00:00+08:00"
  }
}
```

### 3.3 错误响应

```json
{
  "success": false,
  "error": {
    "code": "generation.quota_insufficient",
    "message": "当前生成次数不足",
    "details": {
      "remainingQuota": 0
    }
  },
  "meta": {
    "requestId": "req_202606041200000001",
    "serverTime": "2026-06-04T12:00:00+08:00"
  }
}
```

### 3.4 错误码建议

| 错误码 | HTTP 状态 | 含义 |
|---|---:|---|
| `common.invalid_request` | 400 | 请求字段缺失、格式错误或枚举值非法。 |
| `common.unauthorized` | 401 | 未登录、登录态过期或 token 无效。 |
| `common.forbidden` | 403 | 无权限访问目标资源。 |
| `common.not_found` | 404 | 资源不存在或已删除。 |
| `common.conflict` | 409 | 状态冲突，例如重复提交或资源已失效。 |
| `common.rate_limited` | 429 | 触发限流策略。 |
| `auth.sms_code_invalid` | 400 | 短信验证码错误或过期。 |
| `auth.oauth_invalid` | 400 | 微信或 QQ 授权参数无效。 |
| `account.deleting` | 403 | 账号处于注销处理中，禁止发起新操作。 |
| `file.upload_not_completed` | 400 | 对象存储上传未完成或文件校验失败。 |
| `record.deleted` | 409 | 记录已删除，不能用于生成。 |
| `generation.quota_insufficient` | 402 | 生成次数不足。 |
| `generation.input_empty` | 400 | 当前时间范围内没有可用素材。 |
| `generation.task_running` | 409 | 同一幂等键或同一输入范围已有运行中任务。 |
| `generation.task_timeout` | 504 | 生成任务超时。 |
| `share.inactive` | 410 | 分享已关闭、过期、下架或对应回忆已删除。 |
| `admin.mfa_required` | 401 | 管理后台需要 MFA 校验。 |
| `admin.permission_denied` | 403 | 管理员角色权限不足。 |

## 4. 用户端 API 清单

### 4.1 认证

| 方法 | 路径 | 用途 | 主要请求字段 | 主要响应字段 | 鉴权要求 | 关键校验 |
|---|---|---|---|---|---|---|
| `POST` | `/api/v1/app/auth/sms/send` | 发送短信验证码 | `phoneCountryCode`、`phone`、`scene`、`deviceId` | `smsRequestId`、`expiresInSeconds` | 无 | 手机号格式；场景枚举；IP、手机号、设备限流。 |
| `POST` | `/api/v1/app/auth/sms/login` | 手机号验证码登录或注册 | `phoneCountryCode`、`phone`、`smsCode`、`smsRequestId`、`deviceId`、`agreedPolicyVersion` | `userId`、`accessToken`、`refreshToken`、`isNewUser`、`profileCompleted` | 无 | 验证码正确且未过期；协议版本非空；账号未注销完成。 |
| `POST` | `/api/v1/app/auth/wechat/login` | 微信授权登录 | `code`、`state`、`deviceId`、`agreedPolicyVersion` | `userId`、`accessToken`、`refreshToken`、`needBindPhone` | 无 | `state` 一次性校验；微信授权码有效；开放平台账号未绑定其他活跃用户。 |
| `POST` | `/api/v1/app/auth/qq/login` | QQ 授权登录 | `code`、`state`、`deviceId`、`agreedPolicyVersion` | `userId`、`accessToken`、`refreshToken`、`needBindPhone` | 无 | `state` 一次性校验；QQ 授权码有效；第三方账号归属唯一。 |
| `POST` | `/api/v1/app/auth/token/refresh` | 刷新登录态 | `refreshToken`、`deviceId` | `accessToken`、`refreshToken`、`expiresInSeconds` | Refresh Token | refresh token 有效且未吊销；账号状态为 `active`。 |
| `POST` | `/api/v1/app/auth/logout` | 退出登录 | `deviceId` | `loggedOut` | 用户登录 | 吊销当前设备 token；写入登录审计。 |

### 4.2 账号

| 方法 | 路径 | 用途 | 主要请求字段 | 主要响应字段 | 鉴权要求 | 关键校验 |
|---|---|---|---|---|---|---|
| `GET` | `/api/v1/app/account/me` | 获取当前账号信息 | 无 | `userId`、`nickname`、`avatarUrl`、`phoneMasked`、`memberLevel`、`status` | 用户登录 | 账号状态必须为 `active` 或 `deleting`；手机号脱敏返回。 |
| `PATCH` | `/api/v1/app/account/me` | 修改昵称和头像 | `nickname`、`avatarFileId` | `userId`、`nickname`、`avatarUrl`、`updatedAt` | 用户登录 | 昵称长度和敏感词；头像文件归属当前用户且状态为 `available`。 |
| `POST` | `/api/v1/app/account/phone/bind` | 绑定或更换手机号 | `phoneCountryCode`、`phone`、`smsCode`、`smsRequestId` | `phoneMasked`、`boundAt` | 用户登录 | 验证码正确；手机号未绑定其他活跃账号；更换手机号写审计。 |
| `GET` | `/api/v1/app/account/deletion/status` | 查询账号注销状态 | 无 | `status`、`requestedAt`、`scheduledDeleteAt`、`canCancel` | 用户登录 | 仅返回当前用户注销请求。 |
| `POST` | `/api/v1/app/account/deletion/request` | 发起账号注销 | `reason`、`smsCode`、`smsRequestId` | `requestId`、`status`、`scheduledDeleteAt` | 用户登录 | 二次短信校验；账号未存在进行中注销；触发分享失效和新生成禁用。 |
| `POST` | `/api/v1/app/account/deletion/cancel` | 取消注销请求 | `requestId` | `status`、`cancelledAt` | 用户登录 | 注销请求归属当前用户；请求仍允许取消。 |

### 4.3 记录

| 方法 | 路径 | 用途 | 主要请求字段 | 主要响应字段 | 鉴权要求 | 关键校验 |
|---|---|---|---|---|---|---|
| `POST` | `/api/v1/app/records` | 创建文字、语音、照片或位置记录 | `type`、`textContent`、`fileIds`、`locationId`、`occurredAt` | `recordId`、`type`、`status`、`createdAt` | 用户登录；`Idempotency-Key` | 记录类型合法；文件和地点归属当前用户；至少一种有效输入。 |
| `GET` | `/api/v1/app/records` | 查询记录列表 | `type`、`startAt`、`endAt`、`cursor`、`limit` | `items`、`pageInfo` | 用户登录 | 时间范围合法；只返回未删除记录；最大 `limit` 为 50。 |
| `GET` | `/api/v1/app/records/{recordId}` | 查询记录详情 | `recordId` | `recordId`、`type`、`textContent`、`transcript`、`files`、`location`、`occurredAt` | 用户登录 | 记录归属当前用户；记录未删除。 |
| `PATCH` | `/api/v1/app/records/{recordId}` | 编辑记录 | `textContent`、`fileIds`、`locationId`、`occurredAt` | `recordId`、`updatedAt` | 用户登录 | 记录归属当前用户；文件和地点归属当前用户。 |
| `DELETE` | `/api/v1/app/records/{recordId}` | 删除记录 | `confirm` | `recordId`、`deletedAt` | 用户登录 | 记录归属当前用户；删除后禁止进入新生成任务。 |

### 4.4 文件

| 方法 | 路径 | 用途 | 主要请求字段 | 主要响应字段 | 鉴权要求 | 关键校验 |
|---|---|---|---|---|---|---|
| `POST` | `/api/v1/app/files/upload-token` | 获取对象存储上传凭证 | `fileType`、`mimeType`、`sizeBytes`、`checksum`、`width`、`height`、`durationMs` | `fileId`、`bucket`、`objectKey`、`uploadUrl`、`headers`、`expiresAt` | 用户登录；`Idempotency-Key` | 文件类型和 MIME 白名单；大小上限；上传频控。 |
| `POST` | `/api/v1/app/files/complete` | 确认文件上传完成 | `fileId`、`checksum`、`sizeBytes`、`takenAt`、`exifLocation` | `fileId`、`storageStatus`、`thumbnailFileId`、`downloadUrlExpiresAt` | 用户登录；`Idempotency-Key` | 文件归属当前用户；对象存在性校验；大小和校验值一致。 |
| `GET` | `/api/v1/app/files/{fileId}/download-url` | 获取私密文件短期下载 URL | `variant` | `fileId`、`downloadUrl`、`expiresAt` | 用户登录 | 文件归属当前用户；文件状态为 `available`；URL 短有效期。 |
| `DELETE` | `/api/v1/app/files/{fileId}` | 删除文件元数据和对象存储引用 | `confirm` | `fileId`、`deletedAt` | 用户登录 | 文件归属当前用户；已公开资源按分享状态处理。 |

### 4.5 位置

| 方法 | 路径 | 用途 | 主要请求字段 | 主要响应字段 | 鉴权要求 | 关键校验 |
|---|---|---|---|---|---|---|
| `POST` | `/api/v1/app/locations` | 创建基础地点或手动地点 | `name`、`latitude`、`longitude`、`address`、`placeType`、`source`、`startedAt`、`endedAt` | `locationId`、`name`、`createdAt` | 用户登录；`Idempotency-Key` | 经纬度范围；来源枚举；不接收后台持续轨迹。 |
| `GET` | `/api/v1/app/locations` | 查询地点列表 | `startAt`、`endAt`、`placeType`、`cursor`、`limit` | `items`、`pageInfo` | 用户登录 | 只返回当前用户未删除地点；最大 `limit` 为 50。 |
| `PATCH` | `/api/v1/app/locations/{locationId}` | 编辑地点 | `name`、`address`、`placeType`、`startedAt`、`endedAt` | `locationId`、`updatedAt` | 用户登录 | 地点归属当前用户；时间范围合法。 |
| `DELETE` | `/api/v1/app/locations/{locationId}` | 删除地点 | `confirm` | `locationId`、`deletedAt` | 用户登录 | 地点归属当前用户；删除后不得进入新生成任务。 |

### 4.6 生成任务

| 方法 | 路径 | 用途 | 主要请求字段 | 主要响应字段 | 鉴权要求 | 关键校验 |
|---|---|---|---|---|---|---|
| `POST` | `/api/v1/app/generation-tasks` | 创建 AI 图文回忆生成任务 | `taskType`、`startDate`、`endDate`、`style`、`sourceTypes`、`recordIds`、`fileIds`、`locationIds`、`useLocation` | `taskId`、`status`、`quotaCharged`、`queuedAt` | 用户登录；`Idempotency-Key` | 额度充足；时间范围不超过配置；照片数不超过配置；素材归属当前用户且未删除。 |
| `GET` | `/api/v1/app/generation-tasks/{taskId}` | 查询任务状态 | `taskId` | `taskId`、`status`、`progress`、`errorCode`、`errorMessage`、`resultMemoryId` | 用户登录 | 任务归属当前用户；状态枚举合法。 |
| `POST` | `/api/v1/app/generation-tasks/{taskId}/retry` | 重试失败任务 | `retryReason` | `taskId`、`status`、`retryCount`、`quotaCharged` | 用户登录；`Idempotency-Key` | 仅 `failed` 可重试；重试次数未超限；系统原因失败不重复扣次数。 |
| `POST` | `/api/v1/app/generation-tasks/{taskId}/cancel` | 取消排队中任务 | `cancelReason` | `taskId`、`status`、`quotaRefunded` | 用户登录 | 仅 `pending`、`queued` 可取消；按消费状态决定额度返还。 |

### 4.7 回忆

| 方法 | 路径 | 用途 | 主要请求字段 | 主要响应字段 | 鉴权要求 | 关键校验 |
|---|---|---|---|---|---|---|
| `GET` | `/api/v1/app/memories` | 查询回忆列表 | `startDate`、`endDate`、`visibility`、`cursor`、`limit` | `items`、`pageInfo` | 用户登录 | 只返回当前用户未删除回忆；游标分页。 |
| `GET` | `/api/v1/app/memories/{memoryId}` | 查询回忆详情 | `memoryId` | `memoryId`、`title`、`summary`、`content`、`timeline`、`files`、`locationSummary`、`visibility` | 用户登录 | 回忆归属当前用户；回忆未删除。 |
| `PATCH` | `/api/v1/app/memories/{memoryId}` | 编辑回忆标题、正文、照片和封面 | `title`、`summary`、`content`、`timeline`、`fileIds`、`coverFileId` | `memoryId`、`updatedAt`、`publicShareSynced` | 用户登录 | 回忆归属当前用户；公开回忆仅同步公开字段白名单。 |
| `POST` | `/api/v1/app/memories/{memoryId}/save` | 保存 AI 生成草稿 | `confirm` | `memoryId`、`status`、`savedAt` | 用户登录；`Idempotency-Key` | 草稿状态可保存；回忆归属当前用户。 |
| `DELETE` | `/api/v1/app/memories/{memoryId}` | 删除回忆 | `confirm` | `memoryId`、`deletedAt`、`shareDisabled` | 用户登录 | 回忆归属当前用户；删除后公开分享立即失效。 |

### 4.8 公开分享管理

| 方法 | 路径 | 用途 | 主要请求字段 | 主要响应字段 | 鉴权要求 | 关键校验 |
|---|---|---|---|---|---|---|
| `POST` | `/api/v1/app/memories/{memoryId}/public-share` | 创建或开启公开分享 | `title`、`description`、`coverFileId`、`publicFileIds`、`expiresAt` | `shareId`、`shareToken`、`shareUrl`、`status` | 用户登录；`Idempotency-Key` | 回忆和公开图片归属当前用户；分享 token 不低于 128 bit 随机熵。 |
| `GET` | `/api/v1/app/public-shares/{shareId}` | 查询当前用户分享配置 | `shareId` | `shareId`、`memoryId`、`status`、`shareUrl`、`viewCount`、`expiresAt` | 用户登录 | 分享归属当前用户；分享状态与回忆状态一致。 |
| `PATCH` | `/api/v1/app/public-shares/{shareId}` | 更新公开分享范围 | `title`、`description`、`coverFileId`、`publicFileIds`、`expiresAt` | `shareId`、`status`、`updatedAt` | 用户登录 | 分享归属当前用户；公开字段白名单；更新后刷新公开缓存。 |
| `POST` | `/api/v1/app/public-shares/{shareId}/disable` | 用户关闭公开分享 | `reason` | `shareId`、`status`、`disabledAt` | 用户登录 | 分享归属当前用户；关闭后 Next.js 分享页展示失效页。 |

### 4.9 额度、配置与合规

| 方法 | 路径 | 用途 | 主要请求字段 | 主要响应字段 | 鉴权要求 | 关键校验 |
|---|---|---|---|---|---|---|
| `GET` | `/api/v1/app/quota/generation` | 查询生成额度 | 无 | `freeLimit`、`usedCount`、`bonusCount`、`remainingCount`、`periodStart`、`periodEnd` | 用户登录 | 当前用户额度周期唯一；会员字段仅预留展示。 |
| `GET` | `/api/v1/app/config/client` | 获取客户端远程配置 | `platform`、`appVersion`、`channel` | `maxPhotoCount`、`maxDateRangeDays`、`enabledLoginProviders`、`styleOptions`、`policyVersions` | 可无登录 | 按平台和渠道返回；不返回服务端密钥。 |
| `GET` | `/api/v1/app/config/policies` | 获取协议和隐私政策链接 | `platform`、`appVersion` | `privacyPolicyUrl`、`userAgreementUrl`、`personalInfoListUrl`、`sdkListUrl`、`accountDeletionGuideUrl` | 无 | 链接必须可访问；版本号与提审材料一致。 |
| `POST` | `/api/v1/app/compliance/consent` | 记录用户协议同意 | `privacyPolicyVersion`、`userAgreementVersion`、`personalInfoListVersion`、`sdkListVersion`、`deviceId` | `consentId`、`consentedAt` | 可无登录；登录后绑定用户 | 版本非空；同意前不得初始化非必要 SDK。 |
| `GET` | `/api/v1/app/compliance/permissions` | 获取权限说明 | `platform`、`appVersion` | `permissions`、`updatedAt` | 无 | 权限用途与实际申请保持一致。 |
| `POST` | `/api/v1/app/compliance/feedback` | 提交客服或合规反馈 | `category`、`description`、`contact`、`attachments` | `feedbackId`、`createdAt` | 可选用户登录 | 内容长度限制；联系方式格式；附件归属校验。 |

## 5. Web 公开分享 API 清单

| 方法 | 路径 | 用途 | 主要请求字段 | 主要响应字段 | 鉴权要求 | 关键校验 |
|---|---|---|---|---|---|---|
| `GET` | `/api/v1/web/shares/{shareToken}` | Next.js 读取公开分享页内容 | `shareToken` | `status`、`memoryTitle`、`content`、`timeline`、`publicFiles`、`nickname`、`generatedAt`、`downloadAppUrl` | 无 | token 存在；分享为 `active`；回忆未删除；用户未注销；只返回公开白名单字段。 |
| `GET` | `/api/v1/web/shares/{shareToken}/inactive` | 读取失效页展示信息 | `shareToken` | `reasonCode`、`reasonText`、`downloadAppUrl` | 无 | 分享关闭、过期、下架或回忆删除时返回统一失效信息；不暴露隐私。 |
| `POST` | `/api/v1/web/shares/{shareToken}/reports` | 提交分享投诉 | `reason`、`description`、`contact`、`visitorDeviceId` | `reportId`、`status`、`createdAt` | 无；`Idempotency-Key` | 分享 token 可解析；投诉原因枚举；IP 和设备限流。 |
| `GET` | `/api/v1/web/shares/{shareToken}/open-graph` | 获取社交预览字段 | `shareToken` | `title`、`description`、`coverImageUrl`、`url`、`siteName` | 无 | 仅返回公开标题、摘要、封面；封面使用公开副本或受控图片代理。 |
| `POST` | `/api/v1/web/shares/{shareToken}/view` | 记录分享页访问 | `visitorDeviceId`、`referer`、`userAgent` | `viewRecorded`、`viewCount` | 无 | 访问计数防刷；日志脱敏。 |

## 6. 管理后台 API 清单

| 方法 | 路径 | 用途 | 主要请求字段 | 主要响应字段 | 鉴权要求 | 关键校验 |
|---|---|---|---|---|---|---|
| `POST` | `/api/v1/admin/auth/login` | 管理员登录 | `username`、`password`、`mfaCode` | `adminToken`、`refreshToken`、`roles`、`permissions` | 无 | 密码校验；MFA 校验；IP 限流。 |
| `POST` | `/api/v1/admin/auth/logout` | 管理员退出 | 无 | `loggedOut` | 管理员登录 | 吊销后台 token；写审计日志。 |
| `GET` | `/api/v1/admin/users` | 用户查询 | `phoneMasked`、`userId`、`status`、`registeredStart`、`registeredEnd`、`page`、`pageSize` | `items`、`total` | 管理员登录；用户查询权限 | 查询条件最小化；敏感字段脱敏；访问写审计。 |
| `GET` | `/api/v1/admin/users/{userId}` | 用户详情 | `userId` | `userId`、`phoneMasked`、`status`、`registeredAt`、`lastLoginAt`、`quotaSummary` | 管理员登录；用户详情权限 | 不返回完整手机号、原始语音、精确位置。 |
| `GET` | `/api/v1/admin/generation-tasks` | 生成任务查询 | `userId`、`status`、`taskType`、`startAt`、`endAt`、`page`、`pageSize` | `items`、`total` | 管理员登录；任务查询权限 | 时间范围必填或默认限制；错误信息脱敏。 |
| `GET` | `/api/v1/admin/generation-tasks/{taskId}` | 生成任务详情 | `taskId` | `taskId`、`userId`、`status`、`inputSummary`、`errorCode`、`retryCount`、`costSummary` | 管理员登录；任务详情权限 | 不返回不必要原始敏感输入；查看写审计。 |
| `GET` | `/api/v1/admin/share-reports` | 分享投诉列表 | `status`、`reason`、`startAt`、`endAt`、`page`、`pageSize` | `items`、`total` | 管理员登录；投诉处理权限 | 按状态和时间查询；联系方式脱敏展示。 |
| `PATCH` | `/api/v1/admin/share-reports/{reportId}` | 处理分享投诉 | `status`、`handleNote` | `reportId`、`status`、`handledAt` | 管理员登录；投诉处理权限 | 投诉存在；状态流转合法；写审计日志。 |
| `POST` | `/api/v1/admin/public-shares/{shareId}/disable` | 管理员下架分享 | `reason`、`handleNote` | `shareId`、`status`、`disabledAt` | 管理员登录；分享下架权限 | 下架原因必填；公开页立即失效并刷新缓存。 |
| `GET` | `/api/v1/admin/configs` | 查询系统配置 | `group` | `configs`、`updatedAt` | 管理员登录；配置查看权限 | 只返回业务配置，不返回密钥。 |
| `PATCH` | `/api/v1/admin/configs` | 修改系统配置 | `freeGenerationLimit`、`maxPhotoCount`、`maxDateRangeDays`、`aiEnabled`、`enabledLoginProviders` | `updatedKeys`、`updatedAt` | 管理员登录；配置修改权限 | 数值范围；高成本开关二次确认；写审计。 |
| `GET` | `/api/v1/admin/audit-logs` | 查询审计日志 | `actorId`、`action`、`targetType`、`targetId`、`startAt`、`endAt`、`page`、`pageSize` | `items`、`total` | 管理员登录；审计查看权限 | 时间范围限制；日志不可被普通管理员删除或修改。 |
| `GET` | `/api/v1/admin/dashboard/overview` | 数据看板 | `startAt`、`endAt` | `registeredUsers`、`firstRecordRate`、`generationSuccessRate`、`shareRate`、`reportCount`、`queueBacklog` | 管理员登录；数据看板权限 | 指标聚合脱敏；避免扫描全表。 |

## 7. Worker 内部任务契约

### 7.1 Redis Stream 设计

| 项 | 设计 |
|---|---|
| Stream 名称 | `suiyi:generation:stream`、`suiyi:asr:stream`、`suiyi:image-summary:stream`、`suiyi:compensation:stream` |
| Consumer Group | `generation-workers`、`asr-workers`、`image-summary-workers`、`compensation-workers` |
| 消息投递方 | Spring Boot API 创建任务后写入 Redis Stream。 |
| 消息消费方 | Spring Boot Worker 消费消息，执行 ASR、图片摘要、AI 图文生成和补偿任务。 |
| 状态落库 | 任务真实状态以 PostgreSQL 的 `generation_tasks` 为准，Redis Stream 只作为异步投递通道。 |

### 7.2 消息结构

```json
{
  "messageId": "redis-stream-id",
  "eventType": "generation.memory.create",
  "taskId": "b9e0e5e4-21b4-4e5f-a5a1-2a9a06b17d7c",
  "userId": "f27c2873-f9b0-46b4-8b31-933c91c23a58",
  "taskType": "memory_text_image",
  "style": "healing",
  "startDate": "2026-06-01",
  "endDate": "2026-06-04",
  "inputSnapshotVersion": 1,
  "idempotencyKey": "idem_202606041200000001",
  "traceId": "trace_202606041200000001",
  "createdAt": "2026-06-04T12:00:00+08:00",
  "attempt": 1,
  "maxAttempts": 3,
  "timeoutSeconds": 120
}
```

### 7.3 任务状态机

```text
pending → queued → processing → succeeded
pending → queued → processing → failed
pending → queued → cancelled
processing → retrying → queued
processing → timeout → failed
failed → retrying → queued
```

| 状态 | 含义 | 进入条件 |
|---|---|---|
| `pending` | API 已创建任务，尚未入队完成。 | 接口请求通过校验并落库。 |
| `queued` | 任务已写入 Redis Stream。 | API 入队成功。 |
| `processing` | Worker 已领取并开始处理。 | Worker 校验任务状态和归属后更新。 |
| `retrying` | 任务准备重试。 | 系统错误、第三方暂时失败或用户触发重试。 |
| `succeeded` | 已生成回忆草稿。 | Worker 保存 `memories` 后回写成功。 |
| `failed` | 任务失败且不可继续自动重试。 | 达到重试上限、输入无效、超时或第三方持续失败。 |
| `cancelled` | 用户取消排队任务。 | 用户在未处理前取消。 |
| `timeout` | 处理超过最大时长。 | 补偿任务扫描发现超时。 |

### 7.4 内部服务边界

| 方法 | 路径 | 用途 | 主要请求字段 | 主要响应字段 | 鉴权要求 | 关键校验 |
|---|---|---|---|---|---|---|
| `POST` | `/internal/v1/worker/generation-tasks/{taskId}/start` | Worker 标记任务开始处理 | `workerId`、`traceId`、`attempt` | `taskId`、`status`、`inputSnapshot` | 内部服务凭证 | 任务为 `queued` 或 `retrying`；乐观锁防重复消费。 |
| `POST` | `/internal/v1/worker/generation-tasks/{taskId}/heartbeat` | Worker 上报心跳 | `workerId`、`progress`、`stage` | `taskId`、`lastHeartbeatAt` | 内部服务凭证 | 任务处于 `processing`；worker 与任务锁一致。 |
| `POST` | `/internal/v1/worker/generation-tasks/{taskId}/succeed` | Worker 回写成功结果 | `workerId`、`memoryDraft`、`costSummary`、`providerTrace` | `taskId`、`status`、`memoryId` | 内部服务凭证 | 回忆内容字段完整；公开状态默认私密。 |
| `POST` | `/internal/v1/worker/generation-tasks/{taskId}/fail` | Worker 回写失败 | `workerId`、`errorCode`、`errorMessage`、`retryable`、`costSummary` | `taskId`、`status`、`quotaRefunded` | 内部服务凭证 | 错误码标准化；系统原因失败返还额度；敏感错误脱敏。 |
| `POST` | `/internal/v1/worker/generation-tasks/{taskId}/requeue` | 内部重试入队 | `reason`、`nextAttempt`、`delaySeconds` | `taskId`、`status`、`nextRunAt` | 内部服务凭证 | 未超过最大重试次数；任务状态允许重试。 |
| `POST` | `/internal/v1/worker/compensation/scan` | 触发补偿扫描 | `statusList`、`olderThanSeconds`、`limit` | `scannedCount`、`fixedCount`、`requeuedCount`、`failedCount` | 内部服务凭证 | 仅扫描 `queued`、`processing`、`retrying`；单次数量限制。 |

### 7.5 重试、超时与补偿规则

| 场景 | 规则 |
|---|---|
| Redis Stream 重复投递 | Worker 先用 `taskId` 查询 PostgreSQL，只有状态匹配且锁版本更新成功才处理。 |
| ASR 或图片摘要失败 | 可重试错误最多自动重试 3 次；不可重试错误保留原始素材，生成任务可降级使用已有文本和图片元数据。 |
| AI 生成失败 | 第三方限流、网络错误可自动重试；内容安全、输入为空、素材失效直接失败。 |
| 任务超时 | `processing` 超过配置时长后进入失败或重新入队；已扣额度按系统原因返还。 |
| Worker 宕机 | 补偿任务扫描长时间无心跳任务，释放锁并重新入队。 |
| 额度一致性 | 创建任务时冻结或扣减额度；系统原因失败返还；用户取消排队任务返还。 |
| 公开状态 | Worker 生成的回忆草稿默认 `private`，必须由用户主动创建公开分享。 |

## 8. MVP 优先级排序

### 8.1 P0 必须开发

- 用户端认证：短信登录、微信登录、QQ 登录、刷新登录态、退出登录。
- 账号基础：账号信息、手机号绑定、账号注销请求和注销状态。
- 记录：创建、列表、详情、编辑、删除。
- 文件：上传凭证、上传完成确认、短期下载 URL、删除。
- 位置：创建、列表、编辑、删除。
- 生成任务：创建、状态查询、失败重试、取消排队任务。
- 回忆：列表、详情、编辑、保存、删除。
- 公开分享管理：创建分享、查询分享、更新公开范围、关闭分享。
- Web 分享页：公开读取、失效页、投诉提交、社交预览字段、访问计数。
- Worker：Redis Stream 入队消费、任务状态机、成功回写、失败回写、重试、超时补偿。
- 合规：协议链接、权限说明、用户协议同意记录。
- 基础管理后台：管理员登录、用户查询、生成任务查询、投诉列表、投诉处理、分享下架、审计日志。

### 8.2 P1 提审候选

- 额度与配置：免费生成次数、照片数量上限、时间范围上限、登录方式开关、AI 服务开关。
- 管理后台数据看板：注册、首次记录、首次生成、生成成功率、分享率、投诉量、队列堆积。
- 成本控制：生成成本统计、失败率统计、按用户维度的调用次数统计。
- 合规反馈：客服与合规反馈提交。
- 后台配置修改：免费次数、照片数量、时间范围、AI 开关、登录方式开关。
- 分享页防刷：访问计数去重、投诉限流、基础 WAF/CDN 策略配合。

### 8.3 P2 后续预留

- 数据导出接口。
- 周末、假期、纪念日自动生成建议。
- AI 主动发现值得纪念片段。
- 长图分享生成。
- 会员权益接口。
- 激励视频换取生成次数接口。
- 视频生成任务接口。
- 旅行地图和持续轨迹相关接口。
- 情侣、家庭、多人共同回忆接口。
- 模板市场和高级风格配置接口。
