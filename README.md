# 随忆 APP

随忆 APP 第一阶段目标是打通以下核心闭环：

```text
登录 → 低成本记录 → 选择素材 → 云端 AI 图文回忆 → 编辑保存 → 公开分享页传播
```

当前仓库处于第一阶段研发启动状态，首批工程目标聚焦 **M2 技术底座**：Flutter 客户端、Spring Boot API、Spring Boot Worker、Next.js Web、PostgreSQL 迁移、本地开发环境和安全基线。

## 目录结构

```text
apps/
  mobile/        Flutter 客户端
  web/           Next.js 公开分享页和管理后台前端
services/
  api/           Spring Boot API 服务
  worker/        Spring Boot Worker 服务
database/
  migrations/    PostgreSQL 数据库迁移脚本
deploy/          本地开发与部署配置
docs/            产品、技术、研发、合规和执行文档
```

## 当前本机工具链状态

- Node.js 和 npm 可用，可优先验证 `apps/web`。
- Maven 可用。
- 当前 Java 为 8，服务端目标是 JDK 17，完整 Spring Boot 3 构建需切换 JDK 17。
- 当前未识别 `flutter` 命令，Flutter 客户端完整构建需先安装 Flutter SDK。

## 关键文档

- `docs/随忆APP第一阶段研发执行看板.md`
- `docs/随忆APP第一阶段研发任务拆解.md`
- `docs/随忆APP第一阶段后端接口清单.md`
- `docs/随忆APP第一阶段数据库DDL.md`
- `docs/随忆APP第一阶段Flutter工程结构.md`
- `docs/随忆APP代理团队配置.md`

## 开发原则

- 第一阶段不接入广告 SDK、不启用支付闭环、不做视频生成、不做第三方硬件录音设备接入。
- 隐私政策同意前不得初始化非必要 SDK，不得读取非必要设备信息。
- 所有用户资源接口必须做对象级授权校验。
- 公开分享默认关闭，开启后仅暴露用户确认公开的字段。
- 真实密钥不得写入仓库，统一通过环境变量或密钥管理服务注入。
