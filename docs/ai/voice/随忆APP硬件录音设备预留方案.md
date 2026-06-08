# 随忆 APP 硬件录音设备预留方案

## 1. 第一阶段结论

第一阶段不接入类似 DJI Mic Mini 的第三方硬件录音设备。当前只实现 App 内录音和云端 ASR 转写。

## 2. 后续接入方向

| 方向 | 说明 |
|---|---|
| 文件导入 | 用户从硬件设备导出的音频文件导入 App。 |
| 蓝牙设备 | 通过系统蓝牙音频输入录制，避免直接接入设备私有协议。 |
| 厂商 SDK | 若需要读取设备文件列表或控制设备，需评估厂商 SDK 合规和稳定性。 |
| 桌面同步 | 后续可考虑桌面端或 Web 上传音频。 |

## 3. 预留数据字段

- `files.metadata.deviceBrand`
- `files.metadata.deviceModel`
- `files.metadata.importSource`
- `files.metadata.originalFileName`

这些字段第一阶段仅作为可选元数据，不影响主流程。

## 4. 合规风险

- 设备 SDK 是否采集设备标识。
- 是否需要蓝牙权限、附近设备权限。
- 是否读取用户文件系统。
- 是否涉及跨 App 文件共享。
- 是否需要新增隐私政策说明。
