# 随忆 API 服务骨架

## 目标

本目录对应 API-01，提供 Spring Boot 3.x API 工程骨架，目标 JDK 为 17。

## 已包含能力

- 健康检查：`GET /api/v1/app/health`
- Actuator 健康检查：`GET /actuator/health`
- 统一成功响应：`success`、`data`、`meta.requestId`、`meta.serverTime`
- 统一错误响应：`success=false`、`error.code`、`error.message`、`error.details`、`meta`
- 请求 ID：使用 `X-Request-Id` 请求头；缺失时由服务端生成
- 日志脱敏基础：`SensitiveDataMasker` 支持手机号、`token`、`password` 的最小脱敏

## 本阶段边界

- 不接入真实短信、微信、QQ、对象存储或 AI 密钥。
- 不写入数据库迁移；数据库目录由其他代理负责。
- 当前只提供 API-01 所需骨架，后续 API-02 起再接入鉴权、限流、审计和业务接口。

## 推荐验证命令

```powershell
cd services\api
mvn test
mvn spring-boot:run
```

启动后可访问：

```powershell
Invoke-RestMethod http://localhost:8080/api/v1/app/health
Invoke-RestMethod http://localhost:8080/actuator/health
```
