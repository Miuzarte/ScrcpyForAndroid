# 测试与验证

## 自动化测试

- JVM 单元测试放在 `app/src/test/java` 与生产代码对应的包下, 框架为 JUnit 4
- native 相关的纯 JVM 测试应避免依赖真实设备、网络或 Android framework
- 全量测试命令: `.\gradlew.bat :app:testDebugUnitTest -PabiList=arm64-v8a --console=plain`
- 修改 Kotlin 后至少运行 `.\gradlew.bat :app:compileDebugKotlin -PabiList=arm64-v8a`
- 构建和格式化命令见 [build.md](build.md)

## 格式检查

- 提交前由 `.githooks/pre-commit` 运行 `spotlessCheck` 检查暂存的 Kotlin 与 Gradle Kotlin 脚本
- 如果检查失败, 先运行 `spotlessApply`, 检查 diff 并重新暂存; 不要用 `--no-verify` 绕过
- 只改了文档或未暂存 Kotlin 文件时, hook 不运行

## 真机验证

- 涉及状态栏、导航、页面过渡或模糊效果的改动需要在真实设备验证
- 涉及会话生命周期、输入法、虚拟按键或画中画时, 要同时检查正常路径和退出、重建、切后台再回来等路径
- 多设备行为不一致时记录系统版本与复现步骤, 不要把单个设备的结论当成通用保证
- 提交前保持工作区只包含本次变更; 本地 adb 地址、设备名等环境信息不写入仓库文档
