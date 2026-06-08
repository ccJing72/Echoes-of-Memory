# 随忆 Worker 服务骨架

## 目标

本目录对应 WK-01，提供 Spring Boot 3.x Worker 工程骨架，目标 JDK 为 17。

## 已包含能力

- 健康检查：`GET /internal/v1/worker/health`
- Actuator 健康检查：`GET /actuator/health`
- 任务状态枚举：`pending`、`queued`、`processing`、`retrying`、`succeeded`、`failed`、`cancelled`、`timeout`
- 最小任务处理契约：`GenerationTaskProcessor`、`GenerationTaskMessage`、`GenerationTaskResult`
- Redis Stream 契约常量：`RedisStreamContract`

## Redis Stream 契约

| 用途 | Stream 名称 | Consumer Group |
|---|---|---|
| 图文回忆生成 | `suiyi:generation:stream` | `generation-workers` |
| 语音转写 | `suiyi:asr:stream` | `asr-workers` |
| 图片摘要 | `suiyi:image-summary:stream` | `image-summary-workers` |
| 补偿扫描 | `suiyi:compensation:stream` | `compensation-workers` |

消息由 API 创建任务后写入 Redis Stream。Worker 消费消息后，真实任务状态以 PostgreSQL 的 `generation_tasks` 为准，Redis Stream 只作为异步投递通道。

## 本阶段边界

- 当前不连接真实 Redis，不写数据库，不调用真实 ASR、对象存储或 AI 服务。
- `LoggingGenerationTaskProcessor` 只用于验证最小处理接口，后续接入真实消费者时应先校验任务状态和锁版本，再执行处理。
- 失败错误码需标准化，不能透出第三方服务原始错误。

## 推荐验证命令

```powershell
cd services\worker
mvn test
mvn spring-boot:run
```

启动后可访问：

```powershell
Invoke-RestMethod http://localhost:8081/internal/v1/worker/health
Invoke-RestMethod http://localhost:8081/actuator/health
```
