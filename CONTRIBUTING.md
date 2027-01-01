# 参与贡献（CONTRIBUTING）

欢迎通过 [Issue](https://github.com/sslongxx/AAA-Naiwa-Manager/issues) 反馈问题、提出建议，也欢迎提交 Pull Request。English version: [see below](#contributing-english).

## 1. 反馈问题与建议

提 Issue 时带上这些信息会好定位很多：

- **应用版本与变体**：比如「奶蛙版 0.24.0 / LX 管理器 0.24.0」（「关于」页能看到），以及是从 GitHub Release 装的还是自己编译的。
- **设备与系统**：手机型号、Android 版本，一般再带一句 CPU 架构（多数是 arm64）。
- **复现步骤**：按「打开… → 长按… → 点…」写清楚，说明实际发生了什么、你期望的是什么。如果是搜索、压缩或网络位置的问题，附上查询词、压缩包格式（如 RAR5 / zip AES / 7z 分卷）或协议（SFTP / WebDAV / FTP）会很有帮助。
- **权限与位置**：问题出在内部存储、SD 卡、SAF 授权目录还是网络位置？有没有给「所有文件访问」权限？
- 截图或录屏可以直接拖进 Issue；请先遮住文件名、服务器地址或密码。

如果改动比较大，或者是一次重构，建议先开 Issue 聊一下方向和取舍，再动手写。

## 2. Pull Request 流程

1. Fork 仓库，从最新的 `main` 拉一个功能分支，分支名建议用 `feat/简短说明` 或 `fix/简短说明`。
2. 尽量让**一个 PR 只做一件事**：一个 bug 修复、一个小功能或一次文档整理。改动越小越容易审阅，也越容易合并。
3. 提交前按下一节的清单在本地自检；CI（`.github/workflows/ci.yml`）会在 PR 上自动跑 Kotlin 双变体单测和 Rust 测试。
4. PR 描述里写清楚：
   - 解决了什么问题（有对应 Issue 请写 `Fixes #编号`）；
   - 主要改了哪些文件、思路是什么；
   - 你本地跑过哪些测试（命令 + 结果），是否在真机上验证过；
   - 是否涉及用户可见行为变化（涉及的话，指南和 CHANGELOG 是否已同步更新）。

提交信息（commit message）用简洁的中文或英文说明做了什么即可，例如 `0.22.x：修复...` 或 `fix(search): ...`。请不要在 PR 里混入无关的大范围格式化改动或编译产物。

## 3. 提交前自检清单

在与仓库根目录同级的路径下执行：

```bash
# 1. Kotlin 双变体单元测试（与 CI 一致）
./gradlew :app:testNaiwaDebugUnitTest :app:testStandardDebugUnitTest --no-daemon

# 2. Rust 桥接层测试（与 CI 一致；宿主机直接跑）
cd rust && cargo test && cd ..

# 3. 如果改了用户可见界面或构建配置，再跑一遍 Release 构建
./gradlew :app:assembleNaiwaRelease :app:assembleStandardRelease
```

逐项确认：

- [ ] **双变体都测了**：功能代码在 `app/src/main` 里共享，但仍要保证奶蛙与标准两个 flavor 都能编译、单测通过。
- [ ] **新增逻辑有测试**：纯逻辑改动优先补 JVM 单测；改 Rust 桥接逻辑要补 `#[test]`，若涉及全局单例（索引、缓存）记得加串行锁（详见 `docs/DEVELOPMENT.md` 5.1）。
- [ ] **改了 Rust 要重编 `.so` 并提交**：仓库直接跟踪预编译的 `app/src/main/jniLibs/{arm64-v8a,x86_64}/libarke_android.so`，让只装 Android Studio 的开发者不用装 Rust 也能构建。修改 Rust 代码后运行 `./scripts/build-rust.sh` 重新生成两个 ABI 的库并一起提交。
- [ ] **中英文文案同步**：新增或修改界面上的中文文案时，用 `tr()` 或 `trF()` 包裹，并在 `UiText.kt` 的 `EN` 表补上英文（自检脚本见 `docs/DEVELOPMENT.md` 第 6 节）。带数字/文件名的动态句子用 `trF` 占位模板，不要用字符串拼接。
- [ ] **用户文档同步**：改了用户可见的功能、入口或已知限制，同步更新 `docs/USER_GUIDE.md` 与 `docs/USER_GUIDE.en.md`，再把这两个文件原样复制到 `app/src/main/assets/guide/guide_zh.md` 与 `guide_en.md`（用 `diff` 确认一致）。
- [ ] **CHANGELOG**：在 `CHANGELOG.md` 对应版本下记一条；还没发版的内容先归到新版本里。

## 4. 代码约定

- **目录分层**：界面 Composable 放在 `app/src/main/java/com/lx/manager/ui/`，纯业务与存储逻辑放在 `core/`，JNI 调用统一封装在 `nativebridge/ArkeNative.kt`，Rust 导出放在 `rust/arke-android-bridge/`。不要在 Composable 里直接写耗时文件 IO。
- **多来源存储走 `StorageNode`**：写文件操作时用 `StorageNode` / `NodeIo` 接口，本地、SAF、网络位置才能共用一套逻辑；不要假定来源一定是 `java.io.File`。
- **长任务进任务中心**：复制、移动、删除、压缩、解压这些耗时操作通过 `TaskManager` / `TaskOperations` 提交，这样才有进度通知、可取消、切后台还能继续。不要在界面组合期间或主线程上直接跑。
- **i18n 在使用处翻译**：枚举的 `label` / `description`、顶层常量列表里保留中文原文，用到的时候再调 `tr()`。别在枚举定义或顶层 `val` 初始化时调 `tr()`，那样会把首次加载时的语言固定下来。
- **安全与隐私**：日志里不要出现密码、私钥或服务器凭据；压缩包密码只留内存；不要加没说明的联网请求、统计 SDK 或广告。联网相关的改动请在 PR 里写清楚。
- **许可证**：本项目以 AGPL-3.0-only 分发。引入第三方代码或依赖前先确认许可证兼容，并在 `THIRD_PARTY_NOTICES.md` / `NOTICE` 里登记来源；移植上游 Arke 的代码或资源时保留版权说明，并更新 `NOTICE` 的修改说明。

## 5. 文档分工与发版流程

文档怎么分工、`README.md` 为什么保持简短、发版前版本号要同步哪几处，都写在 [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) 第 7～8 节。简单说：

1. `README.md` / `README.en.md` 给普通用户看，简洁，两版结构一致；
2. 详细的使用说明和已知限制写在 `docs/USER_GUIDE*.md`（同时同步到 App 内置指南）；
3. 技术架构、构建、测试放 `docs/DEVELOPMENT.md`，版本变化记在 `CHANGELOG.md`。

---

<a id="contributing-english"></a>

## Contributing (English)

Thank you for your interest in improving AAA Naiwa Manager / LX Manager — an unofficial Android port of [Arke](https://github.com/Koimsurai/Arke).

### Reporting issues

When opening an issue, please include:

- App edition and version (e.g. Naiwa 0.24.0 or LX Manager 0.24.0) and how you installed it (GitHub Release or self-built);
- Device model, Android version, and whether **All files access** is granted;
- Steps to reproduce and what you expected vs. what happened, plus anything relevant (search query, archive format/encryption, or protocol SFTP/WebDAV/FTP);
- Screenshots or screen recordings are welcome (please hide personal file names, server addresses, and passwords).

For large features or refactors, please discuss the scope in an issue first before writing code.

### Pull requests

- Branch off the latest `main` (`feat/...` or `fix/...`) and keep each PR focused on **one change**.
- Fill in the PR description: motivation, linked issue (if any), main changes, tests you ran locally, whether you tested on a real device, and whether docs were updated.
- CI runs `./gradlew :app:testNaiwaDebugUnitTest :app:testStandardDebugUnitTest` and `cd rust && cargo test`. Please run both locally before pushing.

### Project conventions

- **Both flavors must pass**: shared features belong in `app/src/main` (edition differences only via `Branding.kt` and flavor resources). Test both Naiwa and Standard.
- **Tests**: add JVM unit tests for pure logic and Rust `#[test]`s for bridge logic. Beware of process-wide singletons in Rust tests (index/cache) — guard them with the existing mutex locks. Note that `isReturnDefaultValues = true` is enabled, so Android framework calls like `Uri.parse` return defaults in JVM tests.
- **Native libraries**: prebuilt `.so` files are tracked in `app/src/main/jniLibs/{arm64-v8a,x86_64}/`. If you modify Rust code, run `./scripts/build-rust.sh` and commit both updated libraries.
- **Internationalization**: wrap user-facing Chinese strings with `tr()` or `trF()`, and add their English entry in `core/i18n/UiText.kt`. Call `tr()` at usage sites, never inside enum constructors or top-level `val` lists (which freeze the language on first load).
- **Docs sync**: when user-visible behavior or limitations change, update both `docs/USER_GUIDE.md` and `docs/USER_GUIDE.en.md`, copy them byte-for-byte to `app/src/main/assets/guide/guide_zh.md` and `guide_en.md`, and add a line to `CHANGELOG.md`. Keep `README.md` and `README.en.md` concise and aligned in structure.
- **Privacy & licensing**: never log passwords or credentials, never store archive passwords on disk, and do not add analytics, ads, or undisclosed network calls. Contributions are licensed under **AGPL-3.0-only**; note any third-party code sources in `THIRD_PARTY_NOTICES.md` / `NOTICE`.

Full build environment, architecture, testing pitfalls, and release steps are documented in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) (Chinese).
