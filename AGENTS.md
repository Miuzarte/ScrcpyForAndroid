# ScrcpyForAndroid

An Android scrcpy client (`io.github.miuzarte.scrcpyforandroid`) with mirroring, input control, virtual buttons, file manager, terminal, and password autofill. The UI is Jetpack Compose + Miuix; native code handles ADB transport, decoding, and rendering.

## Quick Start

- For significant features or refactors, sketch a plan and keep it updated as scope changes.
- Read the matching spec before changing an area; the index below maps areas to documents.
- After changing Kotlin, run `compileDebugKotlin` and do not skip failures.
- New UI strings must be added to both `res/values/strings.xml` and `res/values-zh/strings.xml`.
- Run `.\gradlew.bat spotlessCheck` before committing. The pre-commit hook runs it for staged Kotlin files.
- Changes touching status bar, navigation, transitions, blur, or device lifecycle need real-device verification.

## Key Commands

| Action | Command |
| --- | --- |
| Fast compile check | `.\gradlew.bat :app:compileDebugKotlin -PabiList=arm64-v8a` |
| Unit tests | `.\gradlew.bat :app:testDebugUnitTest -PabiList=arm64-v8a` |
| Format Kotlin | `.\gradlew.bat spotlessApply` |
| Build arm64 release | `.\gradlew.bat :app:assembleRelease -PabiList=arm64-v8a` |
| Build all default ABIs | `.\gradlew.bat :app:assembleRelease` |

The arm64 release APK is written to `app/build/outputs/apk/release/app-arm64-v8a-release.apk`. Use `-PabiList=arm64-v8a` for daily work; omit it for the default ABI set.

## Documentation Index

| Area | Read first |
| --- | --- |
| Modules, startup, navigation, locale, settings flow | [docs/spec/architecture.md](docs/spec/architecture.md) |
| Theme, adaptive top bar, scrolling, Miuix wrappers, overlays, insets | [docs/spec/ui.md](docs/spec/ui.md) |
| ADB transport, native rendering, session ownership, server version | [docs/spec/scrcpy.md](docs/spec/scrcpy.md) |
| Toolchain, NDK, ABI, signing, assets, formatting hook | [docs/spec/build.md](docs/spec/build.md) |
| JVM tests, format gate, real-device checks | [docs/spec/testing.md](docs/spec/testing.md) |
| Feature design notes | `docs/schemes/` |

## Repository Boundaries

- Application code lives under `app/`; do not edit `submodule/miuix`. Put project-level extensions in `app/src/main/java/io/github/miuzarte/scrcpyforandroid/miuix/`.
- UI uses Miuix only. Do not add `androidx.compose.material*` or `com.google.android.material` components, icons, or dependencies.
- Icons use `miuix-icons-symbol` via `MiuixIcons.Symbol.*.toImageVector()`.
- Use the project wrapper `GlassGroupedDropdownPreference` for grouped dropdowns; Miuix `GlassDropdownPreference` accepts only flat items.
- Do not commit local adb addresses, device names, signing secrets, or machine-specific paths.

## Architecture Safety

- `Scrcpy` and `DeviceConnectionServices` belong to `AppRuntime`; never rebuild them from composition. Runtime configuration goes through `Scrcpy.sessionConfig`, not a new session instance.
- Advanced decoder/encoder/renderer choices follow the existing abstractions; keep fullscreen and preview video surfaces separated by role.
- Client and server protocol versions must match. Change `Scrcpy.DEFAULT_SERVER_VERSION` only together with the downloaded server asset and its SHA256.
- The build is a composite including `submodule/miuix`. Do not independently pin NDK or inconsistent AGP/Kotlin versions; follow `gradle/libs.versions.toml` and `docs/spec/build.md`.
- Glass overlays take an explicit `backdrop`; keep `layerBackdrop` on content, not on the top-bar modifier.
- Shared `LazyColumn` already handles IME padding and insets; do not add duplicate padding in page `Scaffold`s.

## Code Style

- Comments may be Chinese or English. Keep a space between CJK and Latin letters or digits.
- Never use full-width CJK punctuation in code comments; use half-width `, . ( ) /` etc.
- Only English comments end with a period; Chinese comments omit the final period.
- Prefer many focused edits over rewriting whole files. Preserve unrelated changes in a dirty worktree.
- Do not use semicolons to merge statements that belong on separate lines.
- Import symbols instead of spelling long fully qualified names in code or comments.
- Comments describe the current state and explain why. Do not put history, commit messages, or author notes in comments.
- Error messages state what is wrong and what is missing.
- Use only `[TODO]` and `[FIXME]` markers, each followed by one actionable clause.
- Exported symbols have documentation comments; document units and valid ranges for fields.
- Use backticks for symbols, commands, and paths in comments. No bold, italics, headings, or bullet markers inside code comments.
- Do not add compatibility branches or data migrations unless explicitly requested.
- Formatting is enforced by Spotless with ktfmt 0.64 in Kotlinlang style. Do not bypass the hook with `--no-verify`.
