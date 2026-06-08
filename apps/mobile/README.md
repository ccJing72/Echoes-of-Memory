# 随忆 Flutter 客户端

本目录是随忆 APP 第一阶段 Flutter 客户端骨架，当前覆盖 FL-01 和 FL-02 的研发起点：

- `lib/app`：App 根组件、主题、路由。
- `lib/core`：认证状态、隐私守卫、配置等基础能力。
- `lib/shared`：底部导航和通用组件。
- `lib/features`：按业务模块拆分。

## 隐私启动规则

- 启动页不索权。
- 用户同意隐私政策前，不初始化微信、QQ、统计、崩溃监控、推送等非必要 SDK。
- 用户未勾选协议时，登录按钮不可提交。
- 相册、麦克风、位置权限只在具体场景前置说明后申请。

## 本地验证

当前主机未识别 `flutter` 命令，安装 Flutter SDK 后执行：

```powershell
flutter pub get
flutter test
flutter run
```
