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

The repository is called `AAA-Naiwa-Manager` (it used to be “LX管理器”). Sorting, filtering, indexing, search, archives, Office / EPUB / Markdown parsing and remote protocols all come from the Rust crates of the desktop [Arke](https://github.com/Koimsurai/Arke) project (v0.15.2): `arke-core`, `arke-formats` and `arke-remote`. The interface and system integration are written from scratch for Android. This is a community project and is not affiliated with Arke.

## Download

Get the latest signed APK from [GitHub Releases](https://github.com/sslongxx/AAA-Naiwa-Manager/releases). Each release ships 4 packages: two editions × two CPU architectures.

| Edition | arm64-v8a (most phones) | x86_64 (emulators, etc.) |
| --- | --- | --- |
| Naiwa | `aaa-naiwa-manager-<version>-arm64-v8a-release.apk` | `aaa-naiwa-manager-<version>-x86_64-release.apk` |
| Standard (LX Manager) | `lx-manager-<version>-arm64-v8a-release.apk` | `lx-manager-<version>-x86_64-release.apk` |

When in doubt, pick **arm64-v8a** — that covers almost every phone made in recent years.

Both editions have the same features and use the same signing certificate, so they can be installed side by side with separate data:

| Edition | App name | Package ID | Look |
| --- | --- | --- | --- |
| Naiwa | AAA奶蛙管理器 (launcher: AAA Naiwa Manager) | `com.lx.manager` | Naiwa icon and built-in default wallpaper |
| Standard | LX管理器 (launcher: LX Manager) | `com.lx.manager.standard` | No default wallpaper, classic orange-red `#C2410C`, red folder icon |

Upgrading: release builds of Naiwa from 0.17.0 on can be installed over the old version directly. Builds up to 0.16.1 (`com.arke.android`) must be uninstalled first, and their data is not migrated. Self-built debug APKs use a different signature and cannot overwrite release builds.

## Features

- **Browsing**: internal storage, SD cards, the app-specific folder and SAF-authorized folders. The left drawer shows volume usage and jumps straight to Documents, Images, Videos, Audio, Archives, APKs and Recent. Tabs and dual-pane mode are supported; in dual pane an archive opens inside the pane you tapped, and selected items can be extracted straight into the other pane's folder. Tappable breadcrumbs, list / grid / photo views, and each folder remembers its own view and sort order.
- **File operations**: create files and folders, rename, batch rename, copy, move, share, properties. The properties sheet computes MD5, SHA-1 and SHA-256, with a box to paste a checksum and compare. Deleted items on local storage and SAF go to the in-app Trash and can be restored. Undo keeps the last 20 steps, available from the snackbar and from the **More** menu. Name conflicts offer keep both, overwrite or skip. Long jobs like copy, move and extraction run in the background queue with progress notifications.
- **Selecting and organizing**: long-press to select, then swipe to extend the selection by range. Pin items to the top, or collect files from different folders in the **Shelf** and copy or move them together later.
- **Search**: a persistent local index gives instant results with pinyin initials, wildcards and filters such as `ext:`, `size:`, `dm:` (spaced forms like `size: > 10mb` work too). You can also filter the current folder, search subfolders, and search inside local files with `content:`. Long-press the app icon or place a home-screen search shortcut to jump straight into search.
- **Archives**: browse and extract zip, 7z, tar, tar.gz / xz / bz2 / zst, and RAR4 / RAR5, split volumes included; encrypted zip and 7z ask for a password. Search file names inside an archive, extract only the items you select (duplicates get renamed), and inside zip files you can also add folders, add files, rename and delete. Creating archives supports ZIP (AES-256 password and split volumes), 7Z and the TAR family. Archives on remote locations or SAF can be extracted straight to local storage.
- **Previews**: text, Markdown, code, docx / xlsx / pptx, images and 20 camera RAW formats, SVG, EPUB covers, audio, video, PDF, APK details (signatures, permissions, components, plus a button for the system installer) and files inside archives. Any file can be opened with another app; going the other way, a file opened in this app from elsewhere lands you in its folder once you close the preview.
- **Editor**: text and code editing with automatic UTF-8 / UTF-16 / GB18030 detection and a choice of save encoding. Line numbers, syntax highlighting, auto-indent, bracket matching, undo/redo and regex find-and-replace are all there.
- **Network locations**: SFTP (password login, host fingerprint confirmed on first connect), WebDAV (HTTPS / HTTP) and FTP. Browse, create, rename, transfer between local and remote, upload archives, edit and save text, and check or clear the remote cache.
- **Look and language**: light, dark and dark-gray themes, 10 accent colors, custom wallpaper and dim overlay, adjustable text size and list density, pick-your-own toolbar buttons. The interface comes in Simplified Chinese and English (follow the system or switch manually); in English the launcher name is AAA Naiwa Manager / LX Manager.

Full instructions are in the [User Guide](docs/USER_GUIDE.en.md) ([中文](docs/USER_GUIDE.md)); per-version changes are in [CHANGELOG.md](CHANGELOG.md).

## Permissions and Privacy

- **Storage permission**: Android 11+ uses All Files Access (`MANAGE_EXTERNAL_STORAGE`), Android 8–10 uses read/write storage permissions. Without a grant the app still works: the app-specific folder is always available, and SAF can grant access to individual folders.
- **Network**: the app only goes online when you open a network location (SFTP / WebDAV / FTP). Browsing local files, extracting archives and the search index stay offline. No telemetry, ads or background uploads.
- **Passwords**: saved remote passwords are encrypted with an AES-256-GCM key kept in Android Keystore. Archive passwords live in memory for the current page only and are gone once you close it.
- **Where data lives**: settings, bookmarks, index caches and the Trash all sit in the app's private directory and disappear on uninstall. Restore anything you still need from the Trash before uninstalling.

## FAQ

<details>
<summary><b>Naiwa or Standard (LX Manager) — which one?</b></summary>

They are the same app with a different icon and default colors. If you already have Naiwa and want a new look, just install Standard next to it (different package IDs); if you only want one, pick whichever you like better.

</details>

<details>
<summary><b>Can I get back a file I deleted by mistake?</b></summary>

Files deleted from internal storage, SD cards or SAF first go to the in-app Trash. Tap **Undo** on the snackbar right after deleting to restore it, or come back later via **More → Trash**. Network locations have no Trash: deleting there is permanent, and the app asks for confirmation first.

</details>

<details>
<summary><b>Why can’t I open `Android/data`?</b></summary>

Since Android 11 the system blocks direct access to `Android/data` and `Android/obb` even with All Files Access granted. That is a system limit, not something the app is missing.

</details>

<details>
<summary><b>Can it open encrypted archives?</b></summary>

Encrypted zip (ZipCrypto / AES) and 7z (including header encryption) work — the app asks for the password. Encrypted RAR does not work yet and says so plainly. When creating archives, ZIP supports AES-256 passwords and split volumes; 7Z does not take a password for now.

</details>

## Known Limitations

- No SMB, SFTP key login or cloud drives. A single remote upload/download cannot be cancelled halfway, and transfers do not resume.
- EPUB shows its cover only; old `.doc` / `.xls` / `.ppt` formats are not parsed; PDF has no full-text search or text selection; RAW shows the embedded preview only.
- The editor has no hex mode and no multiple tabs, and files over 4 MB are not opened in it.
- The global index covers local volumes only (not SAF or network locations) and stops at 300,000 entries.

See section 14 of the [User Guide](docs/USER_GUIDE.en.md) for the full list and more Q&A.

## Building from Source

You need JDK 17+ and Android SDK 36. Prebuilt Rust libraries for both ABIs are checked in, so building the APK does not need Rust or the NDK.

```bash
./gradlew :app:assembleNaiwaDebug :app:assembleStandardDebug   # debug APKs
./gradlew :app:testNaiwaDebugUnitTest :app:testStandardDebugUnitTest
(cd rust && cargo test)                                        # Rust tests
```

Environment setup, signing, rebuilding Rust and testing are covered in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) (Chinese); contribution guidelines are in [CONTRIBUTING.md](CONTRIBUTING.md).

## Documentation

| Document | Contents |
| --- | --- |
| [docs/USER_GUIDE.en.md](docs/USER_GUIDE.en.md) · [中文](docs/USER_GUIDE.md) | Full user guide, limitations and FAQ (also bundled in the app) |
| [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) | Architecture, code layout, build, signing and testing |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Reporting issues, PR flow and conventions |
| [CHANGELOG.md](CHANGELOG.md) | Per-version release notes |
| [docs/mt-comparison.md](docs/mt-comparison.md) · [docs/archive-comparison.md](docs/archive-comparison.md) | Feature comparisons with MT Manager and WinRAR |
| [NOTICE](NOTICE) · [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) | Upstream modification notices and third-party licenses |

## License and Acknowledgements

- Licensed under [AGPL-3.0-only](LICENSE).
- Upstream [Koimsurai/Arke](https://github.com/Koimsurai/Arke) (AGPL-3.0) provides the core Rust crates, UI design guidelines and icon artwork; see [NOTICE](NOTICE) for modification notes.
- The Qingyue PDF reader is ported and adapted from [sslongxx/qingyue](https://github.com/sslongxx/qingyue) (MIT).
