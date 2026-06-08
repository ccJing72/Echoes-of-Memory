# 随忆 APP 代理团队配置

## 1. 说明

本项目已从 `msitarzewski/agency-agents` 仓库筛选并安装一批 Codex 自定义代理，用于后续参与随忆 APP 的产品、设计、研发、审核、上架和商业化工作。

安装位置：

> `C:\Users\jingc\.codex\agents`

外部仓库本地副本：

> `C:\Users\jingc\Documents\NEW-APP\_external\agency-agents`

## 2. 已安装代理

| 代理名称 | 文件 | 推荐用途 |
|---|---|---|
| Frontend Developer | `frontend-developer.toml` | 公开分享页、管理后台、官网、Web 前端性能与可访问性 |
| Backend Architect | `backend-architect.toml` | 后端架构、API、服务拆分、数据库与队列方案 |
| Mobile App Builder | `mobile-app-builder.toml` | Flutter/iOS/Android 客户端、权限、分享、移动端性能 |
| AI Engineer | `ai-engineer.toml` | 云端 AI 图文回忆生成、提示词、模型调用、成本与安全 |
| Technical Writer | `technical-writer.toml` | PRD、技术文档、接口文档、上架说明、开发者文档 |
| Code Reviewer | `code-reviewer.toml` | 代码审查、质量门禁、可维护性、安全与性能反馈 |
| UI Designer | `ui-designer.toml` | 视觉风格、设计系统、组件规范、回忆卡片视觉 |
| UX Architect | `ux-architect.toml` | 信息架构、交互流程、页面结构、开发可落地的 UX 规范 |
| Product Manager | `product-manager.toml` | 产品范围、路线图、指标、需求优先级、版本决策 |
| Senior Project Manager | `senior-project-manager.toml` | 研发任务拆分、排期、里程碑、交付跟踪 |
| DevOps Automator | `devops-automator.toml` | CI/CD、部署、监控、环境隔离、自动化发布 |
| Database Optimizer | `database-optimizer.toml` | 数据模型、索引、迁移、慢查询、PostgreSQL/MySQL 优化 |
| Security Engineer | `security-engineer.toml` | 威胁建模、隐私安全、权限、分享页安全、代码安全审查 |
| Voice AI Integration Engineer | `voice-ai-integration-engineer.toml` | 语音录入、音频预处理、语音转文字、后续硬件录音接入 |
| App Store Optimizer | `app-store-optimizer.toml` | iOS 和国内安卓商店素材、关键词、截图、转化率优化 |
| Compliance Auditor | `compliance-auditor.toml` | APP 备案、ICP备案、隐私政策、SDK 清单、合规自查 |

## 3. 随忆项目推荐分工

### 3.1 产品与规划

推荐代理：

- Product Manager。
- Senior Project Manager。
- Technical Writer。

适合任务：

- 更新 PRD。
- 拆版本路线图。
- 细化用户故事和验收标准。
- 将需求拆成研发任务。
- 维护项目文档。

### 3.2 设计与原型

推荐代理：

- UI Designer。
- UX Architect。
- Mobile App Builder。

适合任务：

- 设计首页、记录页、生成页、回忆详情页。
- 设计公开分享页。
- 设计权限申请前置说明。
- 制定设计系统和组件规范。
- 审查移动端交互是否符合 iOS 和 Android 习惯。

### 3.3 客户端研发

推荐代理：

- Mobile App Builder。
- Frontend Developer。
- Code Reviewer。

适合任务：

- Flutter 工程搭建。
- 相册、麦克风、位置、分享功能接入。
- 公开分享页前端实现。
- 客户端性能、崩溃率和体验审查。
- 代码审查。

### 3.4 服务端与数据

推荐代理：

- Backend Architect。
- Database Optimizer。
- Security Engineer。
- DevOps Automator。

适合任务：

- NestJS 服务架构。
- API 设计。
- 数据库表设计。
- Redis 队列设计。
- 公开分享 token 安全。
- 部署、监控、日志和告警。

### 3.5 AI 与语音

推荐代理：

- AI Engineer。
- Voice AI Integration Engineer。
- Security Engineer。

适合任务：

- AI 图文回忆生成链路。
- 语音转文字流程。
- 生成任务队列。
- 提示词和结构化输出。
- AI 调用成本控制。
- 用户隐私和敏感数据处理。

### 3.6 上架与合规

推荐代理：

- Compliance Auditor。
- App Store Optimizer。
- Technical Writer。
- Security Engineer。

适合任务：

- APP 备案和 ICP 备案清单。
- 隐私政策和用户协议。
- 第三方 SDK 清单。
- 应用商店素材。
- iOS、小米、vivo、OPPO、华为上架自查。
- 权限申请文案审核。

## 4. 推荐调用示例

可以在 Codex 中这样调用：

```text
Use the Backend Architect agent to review 随忆APP技术方案.md and identify backend architecture risks.
```

```text
Use the Mobile App Builder agent to turn 随忆APP原型页面清单.md into Flutter module tasks.
```

```text
Use the UI Designer and UX Architect agents to propose a design system for 随忆 APP.
```

```text
Use the Compliance Auditor agent to create an app store compliance checklist for iOS, 小米, vivo, OPPO, 华为.
```

```text
Use the AI Engineer and Voice AI Integration Engineer agents to design the cloud AI memory generation and speech-to-text pipeline.
```

```text
Use the Code Reviewer agent to review the current implementation for correctness, security, maintainability, and missing tests.
```

## 5. 建议使用顺序

### 5.1 继续做产品设计

1. Product Manager：确认需求和指标。
2. UX Architect：确认流程和信息架构。
3. UI Designer：设计视觉系统。
4. Technical Writer：更新文档。

### 5.2 开始研发前

1. Backend Architect：确认服务端架构。
2. Mobile App Builder：确认 Flutter 客户端架构。
3. Database Optimizer：确认数据模型。
4. Security Engineer：完成威胁建模。
5. DevOps Automator：确认部署和 CI/CD。

### 5.3 开发过程中

1. Senior Project Manager：维护任务拆分和排期。
2. Code Reviewer：对每个重要模块做审查。
3. Compliance Auditor：持续检查上架和隐私合规。
4. App Store Optimizer：准备上架素材和转化优化。

## 6. 注意事项

- 这些代理是 Codex 自定义代理，不是普通技能；安装后可能需要重启 Codex 才能在新会话中稳定识别。
- 当前只安装了与随忆项目强相关的 16 个代理，没有全量安装仓库中的 200 多个代理。
- 如果后续进入运营增长阶段，可以继续安装小红书、抖音、私域、微信订阅号、B 站、百度 SEO 等营销代理。
- 如果后续进入游戏化、硬件或鸿蒙原生开发阶段，可以再安装对应专项代理。
