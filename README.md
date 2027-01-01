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

仓库名是 `AAA-Naiwa-Manager`，以前叫过「LX管理器」。排序筛选、索引、搜索、压缩包、Office / EPUB / Markdown 解析和远程协议这些，都直接复用桌面版 [Arke](https://github.com/Koimsurai/Arke)（v0.15.2）的 Rust 库（`arke-core`、`arke-formats`、`arke-remote`）；界面和系统集成按 Android 的习惯重写。项目由社区维护，和 Arke 官方没有关系。

## 下载安装

到 [GitHub Releases](https://github.com/sslongxx/AAA-Naiwa-Manager/releases) 下最新的签名 APK。每个版本有 4 个包：两个版本 × 两种 CPU 架构。

| 版本 | arm64-v8a（大多数手机） | x86_64（模拟器等） |
| --- | --- | --- |
| 奶蛙版 | `aaa-naiwa-manager-<版本>-arm64-v8a-release.apk` | `aaa-naiwa-manager-<版本>-x86_64-release.apk` |
| 标准版（LX管理器） | `lx-manager-<版本>-arm64-v8a-release.apk` | `lx-manager-<版本>-x86_64-release.apk` |

拿不准就选 **arm64-v8a**，这几年出的手机基本都是。

两个版本功能一样，用的是同一张签名证书，可以同时装在一台设备上，数据各管各的：

| 版本 | 应用名 | 包名 | 外观 |
| --- | --- | --- | --- |
| 奶蛙版 | AAA奶蛙管理器 | `com.lx.manager` | 奶蛙图标，自带默认背景图 |
| 标准版 | LX管理器 | `com.lx.manager.standard` | 没有默认背景，经典橙红配色 `#C2410C`，红色文件夹图标 |

升级注意：奶蛙版从 0.17.0 起可以直接覆盖安装；再早的版本（包名 `com.arke.android`，0.16.1 及以前）要先卸载，数据不会迁移。自己编译的调试包签名不同，盖不上正式包。

## 功能

- **浏览**：内部存储、SD 卡、应用专属目录和 SAF 授权文件夹都能看。左侧抽屉列出各卷容量，还能直达文档、图片、视频、音频、压缩包、安装包和最近文件。支持多标签页和双栏；双栏下打开压缩包就在这一栏浏览，包内选中的文件可以直接解压到另一栏。顶栏面包屑逐段可点，列表 / 网格 / 照片三种视图，每个文件夹单独记住视图和排序。
- **文件操作**：新建文件和文件夹、重命名、批量重命名、复制、移动、分享、查看属性。属性页会算 MD5、SHA-1、SHA-256，粘贴一个校验值就能比对是否一致。本机和 SAF 上删掉的文件进应用内回收站，能还原；撤销最多留 20 步，提示条和「更多」菜单都能用。重名时可以保留两者、覆盖或跳过。复制、移动、解压这类耗时活儿交给后台任务，有进度通知。
- **多选与整理**：长按进入多选，滑动可以按范围选。能把文件或文件夹置顶，也能先把不同目录里的文件放进「暂存架」，再一起复制或移动过去。
- **搜索**：本地持久索引即输即搜，支持拼音首字母、通配符，以及 `ext:`、`size:`、`dm:` 等条件（`size: > 10mb` 这种带空格的写法也认）。还能只筛当前目录、搜子文件夹，以及在本机文件里搜内容（`content:`）。长按应用图标或放一个桌面搜索快捷方式，可以直接进搜索。
- **压缩包**：zip、7z、tar、tar.gz / xz / bz2 / zst 和 RAR4 / RAR5 都能浏览、解压，分卷包也支持；加密的 zip 和 7z 会提示输密码。包内可以搜文件名、勾选部分文件解压（重名自动改名），zip 里还能新建文件夹、加文件、重命名和删除。打包支持 ZIP（AES-256 密码、分卷）、7Z 和 TAR 系列。远程和 SAF 上的压缩包也能直接解到本机目录。
- **预览与阅读**：文本、Markdown、代码、docx / xlsx / pptx、图片和 20 种相机 RAW、SVG、EPUB 封面、音频、视频、PDF、APK 信息（签名、权限、组件，能直接调起安装器），还有压缩包里的文件。任何文件都能「用其他应用打开」；反过来，从别的应用用本应用打开文件，关掉预览会停在它所在的目录。
- **编辑**：常见文本和代码，自动识别 UTF-8 / UTF-16 / GB18030，可以另存为别的编码。行号、语法高亮、自动缩进、括号配对、撤销重做、正则查找替换都有。
- **网络位置**：SFTP（密码登录，第一次会确认主机指纹）、WebDAV（HTTPS / HTTP）、FTP。浏览、新建、重命名、本机与远程互传、压缩上传、在线编辑保存都能做，远程缓存可以看占用、可以清。
- **外观与语言**：浅色 / 深色 / 深灰主题，10 种强调色，自定义背景图和遮罩，字号和列表密度可调，顶栏按钮能自己挑。界面有简体中文和 English（跟随系统或手动切），英文界面下桌面图标名是 AAA Naiwa Manager / LX Manager。

更细的说明在 [使用指南](docs/USER_GUIDE.md)（[English](docs/USER_GUIDE.en.md)），各版本改了什么见 [CHANGELOG.md](CHANGELOG.md)。

## 权限与隐私

- **存储权限**：Android 11 及以上用「所有文件访问」（`MANAGE_EXTERNAL_STORAGE`），Android 8–10 用读写存储权限。不授权也能用：应用专属目录照常可用，还可以用 SAF 只授权个别文件夹。
- **联网**：只有你自己打开网络位置（SFTP / WebDAV / FTP）时才会联网。浏览本地文件、压缩解压、搜索索引都不联网。没有遥测、广告或后台上报。
- **密码**：勾了「记住密码」的远程连接，密码用 Android Keystore 里的 AES-256-GCM 密钥加密保存。压缩包密码只在当前页面内存里，关掉就没了，不落盘。
- **数据放在哪**：设置、书签、索引缓存、回收站都在应用私有目录，卸载即清除。卸载前要是有回收站里的文件还想留，记得先还原出来。

## 常见问题

<details>
<summary><b>奶蛙版和 LX 管理器（标准版）该装哪个？</b></summary>

功能完全一样，区别只是图标和默认配色。装了奶蛙版想换个外观，不用卸载，直接装标准版就行（包名不同，可以同时存在）；只想留一个就按顺眼的选。

</details>

<details>
<summary><b>误删的文件能找回来吗？</b></summary>

内部存储、SD 卡和 SAF 里删掉的东西会先进应用内回收站。删完马上点提示条的「撤销」能直接还原，之后也可以去「更多 → 回收站」里还原。网络位置上的文件没有回收站，删就是永久删除，删之前会单独确认一次。

</details>

<details>
<summary><b>为什么 `Android/data` 打不开？</b></summary>

Android 11 之后系统就不让直接读写 `Android/data` 和 `Android/obb` 了，给了「所有文件访问」权限也一样。这是系统本身的限制，不是应用没做。

</details>

<details>
<summary><b>加密压缩包能解吗？</b></summary>

加密的 zip（ZipCrypto / AES）和 7z（含头部加密）都能输密码解压。加密 RAR 目前不行，会明确提示。自己打包的话，ZIP 支持 AES-256 密码和分卷，7Z 暂时不支持设密码。

</details>

## 已知限制

- 不支持 SMB、SFTP 密钥登录和云盘。远程单文件上传 / 下载中途不能取消，也不支持断点续传。
- EPUB 只显示封面；旧版 `.doc` / `.xls` / `.ppt` 不解析；PDF 不能全文搜索和选文字；RAW 只显示内嵌预览图。
- 编辑器不支持十六进制和多标签编辑，超过 4 MB 的文件不进编辑器。
- 全盘索引只覆盖本地卷（不含 SAF 和网络位置），最多收录 30 万项。

完整的限制清单和常见问答在 [使用指南](docs/USER_GUIDE.md) 第 14 节。

## 从源代码编译

需要 JDK 17+ 和 Android SDK 36。两个 ABI 的预编译 Rust 库已经在仓库里，只打 APK 不用装 Rust 或 NDK。

```bash
./gradlew :app:assembleNaiwaDebug :app:assembleStandardDebug   # 调试包
./gradlew :app:testNaiwaDebugUnitTest :app:testStandardDebugUnitTest
(cd rust && cargo test)                                        # Rust 测试
```

环境要求、签名配置、重编 Rust 和测试说明在 [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md)；想参与贡献先看 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 文档

| 文档 | 内容 |
| --- | --- |
| [docs/USER_GUIDE.md](docs/USER_GUIDE.md) · [English](docs/USER_GUIDE.en.md) | 完整使用说明、已知限制与常见问答（也内置在应用里） |
| [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) | 技术架构、代码结构、构建签名与测试说明 |
| [CONTRIBUTING.md](CONTRIBUTING.md) | 反馈问题、提交 PR 的流程和约定 |
| [CHANGELOG.md](CHANGELOG.md) | 各版本变更记录 |
| [docs/mt-comparison.md](docs/mt-comparison.md) · [docs/archive-comparison.md](docs/archive-comparison.md) | 与 MT 管理器、WinRAR 的功能对照 |
| [NOTICE](NOTICE) · [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) | 上游版权修改说明与第三方许可清单 |

## 许可与致谢

- 本项目以 [AGPL-3.0-only](LICENSE) 开源。
- 上游 [Koimsurai/Arke](https://github.com/Koimsurai/Arke)（AGPL-3.0）提供了核心 Rust 库、界面设计规范和图标素材，修改说明见 [NOTICE](NOTICE)。
- 「轻阅版」PDF 阅读器移植并改写了 [sslongxx/qingyue](https://github.com/sslongxx/qingyue)（MIT）。
