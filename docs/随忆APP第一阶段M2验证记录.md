# 随忆 APP 第一阶段 M2 验证记录

## 1. 验证时间

2026-06-04。

## 2. 已通过验证

| 模块 | 命令 | 结果 |
|---|---|---|
| API 测试 | 临时设置 `JAVA_HOME=C:\Users\jingc\.vscode\extensions\redhat.java-1.54.0-win32-x64\jre\21.0.10-win32-x86_64` 后执行 `mvn test`，工作目录 `services/api` | 31 个测试全部通过。 |
| Worker 测试 | 临时设置同一 JDK 21 后执行 `mvn test`，工作目录 `services/worker` | 4 个测试全部通过。 |
| Web 单元测试 | `npm test`，工作目录 `apps/web` | 2 个测试文件、4 个测试全部通过。 |
| Web 生产构建 | `npm run build`，工作目录 `apps/web` | Next.js 构建通过，生成 `/`、`/admin/login`、`/share/[token]`、失效页和举报页路由。 |
| 数据库迁移静态检查 | `powershell -NoProfile -ExecutionPolicy Bypass -File scripts\check-migrations.ps1` | 通过。 |
| 占位词扫描 | 检查常见未完成标记 | 无命中。 |

## 3. 受本机环境限制的验证

| 模块 | 命令 | 当前结果 | 处理 |
|---|---|---|---|
| 默认 Java 环境 | `java -version` | 默认仍为 Java 8。 | 服务端命令需临时切换到本机 JDK 21，或安装正式 JDK 17+ 并更新 `JAVA_HOME`。 |
| Flutter | `flutter --version` | 当前未识别 `flutter` 命令。 | 安装 Flutter SDK 后执行 `flutter pub get`、`flutter test`。 |
| Dart | `dart --version` | 当前未识别 `dart` 命令。 | 安装 Flutter SDK 后随 SDK 验证。 |
| PostgreSQL 实库迁移 | `psql --version` | 当前未识别 `psql` 命令。 | 安装 PostgreSQL 客户端或使用 Docker 后执行迁移。 |
| Docker 本地环境 | `docker --version` | 当前未识别 `docker` 命令。 | 安装 Docker Desktop 后执行 `docker compose --env-file .env.example -f deploy\docker-compose.dev.yml up -d`。 |

## 4. M2 当前结论

M2 技术底座已经完成代码和文档层面的首版落地：

- Flutter 客户端骨架：`apps/mobile`。
- Spring Boot API 骨架：`services/api`。
- Spring Boot Worker 骨架：`services/worker`。
- PostgreSQL 初始迁移：`database/migrations/V1__initial_schema.sql`。
- Next.js Web 骨架：`apps/web`。
- 本地开发环境和 CI：`.env.example`、`.github/workflows/ci.yml`、`deploy/docker-compose.dev.yml`。
- 安全和合规基线：`docs/security`、`docs/compliance`。

进入 M3 后仍需补齐：

- Flutter SDK 环境下客户端测试。
- PostgreSQL 实库迁移验证。
- Docker 本地依赖启动验证。
- Code Reviewer 对后续 M3 接口切片的持续质量审查。
