# Change Log

## 0.9.1

- 依赖: miuix submodule 更新至 `7065441`
- 重构: 最近任务、所有应用和 `--start-app` 列表改为抽屉，并支持搜索
- 修复: 顶栏返回按钮图标改为 `ChevronBackward`
- 改进: 在新增设备与编辑设备地址时验证地址合法性
  - [pr#162](https://github.com/Miuzarte/ScrcpyForAndroid/pull/162)
- 修复: 设备卡下方不再同时显示首选地址与活跃地址, 改为连接后只显示当前活跃地址

## 0.9.0

- 新增: 支持 mDNS 服务发现与 `.local` 主机名解析, 局域网设备可直接使用完整服务名 (`实例名._adb-tls-connect._tcp` / `_adb-tls-pairing._tcp`) 或 `.local` 地址连接
- 重构: 添加设备 UX 改为独立的设备页抽屉, 包含 mDNS 服务发现、配对码配对与二维码配对
- 重构: 使用 JmDNS 统一 mDNS 发现与 `.local` 解析, 移除 NsdManager 发现、旧的连接/添加设备卡片与配对时自动发现开关
- 改进: 未连接设备时设备页保留配置组切换与参数调整卡片
- 修复: 启动投屏后设备页重复显示 Scrcpy 小标题
- 修复: 添加设备抽屉分页切换时左右留白固定且相邻页面贴在一起
- 修复: 悬浮底栏间距按系统 inset 与屏幕圆角抬高, 避免设备页列表底部被加号按钮遮挡以及终端页虚拟按键贴住底栏
- 修复: 连接 ADB 时设备状态卡在读取设备信息前短暂显示 `Disconnected`

## 0.8.6

- 修复: `--list-display` 输出解析
- 修复: 全屏画面组件模糊修复为按需时，合成方式没有正确响应抽屉状态切换至 `TextureView`

## 0.8.5

- 修复: `--vd-desktop-mode` `--vd-name` 不再根据 `--new-display` 决定是否隐藏, 同步上游行为

## 0.8.4

- 重构: 重写可排序列表, 排序时支持自动滚动
- 新增: 全屏画面引入组件模糊
- 重构: 允许画面合成方式在 `SurfaceView` 与 `TextureView` 之间按需切换以修复模糊采样问题
- 修复: 启用 SwipeBack 时横滑 DropdownPopup 也会触发返回手势
- 依赖: scrcpy-server 升级至 `v5.2`

## 0.8.3

- 修复: 底栏启用渐进式模糊, action button 接入滚动状态
- 修复: GlassTabRow surfaceAlpha 接入滚动状态

## 0.8.2

- 修复: 顶栏存在多个按钮时缺少间距
- 修复: 带图标的下拉弹窗的外观细节问题
- 修复: 底栏使用填充样式的图标

## 0.8.1

- 修复: 录制与录制格式选项在“所有参数”页重叠显示
- 修复: 编码器、显示 ID、相机与启动应用等动态选项的弹窗动画异常, 且加载完成后不自动调整尺寸

## 0.8.0

- 重构: 更新 miuix 引入 OS4 玻璃组件
- 新增: 全屏时屏蔽左右两侧边缘手势
  - 参考: [tiann/iDroid](https://github.com/tiann/iDroid)
- 修复: ADB 密钥名白名单过滤输入字符
- 修复: 引入手柄输入后导致本机输入法失效
- 修复: 自动全屏偶发先横屏、画面卡住或全黑等竞态问题 (#148)
- 修复: 暴露 `--capture_orientation` 选项 (#149)
- 修复: 全屏兼容模式下横滑误退出全屏 (#138)
- 修复: 终端自由复制弹窗内的复制提示被遮挡 (#139)
- 修复: ColorOS 17 进入画中画后立即退出或进程被杀 (#141)
- 修复: ColorOS 17 画中画窗口残留虚拟按键和悬浮球 (#142)
- 新增: 所有参数页现在可以使用关键字搜索
- 重构: 整理开发用文档

## 0.7.3

- 修复: 非 16 对齐的分辨率 (如 1080x2376) 被误判为解码器不支持, 导致错误提示或反复降级重启
  - `VideoCapabilities.isSizeSupported` 会校验宽高对齐, 不再作为硬门槛, 只作提示
  - 自动降级仅在探测到严格更小的 `max_size` 时执行, 每次连接最多 3 次, 不再改写用户保存的 `max_size`
  - 区分 "能力表判定不支持" 与 "解码器初始化失败" 两种提示
  - 修复自动恢复路径重复进入生命周期互斥锁导致的死锁

## 0.7.2

- 修复: 启用录制后启动崩溃 (#130, #131)
- 修复: `--crop` 的 `x` / `y` 为 0 时被当作无效, 导致裁剪不生效且设置不保存 (#132)
- 修复: 离开所有参数页时, `crop` / `new-display` / `camera` / `codec options` / `start-app` 等文本输入未统一保存
- 依赖: Android Gradle Plugin `9.5.0`, Gradle `9.8.2`, datastore `1.3.0`, conscrypt `2.8.0`, kotlinx-serialization `1.12.0`
- 依赖: miuix submodule 更新至 `23b469ee` (配合 AGP `9.5.0`)

## 0.7.1

- 修复: 为低版本安卓隐藏更多的模糊设置项 (#126)
- 修复: 移除 usb intent-filter (#129)
- 修复: USB 设备列表与快捷设备列表之间缺少条目间隔

## 0.7.0

- 依赖: scrcpy-server 升级至 `v5.0`
- 依赖: Android NDK, prefab-libcxx 升级至 `30.0.16248370`

## 0.6.8

- 修复: 无法保存设备的多个地址 (#122)

## 0.6.7

- 修复: 横屏 (左右两侧停靠) 时虚拟按键挤在停靠栏一端, 贴屏幕圆角的按钮整个看不见 (#119)
  - 停靠栏重构后纵向按钮沿用了横向的 `高度 = 停靠栏厚度`, 未占满各自的等分槽位
- 修复: 打开 `通过UHID虚拟手柄转发手柄输入` 后, 安卓 15 及以前全屏返回键无响应 (#118)
  - `isGameController` 用 `sources and SOURCE_GAMEPAD != 0` 判断能力, 而 `SOURCE_*` 共用类别低位, 键盘 / 方向键类设备 (含系统注入返回键的 `Virtual` 设备 -1) 也被判成手柄并吞掉按键, 改为按能力位整体比较
  - 手柄的返回键 (Generic.kl 系手柄在 Android 层就是 `KEYCODE_BACK`) 补上 HID `BTN_SELECT` 位, 之前它未映射被静默丢弃

## 0.6.6

- 修复: 切换低延迟音频 / 自定义 server 等设置后无法进入全屏 (#117)
  - `Scrcpy` 与连接服务上移到 `AppRuntime` 进程级复用, 配置变化只回写 `Scrcpy.sessionConfig`, 不再重建实例

## 0.6.5

- 修复: 应用内语言在全屏页 (虚拟按键 / 悬浮球菜单 / 密码列表) 未生效
- 重构: 多语言逻辑收拢到 `AppLocale` + `LocalizedActivity`, 所有 Activity 继承 `LocalizedActivity`
  - Android 13+ 接入系统 `按应用设定语言`, 低于 13 仍由 base context 包装生效
  - 新增 `preBuild` 校验: Activity 未继承 `LocalizedActivity` 时构建失败
  - `MainActivity` 声明 `locale|layoutDirection` 的 `configChanges`, 切语言就地生效不重建 Activity (避免丢掉正在投屏的 Scrcpy 会话)

## 0.6.4

- 新增: 虚拟按键增加 `退出全屏`
  - 重构了虚拟按键的实现架构
- 新增: 虚拟按键的 `填充锁屏密码` 改为级联菜单, 展开后直接选择要填充的密码

## 0.6.3

- 修复: 自动重连已配对设备时未正确更新端口

## 0.6.2

- 新增: 二维码连接设备

## 0.6.1

- 重构: 外观与导航
  - 导航从 `androidx navigation3` 迁移到 `miuix-nav`, 新增 `CrossActivityTransition` 提供 AOSP 过渡效果
  - 新增主题设置页 `ThemeSettingsScreen`, 收拢 Monet/模糊/悬浮底栏/液态玻璃, 新增导航区 (过渡风格 + 横滑返回) 与圆角矩形开关
  - 悬浮底栏从 `com.kyant.backdrop` 迁移到 `miuix-blur`, 液态玻璃实现照搬 miuix example
- 改进: 模糊从布尔开关改为三态 (无/高斯/渐进)
- 改进: 状态栏图标色跟随应用生效主题 (`ApplySystemBarsAppearance`)
- 修复: 关于页/锁屏密码页顶栏模糊
- 修复: 带 `bottomContent` 的页面禁用渐进模糊, 回退高斯或无模糊
- 依赖: 移除 `androidx.navigation3-runtime` / `miuix-navigation3-ui`, 新增 `miuix-nav` / `miuix-squircle`
- 依赖: Kotlin `2.4.10` -> `2.4.20`, JVM target `17` -> `21`

## 0.6.0

- 新增: 有线 ADB
  - [pr#85](https://github.com/Miuzarte/ScrcpyForAndroid/pull/85)

## 0.5.6

- 新增: 手柄支持
  - 震动回传的复杂度过高, 不做

## 0.5.5

- 修复: 在安卓 17 下请求 `ACCESS_LOCAL_NETWORK` 权限以连接局域网设备
  - [pr#99](https://github.com/Miuzarte/ScrcpyForAndroid/pull/99)
- 改进: `AppRuntime` 包装多语言 `Context`
  - [pr#86](https://github.com/Miuzarte/ScrcpyForAndroid/pull/86)

## 0.5.4

- 修复: 在安卓 10 使用了不允许的认证方式组合
  - [pr#81](https://github.com/Miuzarte/ScrcpyForAndroid/pull/81)
- 修复: 在安卓 13 以下禁用悬浮底栏
  - 悬浮底栏使用 `InteractiveHighlight` (miuix/animation), 其内部无条件构造 API 33+ 引入的 `android.graphics.RuntimeShader`
  - [pr#82](https://github.com/Miuzarte/ScrcpyForAndroid/pull/82)

## 0.5.3

- 依赖: 更新 submodule/miuix
- 修复: 锁屏密码填充界面不跟随应用语言设置
  - [pr#79](https://github.com/Miuzarte/ScrcpyForAndroid/pull/79)
- 修复: 文件管理跳转路径/创建文件夹输入框光标错乱
  - [pr#80](https://github.com/Miuzarte/ScrcpyForAndroid/pull/80)

## 0.5.2

- 修复: 特定设备上需要特地准备 Looper
  - [issues#63](https://github.com/Miuzarte/ScrcpyForAndroid/issues/63)
- 修复: 本机输入法无法向被控端输入纯空格字符串

## 0.5.1

- 修复: 去除配对时的安卓 11 限制
  - 4个月前为什么会写出这种代码💩

## 0.5.0

- 依赖: scrcpy 升级至 `v4.1`
- 新增: vp8/vp9 解码

## 0.4.5

- 重构: 改了好多不知道怎么写, 总之修复了一些已知问题

## 0.4.4

- 修复: 画中画初始化空指针

## 0.4.3

- 改进: 对控制通道增加流控选项
- 新增: 预发行版更新检测
- 改进: 文件页的路径改用新实现的面包屑

## 0.4.2

- 改进: 单 IP 的设备连接时跳过探测
- 改进: 简单配置卡上方增加配置切换
- 改进: 启用“使预览卡显示在配置卡上方”时禁用 PreviewCard 的 bring into view

## 0.4.1

- 依赖: 同步 submodule/miuix
- 改进: 补全 haptic feedback
- 新增: 设备支持多个 IP, 自动选择延迟最低的路径
- 新增: 允许让预览卡显示在配置卡上方

## 0.4.0

- 依赖: scrcpy 升级至 v4.0

## 0.3.4

- 修复: 终端输入未正确串行化

## 0.3.3

- 新增: 语言选择
- 改进: zh-rCN 重命名至 zh 实现繁中回退简中
- 依赖: miuix 同步至最新提交

## 0.3.2

- 修复: 部分设备 (ColorOS) 在拉起输入法后, 返回事件会经由输入法最终被发往受控机

## 0.3.1

- 修复: NsdManager 在低安卓版本下因缺少方法导致崩溃

## 0.3.0

- 重构: 引入 ViewModel
- 重构: 部分自行实现的组件迁移至 miuix
  - 引入子模块以在本地编译 miuix 的最新提交
- 新增: 所有参数页中的五个列表展开即触发懒加载
- 新增: 多语言支持
- 修复: IPv6 输入
- 新增: 域名解析
- 新增: 手动导入 ADB 密钥对
- 修复: snackbar 跨 activity

## 0.2.9

- 修复: RSA 公钥优先使用已储存的值

## 0.2.8

- 新增: 设置 -> 全屏 -> 全屏兼容模式

## 0.2.7

- 新增: 设置 -> 杂项 -> 隐藏设备页日志框
- 新增: 应用列表按拼音排序

## 0.2.6

- 新增: 设置 -> 全屏 -> 全屏时返回键发送到远程
  - 全屏下将系统返回手势映射为发送返回按键

## 0.2.5

- 修复: 预览销毁再重组会导致画面冻结
- 新增: 横屏布局
- 修复: 虚拟按钮 Popup 弹出时被 dock 栏阻挡

## 0.2.4

- 改进: 再次修改图标至 monochrome 主题色填充以避免与上游项目混淆

## 0.2.3

- 改进: 莫奈颜色更多配置项
- 改进: 终端按钮触感反馈
- 修复: 终端垂直滚动被水平滚动打断
- 改进: 应用名更改至 `Scrcpy for Android` 以避免与上游项目混淆

## 0.2.2

- 改进: 设备页连接设备后选项卡显示当前配置名
- 修复: 正确实现 `--disable-screensaver`, `FLAG_KEEP_SCREEN_ON` 而非 `PARTIAL_WAKE_LOCK`
- 新增: `--record`, `--record-format`
- 重构: adb / scrcpy 连接断开逻辑、状态管理
- 修复: 更新不再会重置自定义增加的 Scrcpy 参数配置档
- 新增: `--new-display` 快捷填入本机数值

## 0.2.1

- 改进: 全屏虚拟按钮更多调整选项
- 改进: 全屏悬浮球更多调整选项
- 改进: 终端使用 Termux 套件
- 新增: `--no-mouse-hover`, `--kill-adb-on-close`
- 移除: 旧版本配置迁移逻辑
- 依赖: AGP `9.1.1` -> `9.2.0`, Gradle `9.4.0` -> `9.4.1`

## 0.2.0

- 新增: 流式终端界面（支持在应用内直接操作终端）
- 新增: 文件管理界面
- 新增: 原生应用设置页跳转, 引导调整后台电池策略
- 改进: Dock 导航交互与可用性

## 0.1.9

- 新增: 串流时自动拉起输入法
- 新增: 剪贴板同步

## 0.1.8

- 新增: 支持 `--new-display` 与 `--start-app`
- 修复: 串流时“最近任务”不可用的问题
- 维护: 依赖升级

## 0.1.7

- 新增: Kotlin 侧低延迟音频路径
- 改进: 音频相关实现结构与设置项联动

## 0.1.6

- 修复: 输入法双重 padding 导致的布局问题
- 重构: UI 焕新（TopAppBar 与 Dock 视觉重做, 交互与页面样式统一）

## 0.1.5

- 新增: 生物识别认证与锁屏密码自动填充
- 修复: 快速连接卡片输入缓冲与设备 IP/端口修改体验

## 0.1.4

- 新增: 连接后可选执行 `--list-app`

## 0.1.3

- 新增: 最近任务快捷入口
- 修复: `START_APP_CUSTOM` 配置未保存的问题

## 0.1.2

- 新增: 多套 scrcpy 参数配置档（profiles）
- 改进: 多配置档管理体验

## 0.1.1

- 新增: 签名发布能力
- 新增: 画中画（PiP）
- 新增: 全屏悬浮“快速球”
- 新增: ADB 连接后自动启动 scrcpy
- 新增: 连接状态跟随与自动全屏
- 新增: PreviewCard 自动聚焦
- 新增: 电源 Wake Lock 管理
- 新增: 关于页面与动态模糊效果
- 新增: 基于 GitHub API 的版本检查
- 改进: 补充更多 scrcpy 选项
- 重构: 导航与触感反馈迁移到 CompositionLocal
- 重构: PiP 相关优化
- 修复: 视频显示由 TextureView 切换为 SurfaceView 以提升稳定性
- 维护: 升级 `miuix` 到 0.9.0

## 0.0.6

- 修复: 视频方向处理
- 重构: 设置系统迁移到 DataStore（含历史数据迁移）
- 重构: 状态管理改为 Parcelable Bundle 方案
- 重构: Snackbar 与设置基类实现优化
- 重构: 补充更多 scrcpy 参数并清理无用类/常量

## 0.0.5

- 新增/增强: 设置页与虚拟按键管理能力
- 修复: 应用版本信息异常
- 修复: 双击返回退出行为问题
- 文档: 注释与 README 更新

## 0.0.4

- 重构: 触控实现重写
- 新增: 串流过程中自动横竖屏切换
- 改进: 全屏控制页手势行为调整（关闭预测性返回）

## 0.0.3

- 新增: ADB 配对
- 新增: mDNS 设备发现

## 0.0.2

- 新增: 全屏虚拟按键外观控制
- 新增: 构建 ABI 矩阵控制
- 重构: 代码组织与项目文档结构
- 新增: 发布说明模板

## 0.0.1

- 首个可用版本发布
- 构建: 工作流支持收集全部 APK 产物
- 构建: Gradle 升级到 9.4.0
