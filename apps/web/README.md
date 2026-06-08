# 随忆 Web

本目录承载第一阶段 Next.js Web 能力：

- 公开分享页。
- 分享失效页。
- 分享举报页。
- 管理后台登录入口。

## 本地启动

```powershell
npm install
npm run dev
```

默认 API 地址为：

```text
http://localhost:8080
```

可通过环境变量覆盖：

```text
SUIYI_API_BASE_URL=https://api.example.com
```

## 隐私边界

- 公开分享页只展示 API 返回的公开白名单字段。
- 分享失效页不展示原始标题、照片或正文。
- 举报页只收集处理投诉必要的信息。
- 管理后台与用户端登录态隔离。
