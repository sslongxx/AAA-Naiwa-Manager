<p align="center"><img src="docs/assets/icon.png" width="96" alt="AAA奶蛙管理器图标"></p>

<h1 align="center">AAA奶蛙管理器 / LX管理器</h1>

<p align="center">桌面文件管理器 Arke 的非官方 Android 移植。<br>
界面用 Kotlin 与 Jetpack Compose 编写，复用上游 Rust 内核。</p>

<p align="center">
  <a href="https://github.com/sslongxx/AAA-Naiwa-Manager/releases"><img src="https://img.shields.io/github/v/release/sslongxx/AAA-Naiwa-Manager?label=version&color=c2410c" alt="最新版本"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-c2410c" alt="Android 8.0 及以上">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0--only-c2410c" alt="AGPL-3.0-only"></a>
  <a href="https://github.com/sslongxx/AAA-Naiwa-Manager/actions/workflows/ci.yml"><img src="https://github.com/sslongxx/AAA-Naiwa-Manager/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
</p>

<p align="center"><b>简体中文</b> · <a href="README.en.md">English</a></p>

本仓库在 GitHub 上的名称是 `AAA-Naiwa-Manager`（曾用名「LX管理器」）。项目复用上游 [Arke](https://github.com/Koimsurai/Arke)（v0.15.2）的 Rust crate（`arke-core`、`arke-formats`、`arke-remote`）处理排序筛选、持久索引、搜索、压缩包、Office/EPUB/Markdown 解析与远程协议，界面与系统集成按 Android 习惯重新实现。本项目由社区独立维护，与 Arke 官方无关。

## 下载安装

从 [GitHub Releases](https://github.com/sslongxx/AAA-Naiwa-Manager/releases) 下载最新签名 APK。当前版本：**0.24.0**（versionCode 54）。每次发布提供 4 个安装包（2 个版本 × 2 种架构）：

| 版本 | arm64-v8a（大多数手机） | x86_64（模拟器等） |
| --- | --- | --- |
| 奶蛙版 | `aaa-naiwa-manager-<版本>-arm64-v8a-release.apk` | `aaa-naiwa-manager-<版本>-x86_64-release.apk` |
| 标准版（LX管理器） | `lx-manager-<版本>-arm64-v8a-release.apk` | `lx-manager-<版本>-x86_64-release.apk` |

不确定选哪个架构？大多数手机选 **arm64-v8a**。

两个版本的内核与功能相同，使用同一张签名证书，可以同时安装在一台设备上，数据互不影响：

| 版本 | 应用名 | 包名 | 外观 |
| --- | --- | --- | --- |
| 奶蛙版 | AAA奶蛙管理器 | `com.lx.manager` | 奶蛙图标、内置默认背景图 |
| 标准版 | LX管理器 | `com.lx.manager.standard` | 无默认背景，经典橙红配色 `#C2410C` 与红色文件夹图标 |

升级注意：奶蛙版从 0.17.0 起的正式版可直接覆盖安装；0.16.1 及更早版本（`com.arke.android`）需要先卸载（数据不迁移）。自己编译的调试包与正式签名不同，不能互相覆盖。

## 功能

- **浏览**：内部存储、SD 卡、应用专属目录与 SAF 授权文件夹；左侧抽屉显示各存储卷容量，并提供文档 / 图片 / 视频 / 音频 / 压缩包 / 安装包 / 最近文件分类与下载入口；支持多标签页、双栏（双栏中打开压缩包在当前栏内浏览，包内所选可直接解压到另一栏当前文件夹）、面包屑路径跳转、列表 / 网格 / 照片视图，每个文件夹可单独记住视图与排序。
- **文件操作**：新建文件 / 文件夹、重命名、批量重命名、复制、移动、分享、属性查看（含 SHA-256）；本机与 SAF 文件删除进应用内回收站，支持还原与撤销最近一次操作；同名冲突可选保留两者、覆盖或跳过；耗时操作进入后台任务队列并显示进度通知。
- **多选与整理**：长按多选、滑动范围选择；支持收藏置顶与「暂存架」（先把不同文件夹的文件收集到一起，再统一复制或移动到目标目录）。
- **搜索**：本地持久索引即输即搜，支持拼音首字母、通配符与 `ext:`、`size:`、`dm:`、`type:` 等条件筛选（`size: > 10mb` 这类带空格的写法也会识别）；支持当前目录筛选、包含子文件夹搜索，以及本机文件的 `content:` 内容搜索；可长按应用图标或固定桌面快捷方式直接进入搜索。
- **压缩包**：浏览与解压 zip、7z、tar、tar.gz / xz / bz2 / zst 和 RAR4 / RAR5（含分卷）；支持加密 zip 与 7z 输入密码；支持包内搜索、勾选部分解压（同名自动改名不覆盖）、zip 包内新建文件夹 / 添加 / 重命名 / 删除；可创建 ZIP（AES-256 密码、分卷）、7Z、TAR 系列压缩包；远程与 SAF 压缩包可直接解压到本机目录。
- **预览与阅读**：文本、Markdown、代码、docx / xlsx / pptx、图片与 20 种相机 RAW、SVG、EPUB 封面、音频与视频、APK 信息（权限 / 组件 / 签名 / 可直接调起安装）、PDF（轻阅版或 Arke 原生预览）、压缩包内文件；均可选择「用其他应用打开」；从其他应用用本应用打开文件后，关闭预览会回到文件所在目录。
- **编辑**：支持常见文本与代码编辑，自动识别 UTF-8 / UTF-16 / GB18030 编码并可选保存编码；带行号、语法高亮、自动缩进、括号配对、撤销重做和查找替换（支持正则）。
- **网络位置**：SFTP（密码登录、首次确认主机指纹）、WebDAV（HTTPS/HTTP）与 FTP；支持远程浏览、新建、重命名、复制移动（本机与远程互传）、上传压缩、文本编辑保存与远程缓存查看清理。
- **外观与语言**：浅色 / 深色 / 深灰主题、10 种强调色、自定义背景图与遮罩、字号与列表密度调节、顶栏按钮自定义；支持简体中文与 English 界面（跟随系统或手动切换，英文界面下桌面应用名同步为 AAA Naiwa Manager / LX Manager）。

完整功能说明见 [使用指南](docs/USER_GUIDE.md)（[English](docs/USER_GUIDE.en.md)） · 历史变更见 [CHANGELOG.md](CHANGELOG.md)。

## 权限与隐私

- **存储权限**：Android 11 及以上使用「所有文件访问」（`MANAGE_EXTERNAL_STORAGE`），Android 8–10 使用读写存储权限；不授权时仍可使用应用专属目录或 SAF 授权单个文件夹。
- **联网边界**：只在你主动打开网络位置（SFTP / WebDAV / FTP）时联网，浏览本地文件、压缩解压、搜索索引都不联网。没有遥测、广告或后台数据上报。
- **密码保护**：勾选「记住密码」的远程连接密码使用 Android Keystore 中的 AES-256-GCM 密钥加密保存；压缩包密码只在当前页面内存中保存，关闭即清除，不写入磁盘。
- **数据位置**：设置、书签、索引缓存和回收站都保存在应用私有目录，卸载应用即被清除（卸载前如有回收站中想保留的文件请先还原）。

## 常见问题

<details>
<summary><b>奶蛙版和 LX 管理器（标准版）该装哪个？</b></summary>

功能完全一样，只是图标和默认配色不同。已经装了奶蛙版想换口味，不用卸载，直接装标准版即可（包名不同，可同时存在）；只想留一个就按外观喜好选一个。

</details>

<details>
<summary><b>误删的文件能找回来吗？</b></summary>

内部存储、SD 卡和 SAF 里删除的项目会进入应用内回收站：删除后马上点提示条的「撤销」可直接还原，也可以在「更多 → 回收站」里还原。网络位置上的文件没有回收站，删除是永久删除，执行前会有确认提示。

</details>

<details>
<summary><b>为什么 `Android/data` 打不开？</b></summary>

Android 11 以后系统限制了对 `Android/data` 和 `Android/obb` 的直接访问，授予「所有文件访问」权限也无法绕过。这是 Android 系统本身的限制。

</details>

<details>
<summary><b>支持解压带密码的压缩包吗？</b></summary>

支持加密 zip（ZipCrypto / AES）和 7z（含头部加密）输入密码解压。加密 RAR 目前不支持（会明确提示）；用本应用创建压缩包时，ZIP 支持 AES-256 密码与分卷，7Z 创建暂不支持密码。

</details>

## 已知限制

- 不支持 SMB、SFTP 密钥登录与云盘；单文件远程上传 / 下载期间不能中途取消，不支持断点续传。
- EPUB 仅显示封面，旧版 `.doc` / `.xls` / `.ppt` 不解析，PDF 不支持全文搜索与文本选择，RAW 只显示内嵌预览图。
- 编辑器不支持十六进制和多标签编辑，超过 4 MB 的文件不进入编辑器。
- 全盘索引只覆盖本地卷（不含 SAF 与网络位置），最多收录 30 万项。

完整限制清单与常见问答见 [使用指南](docs/USER_GUIDE.md) 第 14 节「已知限制与常见问题」。

## 从源代码编译

需要 JDK 17+ 与 Android SDK 36；仓库已包含两个 ABI 的预编译 Rust 库，只打 APK 不需要安装 Rust 或 NDK。

```bash
./gradlew :app:assembleNaiwaDebug :app:assembleStandardDebug   # 调试包
./gradlew :app:testNaiwaDebugUnitTest :app:testStandardDebugUnitTest
(cd rust && cargo test)                                        # Rust 测试
```

完整环境要求、签名配置、重编 Rust 与测试说明见 [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md)；参与贡献的方式见 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 文档

| 文档 | 内容 |
| --- | --- |
| [docs/USER_GUIDE.md](docs/USER_GUIDE.md) · [English](docs/USER_GUIDE.en.md) | 详细使用说明、已知限制与常见问题（也内置在应用中） |
| [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) | 技术架构、代码结构、构建签名与测试说明 |
| [CONTRIBUTING.md](CONTRIBUTING.md) | 反馈问题、提交 PR 与开发约定 |
| [CHANGELOG.md](CHANGELOG.md) | 各版本变更记录 |
| [docs/mt-comparison.md](docs/mt-comparison.md) · [docs/archive-comparison.md](docs/archive-comparison.md) | 与 MT 管理器、WinRAR 的功能对照 |
| [NOTICE](NOTICE) · [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) | 上游版权修改说明与第三方许可清单 |

## 许可与致谢

- 本项目以 [AGPL-3.0-only](LICENSE) 开源。
- 上游 [Koimsurai/Arke](https://github.com/Koimsurai/Arke)（AGPL-3.0）提供核心 Rust 库、界面设计规范与图标素材；修改说明见 [NOTICE](NOTICE)。
- 「轻阅版」PDF 阅读器移植并改写了 [sslongxx/qingyue](https://github.com/sslongxx/qingyue)（MIT）。
