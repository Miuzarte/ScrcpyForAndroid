# ADB、scrcpy 会话与 native 传输

## 分层

- `scrcpy/` 构造并封装 scrcpy 会话, 负责客户端参数和服务端参数映射
- `nativecore/` 提供直接 ADB socket、USB tunnel、mDNS 发现、MediaCodec 解码与视频渲染
- `services/` 中的 `ConnectionController`、`ConnectionStateStore`、`DeviceAdbConnectionCoordinator`、`DeviceAdbAutoReconnectManager` 和 `DeviceConnectionLogic` 管理连接生命周期
- `AppRuntime` 持有进程作用域的 `Scrcpy` 与 `DeviceConnectionServices`
- 设备连接、文件管理、录制和其他功能共享底层会话与连接状态

## mDNS 与设备地址

- `nativecore/AdbMdns` 用 JmDNS 统一处理 `_adb-tls-connect._tcp` / `_adb-tls-pairing._tcp` 服务发现和 `.local` 主机名解析, 每个可多播的本机 IPv4 地址对应一个 JmDNS 实例
- `MulticastLock` 只在发现或解析进行中持有; `AppRuntime.releaseSession()` 关闭 JmDNS 实例
- `DeviceAddress` 保存输入的稳定地址 (`IP:端口`, `.local` 主机名或完整 mDNS 服务名), `ConnectionTarget` 保存解析后的端点; 匹配、名称写回和配置绑定都按 `DeviceAddress.identityKey()` 比较
- 手动连接、快捷设备连接、自动重连、keep-alive、健康检查和配对码流程都在连接前解析地址; IPv4 端点优先, 失败后尝试 IPv6 端点
- `.local` 和 mDNS 服务名的解析结果只作为当前连接端点; 端口或 IP 变化后下一次重连按保存的名称重新解析

## 会话所有权

- `Scrcpy` 和 `DeviceConnectionServices` 属于 `AppRuntime`, 不随 Compose 重组的生命周期重建
- 从组合中重建实例会丢失正在运行的会话和连接状态, 症状包括全屏立即退出或连接状态丢失
- 配置变更通过 `Scrcpy.sessionConfig` 更新; 使用前先取得快照, 不能 new 一个新会话
- `MainActivity` 只在 `isFinishing` 时释放会话; 普通 Activity 重建不释放

## 视频渲染

- 视频 surface 通过 `NativeCoreFacade` 注册; `VideoSurfaceRole` 区分预览与全屏, 全屏目标不会被预览抢占
- 预览和全屏分别使用自己的 surface 角色, 注册由生命周期和 surface 尺寸驱动, 注销时只影响对应 surface
- `PersistentVideoRenderer` 会为新会话重建解码 surface; 不能依靠旧纹理或旧的 EGL surface 尺寸继续渲染

## 服务端版本与传输

- 客户端版本参数必须与服务端 jar 的解码器版本一致; `Scrcpy.DEFAULT_SERVER_VERSION` 与资产版本一起升级
- 资产由 Gradle 的 `downloadScrcpyServer` 在 `preBuild` 阶段从 GitHub Releases 获取并校验 SHA256; 缺失或不匹配时重新下载并清理旧版本
- 离线构建可能因无法下载该资产失败, 不要把它误判为源码编译错误
- 局域网 ADB、TCP 配对与 mDNS 发现依赖网络权限 (Android 17+ 为本地网络权限); 讨论移除权限或拆分离线版本时, 必须同时处理这些功能和 UI 入口

构建侧的工具链与服务端资产规则见 [build.md](build.md)。
