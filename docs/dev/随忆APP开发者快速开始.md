# 随忆 APP 开发者快速开始

## 1. 当前工程状态

当前仓库正在从文档态进入第一阶段工程态。首批研发目标是完成 M2 技术底座。

## 2. 推荐工具链

| 模块 | 工具 |
|---|---|
| Flutter 客户端 | Flutter SDK 稳定版、Dart SDK |
| API/Worker | JDK 17、Maven 3.9+ |
| Web | Node.js 18+、npm 9+ |
| 数据库 | PostgreSQL 15+ |
| 队列 | Redis 7+ |
| 本地对象存储 | MinIO 或云对象存储测试桶 |

## 3. 本机已知限制

- 当前检测到 Java 8，服务端完整构建需要 JDK 17。
- 当前未识别 `flutter` 命令，移动端完整构建需要安装 Flutter SDK。
- Node.js 和 npm 可用，可优先验证 Web。

## 4. 本地启动顺序

1. 根据 `.env.example` 创建本地环境变量。
2. 启动 `deploy/docker-compose.dev.yml` 中的 PostgreSQL、Redis、MinIO。
3. 执行 `database/migrations` 迁移。
4. 启动 `services/api`。
5. 启动 `services/worker`。
6. 启动 `apps/web`。
7. 启动 `apps/mobile` 并配置 API 地址。

## 5. 安全要求

- 不得把真实密钥提交到仓库。
- 不得在隐私同意前初始化非必要 SDK。
- 用户资源接口必须做对象级授权。
- 分享页只能展示公开白名单字段。
