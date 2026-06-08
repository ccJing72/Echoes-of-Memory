# 随忆 APP 接口契约索引

## 1. 用户端 API

| 模块 | 前缀 | 说明 |
|---|---|---|
| 认证 | `/api/v1/app/auth` | 短信、微信、QQ、刷新 token、退出。 |
| 账号 | `/api/v1/app/account` | 当前账号、手机号绑定、注销。 |
| 记录 | `/api/v1/app/records` | 记录创建、查询、编辑、删除。 |
| 文件 | `/api/v1/app/files` | 上传凭证、上传完成、短期下载 URL。 |
| 地点 | `/api/v1/app/locations` | 地点创建、查询、编辑、删除。 |
| 生成任务 | `/api/v1/app/generation-tasks` | 创建、查询、重试、取消。 |
| 回忆 | `/api/v1/app/memories` | 列表、详情、编辑、保存、删除。 |
| 公开分享管理 | `/api/v1/app/public-shares` | 分享配置、关闭分享。 |
| 配置合规 | `/api/v1/app/config`、`/api/v1/app/compliance` | 客户端配置、协议、权限说明。 |

## 2. Web 公开分享 API

| 路径 | 说明 |
|---|---|
| `GET /api/v1/web/shares/{shareToken}` | 读取公开分享内容。 |
| `GET /api/v1/web/shares/{shareToken}/inactive` | 读取失效页信息。 |
| `POST /api/v1/web/shares/{shareToken}/reports` | 提交投诉。 |
| `GET /api/v1/web/shares/{shareToken}/open-graph` | 获取社交预览字段。 |
| `POST /api/v1/web/shares/{shareToken}/view` | 记录访问。 |

## 3. 管理后台 API

| 模块 | 说明 |
|---|---|
| 管理员认证 | 登录、退出、MFA。 |
| 用户查询 | 用户列表、详情、脱敏展示。 |
| 生成任务查询 | 任务列表、详情、错误排查。 |
| 投诉处理 | 投诉列表、处理状态、下架。 |
| 系统配置 | 免费次数、照片数量、时间范围、AI 开关。 |
| 审计日志 | 后台敏感操作查询。 |
| 数据看板 | 注册、生成、分享、失败率、队列指标。 |

## 4. 详细文档

完整字段和校验规则以 `docs/随忆APP第一阶段后端接口清单.md` 为准。

## 5. M3 推进文档

| 文档 | 用途 |
|---|---|
| `docs/dev/随忆APP_M3后端接口缺口与优先级.md` | 梳理已实现接口、M3 缺口、下一批后端接口优先级和鉴权/幂等/错误码边界。 |
| `docs/dev/随忆APP_M3Flutter客户端任务拆解.md` | 拆解 Flutter 客户端 M3 下一批 P0 任务、文件范围、API 对接和测试建议。 |
| `docs/dev/随忆APP_M3数据库模型复核与迁移建议.md` | 复核数据库模型覆盖度、索引约束、生命周期规则和下一批迁移建议。 |
| `docs/security/随忆APP_M3安全验收关口.md` | 定义 M3 登录、记录、文件、生成、回忆、分享、举报和注销的安全门禁。 |
