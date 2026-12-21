# 构建与工具链

## 命令

| 动作 | 命令 |
| --- | --- |
| 快速编译 | `.\gradlew.bat :app:compileDebugKotlin -PabiList=arm64-v8a` |
| 单元测试 | `.\gradlew.bat :app:testDebugUnitTest -PabiList=arm64-v8a` |
| 构建 arm64 Debug APK | `.\gradlew.bat :app:assembleDebug -PabiList=arm64-v8a` |
| 构建单 ABI Release APK | `.\gradlew.bat :app:assembleRelease -PabiList=arm64-v8a` |
| 构建全部默认 ABI | `.\gradlew.bat :app:assembleRelease` |
| 格式化 | `.\gradlew.bat spotlessApply` |
| 格式检查 | `.\gradlew.bat spotlessCheck` |

日常开发优先用 `-PabiList=arm64-v8a`, 单 ABI 输出在 `app/build/outputs/apk/<buildType>/app-arm64-v8a-<buildType>.apk`。

## 版本与 NDK

- 工具链版本以 `gradle/libs.versions.toml` 为唯一来源
- `settings.gradle.kts` 通过 `includeBuild("submodule/miuix")` 引入 Miuix 源码; AGP 与 Kotlin 版本必须和该子模块兼容, JVM target 为 21
- AGP 与子模块版本不一致时可能出现 `Using multiple versions of the Android Gradle plugin`; Kotlin 与 JVM target 不一致时可能无法内联 21 字节码
- `ndkVersion` 必须取 `gradle/libs.versions.toml` 中 `libcxx` 对应的 NDK; prefab 随附的 `libcxx.a` 与 NDK 严格绑定, 不能单独固定或升级 NDK
- NDK 版本不匹配时链接失败可能表现为 `libcxx.a(algorithm.cpp.o): Invalid record`
- native 源码由 `app/src/main/jni/CMakeLists.txt` 管理

## ABI 与输出

- 未传 `abiList` 时默认包含 `armeabi-v7a`, `arm64-v8a`, `x86`, `x86_64`
- 只传一个 ABI 时生成单 ABI APK; 传多个 ABI 时启用 ABI split 并额外生成 universal APK
- 发布产物和 universal 的逻辑在 `app/build.gradle.kts` 的 `splits.abi` 与输出命名配置中
- 签名从 `.env` 或同名环境变量读取 `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS` 和 `RELEASE_KEY_PASSWORD`; 未提供时 release 签名配置为空

## 格式化与提交前检查

- 根 `build.gradle.kts` 配置 Spotless 8.12.0 + ktfmt 0.64, 使用 Kotlinlang 风格、4 空格缩进和默认的 100 列最大宽度
- 只格式化 `io.github.miuzarte` 下的 main/test/androidTest Kotlin 文件和根目录、`app` 的 Gradle Kotlin 脚本; 不处理 `submodule/miuix`、`com.termux` 和生成目录
- `.githooks/pre-commit` 在暂存区包含 `.kt` 或 `.gradle.kts` 时只检查这些已暂存文件; 检查失败会阻止提交
- hook 通过环境变量 `SPOTLESS_STAGED_KT` 和 `SPOTLESS_STAGED_KTS` 限定 Spotless target; 手动运行 `spotlessCheck` 时仍检查全部目标文件
- 新克隆仓库后执行一次 `git config core.hooksPath .githooks` 启用 hook

测试约定见 [testing.md](testing.md), scrcpy 服务端约束见 [scrcpy.md](scrcpy.md)。
