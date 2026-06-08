# 随忆 APP 第一阶段集成约定

## 1. 目的

本文档约定第一阶段各工程模块的边界、端口、环境变量和本地启动顺序，避免 Flutter、Spring Boot API、Spring Boot Worker、Next.js Web、PostgreSQL、Redis Stream 在并行开发中出现契约漂移。

## 2. 模块边界

| 模块 | 路径 | 职责 |
|---|---|---|
| Flutter 客户端 | `apps/mobile` | App 启动、隐私同意、登录、记录、素材、生成、回忆、分享、我的和合规入口。 |
| Web 前端 | `apps/web` | 公开分享页、分享失效页、举报页、管理后台前端入口。 |
| API 服务 | `services/api` | 用户端 API、Web 公开 API、管理后台 API、鉴权、对象级授权、数据库写入。 |
| Worker 服务 | `services/worker` | Redis Stream 消费、ASR、图片摘要、AI 图文生成、失败重试、超时补偿。 |
| 数据库 | `database/migrations` | PostgreSQL 初始化迁移、枚举、表、索引、基础配置。 |
| 部署配置 | `deploy` | 本地开发依赖、测试环境和生产环境部署说明。 |

## 3. 本地默认端口

| 服务 | 默认端口 | 说明 |
|---|---:|---|
| Next.js Web | 3000 | 公开分享页和后台前端。 |
| Spring Boot API | 8080 | App、Web、Admin API。 |
| Spring Boot Worker | 8081 | Worker 健康检查和内部观测端口。 |
| PostgreSQL | 5432 | 本地开发数据库。 |
| Redis | 6379 | 缓存、限流、Redis Stream。 |
| MinIO | 9000 / 9001 | 本地对象存储模拟，生产使用国内云对象存储。 |

## 4. API 前缀

| 类型 | 前缀 |
|---|---|
| 用户端 API | `/api/v1/app` |
| Web 公开分享 API | `/api/v1/web` |
| 管理后台 API | `/api/v1/admin` |
| Worker 内部契约 | `/internal/v1/worker` |

## 5. Redis Stream 约定

| 项 | 值 |
|---|---|
| Stream 名称 | `suiyi:generation-tasks` |
| Consumer Group | `suiyi-worker` |
| 消息主键 | `taskId` |
| 状态落库 | 以 PostgreSQL `generation_tasks.status` 为准 |
| 幂等策略 | Worker 处理前按 `taskId` 和 `lock_version` 校验状态 |

## 6. 环境变量命名

| 变量 | 用途 |
|---|---|
| `SUIYI_API_BASE_URL` | 客户端和 Web 访问 API 的基础地址。 |
| `SUIYI_DATABASE_URL` | API 和 Worker 访问 PostgreSQL 的连接串。 |
| `SUIYI_REDIS_URL` | API 和 Worker 访问 Redis 的连接串。 |
| `SUIYI_OBJECT_STORAGE_ENDPOINT` | 对象存储访问入口。 |
| `SUIYI_OBJECT_STORAGE_BUCKET_PRIVATE` | 私有素材桶。 |
| `SUIYI_OBJECT_STORAGE_BUCKET_PUBLIC` | 公开分享资源桶。 |
| `SUIYI_JWT_SECRET` | 本地开发 JWT 密钥，生产必须由密钥管理服务注入。 |
| `SUIYI_AI_PROVIDER` | 云端 AI 服务供应商标识。 |
| `SUIYI_ASR_PROVIDER` | 语音转写服务供应商标识。 |

## 7. 本地启动顺序

1. 启动 PostgreSQL、Redis 和对象存储模拟服务。
2. 执行 PostgreSQL 初始迁移。
3. 启动 Spring Boot API。
4. 启动 Spring Boot Worker。
5. 启动 Next.js Web。
6. 启动 Flutter 客户端并指向本地或测试 API 地址。

## 8. 隐私和密钥规则

- `.env.example` 只能包含示例值，不能包含真实密钥。
- 隐私同意前，客户端不得初始化微信、QQ、统计、崩溃监控、推送等非必要 SDK。
- 文件上传必须使用短期签名 URL。
- 公开分享资源必须与原始私密素材隔离。
- 管理后台查看敏感数据必须写入审计日志。
