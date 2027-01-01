<p align="center"><img src="docs/assets/icon.png" width="96" alt="AAA Naiwa Manager icon"></p>

<h1 align="center">AAA Naiwa Manager / LX Manager</h1>

<p align="center">An unofficial Android port of the Arke desktop file manager.<br>
Built with Kotlin and Jetpack Compose, powered by the upstream Rust core.</p>

<p align="center">
  <a href="https://github.com/sslongxx/AAA-Naiwa-Manager/releases"><img src="https://img.shields.io/github/v/release/sslongxx/AAA-Naiwa-Manager?label=version&color=c2410c" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-c2410c" alt="Android 8.0+">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0--only-c2410c" alt="AGPL-3.0-only"></a>
  <a href="https://github.com/sslongxx/AAA-Naiwa-Manager/actions/workflows/ci.yml"><img src="https://github.com/sslongxx/AAA-Naiwa-Manager/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
</p>

<p align="center"><a href="README.md">简体中文</a> · <b>English</b></p>

The GitHub repository is named `AAA-Naiwa-Manager` (previously “LX管理器”). The app reuses upstream [Arke](https://github.com/Koimsurai/Arke) (v0.15.2) Rust crates (`arke-core`, `arke-formats`, `arke-remote`) for sorting, filtering, indexing, search, archives, Office/EPUB/Markdown parsing, and remote protocols, with a native Android interface and system integration written from scratch. This is a community-maintained project and is not affiliated with upstream Arke.

## Download

Download signed APKs from [GitHub Releases](https://github.com/sslongxx/AAA-Naiwa-Manager/releases). Current release: **0.24.0** (versionCode 54). Each release includes 4 packages (2 editions × 2 CPU architectures):

| Edition | arm64-v8a (most phones) | x86_64 (emulators, etc.) |
| --- | --- | --- |
| Naiwa | `aaa-naiwa-manager-<version>-arm64-v8a-release.apk` | `aaa-naiwa-manager-<version>-x86_64-release.apk` |
| Standard (LX Manager) | `lx-manager-<version>-arm64-v8a-release.apk` | `lx-manager-<version>-x86_64-release.apk` |

Not sure which architecture? Choose **arm64-v8a** for almost all phones.

Both editions share the same features and Rust core, and use the same signing certificate, so they can be installed side by side with separate data:

| Edition | App name | Package ID | Appearance |
| --- | --- | --- | --- |
| Naiwa | AAA奶蛙管理器 (launcher: AAA Naiwa Manager) | `com.lx.manager` | Naiwa icon and built-in default wallpaper |
| Standard | LX管理器 (launcher: LX Manager) | `com.lx.manager.standard` | No default wallpaper, classic orange-red `#C2410C`, red folder icon |

Upgrade notes: release builds of Naiwa from 0.17.0 onward can be installed over the previous release directly. Builds up to 0.16.1 (`com.arke.android`) must be uninstalled first (data is not migrated). Self-built debug APKs use a different signature from release APKs and cannot overwrite them.

## Features

- **Browsing**: internal storage, SD cards, app-specific folders, and SAF-authorized folders; a left drawer showing volume capacity plus shortcuts to Docs / Images / Videos / Audio / Archives / APKs / Recent and Downloads; tabs, dual-pane mode (an archive opens inside its pane, and selected items can be extracted straight into the other pane's folder), tappable breadcrumb navigation, list / grid / photo views, and per-folder view and sort memory.
- **File operations**: create files and folders, rename, batch rename, copy, move, share, and properties (including SHA-256); deleted local and SAF items go to an in-app Trash with restore and one-step undo; same-name conflicts let you keep both, overwrite, or skip; long-running work runs in a background task queue with progress notifications.
- **Selection and organizing**: long-press multi-select and swipe range selection; pin items to the top of folders, and use the **Shelf** to collect files from different folders before copying or moving them together.
- **Search**: instant search on a persistent local index with pinyin initials, wildcards, and filters like `ext:`, `size:`, `dm:`, and `type:` (spaces after colons such as `size: > 10mb` are handled); current-folder filtering, subfolder search, and `content:` search inside local files; quick access via the long-press app icon shortcut or a pinned home-screen search shortcut.
- **Archives**: browse and extract zip, 7z, tar, tar.gz / xz / bz2 / zst, and RAR4 / RAR5 (including multi-volume archives); password prompts for encrypted zip and 7z; search inside archives, extract selected items (duplicates renamed, never overwritten), and add/rename/delete inside zip files; create ZIP (AES-256 password and split volumes), 7Z, and TAR-family archives; extract remote and SAF archives directly into a local folder.
- **Previews and reading**: text, Markdown, code, docx / xlsx / pptx, images and 20 RAW formats, SVG, EPUB covers, audio and video, APK details (permissions, components, signatures, and launching the system installer), PDF (Qingyue reader or Arke native view), and files inside archives — all with an **Open with** option. Files opened in LX from another app land in their containing folder once you close the preview.
- **Editor**: text and code editing with UTF-8 / UTF-16 / GB18030 encoding detection and selectable save encoding; line numbers, syntax highlighting, auto-indent, bracket matching, undo/redo, and find/replace (including regex).
- **Network locations**: SFTP (password login with host fingerprint confirmation), WebDAV (HTTPS/HTTP), and FTP; remote browsing, create, rename, copy/move between local and remote, compress-and-upload, text editing and saving, and viewing/clearing the remote cache.
- **Appearance and language**: light, dark, and dark-gray themes, 10 accent colors, custom wallpapers and dim overlays, text size and list density controls, and a customizable top toolbar; Chinese and English interface (follows system or chosen manually — in English the launcher name switches to AAA Naiwa Manager / LX Manager on Android 13+).

See the [User Guide](docs/USER_GUIDE.en.md) ([中文](docs/USER_GUIDE.md)) for full instructions, and [CHANGELOG.md](CHANGELOG.md) for release history.

## Permissions and Privacy

- **Storage permission**: All Files Access (`MANAGE_EXTERNAL_STORAGE`) on Android 11+, or read/write storage permissions on Android 8–10. Without it, you can still use the app-specific folder or grant access to individual folders via SAF.
- **Network use**: the app connects to the network only when you open a network location (SFTP / WebDAV / FTP). Local browsing, searching, indexing, and compression never use the network. No telemetry, ads, or background data uploads.
- **Password storage**: saved remote passwords are encrypted with an AES-256-GCM key in Android Keystore. Archive passwords stay in memory on the current page only and are never written to disk.
- **Where data lives**: settings, bookmarks, index caches, and the Trash are stored in the app's private directory and removed on uninstall (restore anything you still want from Trash before uninstalling).

## FAQ

<details>
<summary><b>Should I install the Naiwa or Standard edition?</b></summary>

Features are identical; only the icon and default look differ. If you already use Naiwa, you can install Standard alongside it without uninstalling (different package IDs); if you only want one app, pick whichever look you prefer.

</details>

<details>
<summary><b>Can I recover files I deleted by mistake?</b></summary>

Items deleted from internal storage, SD cards, and SAF folders go to the in-app Trash: tap **Undo** on the snackbar right away, or restore them later from **More → Trash**. Items on network locations bypass Trash and are permanently deleted after a confirmation prompt.

</details>

<details>
<summary><b>Why can’t I open `Android/data`?</b></summary>

Starting with Android 11, Android restricts direct access to `Android/data` and `Android/obb` even when All Files Access is granted. This is a system limitation.

</details>

<details>
<summary><b>Can it extract password-protected archives?</b></summary>

Yes for encrypted zip (ZipCrypto / AES) and 7z (including header encryption), which prompt for a password. Encrypted RAR is not supported yet (the app tells you this explicitly). When creating archives, ZIP supports AES-256 encryption and split volumes; 7Z creation does not support passwords yet.

</details>

## Known Limitations

- No SMB, SFTP key login, or cloud drives; a single remote file upload/download cannot be cancelled mid-stream, and transfers do not resume.
- EPUB shows covers only; legacy `.doc` / `.xls` / `.ppt` files are not parsed; PDFs have no full-text search or text selection; RAW previews use the embedded JPEG.
- The editor has no hex or multi-tab mode and does not open files larger than 4 MB.
- The global index covers local volumes only (no SAF or network locations) and holds up to 300,000 items.

See section 14 ("Known Limitations and FAQ") of the [User Guide](docs/USER_GUIDE.en.md) for the complete list and more Q&A.

## Building from Source

Requires JDK 17+ and Android SDK 36. Prebuilt Rust libraries for both ABIs are included, so building the APK does not require Rust or the NDK.

```bash
./gradlew :app:assembleNaiwaDebug :app:assembleStandardDebug   # debug APKs
./gradlew :app:testNaiwaDebugUnitTest :app:testStandardDebugUnitTest
(cd rust && cargo test)                                        # Rust tests
```

Full environment, signing, and Rust rebuild instructions are in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) (Chinese); contribution guidelines are in [CONTRIBUTING.md](CONTRIBUTING.md).

## Documentation

| Document | Contents |
| --- | --- |
| [docs/USER_GUIDE.en.md](docs/USER_GUIDE.en.md) · [中文](docs/USER_GUIDE.md) | Detailed user guide, known limitations, and FAQ (also bundled in the app) |
| [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) | Architecture, code layout, build, signing, and testing |
| [CONTRIBUTING.md](CONTRIBUTING.md) | How to report issues, open PRs, and project conventions |
| [CHANGELOG.md](CHANGELOG.md) | Per-version release notes |
| [docs/mt-comparison.md](docs/mt-comparison.md) · [docs/archive-comparison.md](docs/archive-comparison.md) | Feature comparisons with MT Manager and WinRAR |
| [NOTICE](NOTICE) · [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) | Upstream modification notices and third-party licenses |

## License and Acknowledgements

- Licensed under [AGPL-3.0-only](LICENSE).
- Upstream [Koimsurai/Arke](https://github.com/Koimsurai/Arke) (AGPL-3.0) provides the core Rust crates, UI design guidelines, and icon artwork; modification notices are in [NOTICE](NOTICE).
- The Qingyue PDF reader is ported and adapted from [sslongxx/qingyue](https://github.com/sslongxx/qingyue) (MIT).
