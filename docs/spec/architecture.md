# 架构与数据流

ScrcpyForAndroid 是 Android 端的 scrcpy 客户端, 通过 ADB 连接设备并提供投屏、控制、文件管理、终端和锁屏密码填充等功能。界面使用 Jetpack Compose 与 Miuix, native 层负责 ADB 传输、解码和渲染。

## 模块职责

| 目录 | 职责 |
| --- | --- |
| `pages/` | 页面、导航目标与页面状态 |
| `ui/` | 主题、App 外观偏好、系统栏和自适应顶栏 |
| `storage/` | `AppSettings`、`ScrcpyOptions`、`ScrcpyProfiles` 等持久化数据 |
| `scrcpy/` | scrcpy 会话封装、客户端参数、服务端参数和输入事件 |
| `nativecore/` | ADB 连接、USB tunnel、解码与视频渲染 |
| `services/` | 连接控制、输入、文件管理、录制和应用级运行时状态 |
| `scaffolds/` | 项目共享的列表、文本框、滑块和 Spinner 容器 |
| `miuix/` | 建立在 Miuix 之上的项目级包装组件 |
| `widgets/` | 虚拟按键、状态卡、终端视图等组合控件 |
| `password/`, `models/`, `util/`, `constants/` | 领域模型与共享工具 |
| `pages/effect/` | 页面背景效果 |

## 启动与导航

- 入口链路是 `MainActivity` -> `MainScreen` -> Miuix 的 `NavDisplay`
- `MainScreen` 用 `rememberNavBackStack` 持有 `RootScreen` 栈; 每个 `RootScreen` 都是可序列化的 `NavKey`
- 每个具体 `RootScreen` 子类型都要在 `NavDisplay` 注册对应的 `entry`, 匹配依据是运行时具体类型
- 主页面用 `HorizontalPager` 承载设备、终端、文件、设置四个 tab, 底部是 `NavigationBar` 或 `GlassNavigationBar`
- 页面过渡使用 `MiuixDefault` 或移植的 `CrossActivityTransition`
- `StreamActivity` 承载独立全屏播放和画中画, 与主界面导航栈分开

## 多语言

- `AppLocale` 是唯一语言入口; API 33 及以上使用系统 per-app language 的 `LocaleManager` 和 `res/xml/locales_config.xml`, API 26 到 32 自行包装 base context
- Activity 统一继承 `LocalizedActivity`
- 非 Activity 的 UI 文本通过 `AppLocale.localizedContext(...)` 解析, 例如 `AppRuntime.stringResource`
- 当前语言不写入 `AppSettings.Bundle`; `AppLocale` 通过 `locale_cache` SharedPreferences 保存, 并在 API 33 及以上镜像为回退值
- `MainActivity` 在 `configChanges` 中声明 `locale|layoutDirection`, 语言切换就地重组 Compose, 不重建 Activity, 因而不会破坏已经建立的会话
- 新语言需要同时加入 `values-<tag>/`、`res/xml/locales_config.xml` 和 `AppLocale.SUPPORTED_TAGS`; `verifyAppLocaleWiring` 在 `preBuild` 校验一致性
- 新增 UI 字符串必须同时加入 `res/values/strings.xml` 和 `res/values-zh/strings.xml`

## 设置数据流

- `AppSettings` 基于 Preferences DataStore, 对外暴露 `bundleState: StateFlow<Bundle>`
- 页面一般先 collect `bundleState`, 再保存到自身的 `rememberSaveable` 本地状态; 修改后延迟保存, 并在离开页面时用 `DisposableEffect` 收尾
- `AppSettings.Bundle` 是完整快照并实现 `Parcelable`; 主题相关字段包括 `themeBaseIndex`, `monet*`, `blur`, `topAppBarStyle`, `squircle`, `navTransitionStyle`, `swipeBack`, `floatingBottomBar`
- scrcpy 客户端参数由 `ScrcpyOptions.Bundle` 保存; 全局配置与自定义配置分别位于 `ScrcpyOptions` 和 `ScrcpyProfiles` 的 DataStore, 自定义配置按 profile 保存 bundle

界面和主题约定见 [ui.md](ui.md), 会话与传输约束见 [scrcpy.md](scrcpy.md)。
