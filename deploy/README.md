# 随忆 APP 部署与环境说明

本文档覆盖第一阶段 OPS-01、OPS-02、OPS-03 的首批交付：本地开发依赖、CI 初版、环境边界和密钥管理原则。

## 本地开发环境

本地开发使用 Docker Compose 启动 PostgreSQL、Redis 和 MinIO。MinIO 仅用于模拟对象存储，不代表测试或生产环境的最终云资源。

```powershell
Copy-Item .env.example .env
docker compose --env-file .env -f deploy\docker-compose.dev.yml up -d
docker compose --env-file .env -f deploy\docker-compose.dev.yml ps
```

默认端口：

| 组件 | 地址 | 用途 |
|---|---|---|
| PostgreSQL | `localhost:5432` | API、Worker 本地数据存储 |
| Redis | `localhost:6379` | Redis Stream 任务队列 |
| MinIO API | `localhost:9000` | 本地对象存储占位 |
| MinIO Console | `localhost:9001` | 本地对象存储控制台 |

`minio-init` 会创建 `.env` 中声明的私有素材桶和公开分享资源桶占位；本地默认不开放匿名访问，公开分享的访问控制由应用和签名 URL 流程处理。

停止环境：

```powershell
docker compose --env-file .env -f deploy\docker-compose.dev.yml down
```

## 环境边界

### 开发环境

- 面向个人本地开发和骨架联调。
- 可以使用 `.env` 中的开发占位值，但不得放入真实生产密钥。
- 对象存储使用 MinIO，占位桶分为私有素材桶和公开分享桶。
- 数据可随时重建，不承载真实用户数据。

### 测试环境

- 面向 API、Worker、Next.js、Flutter 测试包的集成验证。
- 使用独立数据库、Redis、对象存储桶和域名，不复用生产资源。
- 所有上传、下载链路应使用短期签名 URL。
- 公开分享资源必须与原始私密素材分桶或分路径隔离。

### 生产环境

- 仅使用受控云资源和正式域名，必须启用 HTTPS。
- PostgreSQL、Redis、对象存储、CDN 应具备备份、监控和访问控制。
- 原始照片、语音、位置等私密素材默认进入私有桶。
- 公开分享内容只暴露用户主动公开后的派生资源，不直接暴露原始私密素材。

## 密钥管理原则

- `.env.example` 只保留占位值，不得写入真实密钥。
- `.env`、云厂商密钥、短信密钥、AI 服务密钥、JWT 密钥不得提交到仓库。
- 测试和生产环境应使用 GitHub Actions Secrets、云厂商 KMS 或 Secrets Manager 管理密钥。
- CI 日志不得打印密钥原文；脚本中不得使用 `echo` 输出敏感变量。
- 密钥应按环境隔离，开发、测试、生产不得共用同一组凭据。
- 生产密钥应具备轮换机制和最小权限策略。

## CI 初版边界

`.github/workflows/ci.yml` 当前包含三个首批占位任务：

- Web install/build：当 `apps/web/package.json` 存在时执行安装和构建。
- Java Maven build：当 `services/api/pom.xml` 或 `services/worker/pom.xml` 存在时执行 Maven 验证。
- 数据库迁移静态检查：当 `database/migrations` 存在时检查 Flyway 命名和高风险语句。

这些任务允许其他代理并行创建 `apps/`、`services/`、`database/` 后自动进入真实构建路径。
