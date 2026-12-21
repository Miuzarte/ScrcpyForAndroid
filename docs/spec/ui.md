# 界面与主题

适用于 Compose 页面、Miuix 包装组件、顶栏、滚动和弹层。

## 主题与外观

- `AppSettings.ThemeModes` 控制 System, Light, Dark, 并结合 Monet 的 key color、palette style 和 color spec
- `asBundle.createThemeController()` 生成 Miuix 的 `ThemeController`
- `topAppBarStyle` 选择 Original 的 `TopAppBar` / `SmallTopAppBar` 或 Glass 的 `GlassTopAppBar`, 默认是 Glass
- `blur` 是布尔偏好, 持久化为整数键 `blur_mode`; `0` 表示关闭, 非零读取为 `true`
- `MainScreen` 和 `ThemeSettingsScreen` 从 `bundleState` 提供 `LocalEnableBlur` 与 `LocalTopAppBarStyle`; `BlurredBar` 提供 `LocalTopAppBarBackdrop`, 页面通过 `CompositionLocalProvider(LocalPageBackdrop provides blurBackdrop)` 提供页面 backdrop
- `rememberBlurBackdrop` 在关闭模糊或设备不支持 runtime shader 时返回 `null`; Glass 组件用不透明回退色, 不能按 SDK 版本另写非 Glass 分支
- 底部悬浮栏使用 `GlassNavigationBar`; 普通底栏使用 `NavigationBar`
- `ApplySystemBarsAppearance(window)` 根据当前主题设置系统栏图标颜色; `MainActivity` 调用 `enableEdgeToEdge()` 后由 `MainScreen` 应用, `LockscreenPasswordActivity` 直接调用, `StreamActivity` 不使用 edge-to-edge, 全屏控制页自行用 `WindowInsetsControllerCompat` 控制系统栏

## 顶栏与滚动

- `AdaptiveTopAppBar` 根据 `LocalTopAppBarStyle` 选择 Original 或 Glass; compact 的 Glass 顶栏传 `stroke = null`
- `AdaptiveTopAppBar` 的 actions 统一用 `Row` 和 8dp 间距排列
- Glass 顶栏的 `isContentScrolled` 取 `scrollBehavior.state.contentOffset < -1f || overscrollOffset < -1f`; 没有 `ScrollBehavior` 时始终为 `false`
- `rememberContentScrolled` 封装上述 Glass 顶栏的滚动判定, 顶栏内的 `AdaptiveTabRow` 用同一个结果设置 `surfaceAlpha` (顶部为 `0f`, 滚动后为 `1f`), 玻璃标签表面随内容滚入顶栏淡入
- 项目共享 `LazyColumn` 把 `.overScrollVertical(...)` 的偏移写入 `scrollBehavior.state.overscrollOffset`, 并接入 `nestedScrollConnection`; 需要滚动驱动 Glass 状态的页面, 顶栏和列表必须共用同一个 `ScrollBehavior`
- `LazyColumn` 在回到首项顶部时清除残留的 `contentOffset`, 避免可折叠顶栏在 fling 后保持负偏移
- `GlassIconDropdownMenu` 只在真正顶栏按钮的图标上应用 `glassPopupAnchorContent(anchor)`; popup 的 `anchorContent` 图标保持普通 `Icon(Modifier.size(28.dp))`

## Miuix 组件约束

- UI 只使用 Miuix, 不引入 `androidx.compose.material*` 或 `com.google.android.material`; 图标使用 `miuix-icons-symbol` 的 `MiuixIcons.Symbol.*.toImageVector()`
- 不修改 `submodule/miuix`; 需要扩展行为时在 `app/` 下建立项目包装
- `GlassIconButton` 只用于顶栏操作和 BottomSheet 头部操作; `ReorderableList` 的拖动手柄和行内按钮使用普通 `IconButton`
- 项目内 `GlassBottomSheet` 统一开启 `progressiveBlur = true`, 内容按顶部 `innerPadding` 留白; 可滚动内容把 `innerPadding` 作为滚动内容的内边距 (`LazyColumn(contentPadding = innerPadding)` 或 `verticalScroll` 之后的 `.padding(innerPadding)`), 让内容从标题栏下方经过并触发渐进模糊
- `GlassBottomSheet` 的 `startAction` / `endAction` 使用 `GlassIconButton` 或 `AppGlassIconButton`, 由 `progressiveBlur` 提供的 header context 在未滚动时显示无底图标, 滚动后切换为玻璃圆钮
- `GlassBottomSheet` 内的列表卡片使用 `GlassCard`; `ReorderableList` 在抽屉内传 `glass = true`, 普通页面保持 `Card`
- `GlassDialog` 或 `GlassBottomSheet` 内的输入框用 `GlassTextField`, 操作按钮用 `GlassDialogButton`
- 下拉选项统一用 Miuix 的 `DropdownEntry` / `DropdownItem` 构造
- Glass 浮层必须显式接收 `backdrop: Backdrop?`; 调用方通常传 `LocalPageBackdrop.current`, `null` 使用不透明回退
- 模糊采样时 `layerBackdrop(blurBackdrop)` 只放在内容 `Box` 上, 不放在顶栏的 `modifier` 上
- 共享 `LazyColumn` 已应用 `.imePadding().consumeWindowInsets(WindowInsets.ime)`; 页面 `Scaffold` 不重复加 IME padding
- `GlassDialog` 与 `GlassBottomSheet` 保持 `defaultWindowInsetsPadding = true`, 由宿主处理 IME 与系统栏 inset; `AdaptiveTopAppBar` 默认同样处理; `GlassNavigationBar` 在 `MainScreen` 中手动定位, 因此传 `false`

数据流和导航结构见 [architecture.md](architecture.md)。
