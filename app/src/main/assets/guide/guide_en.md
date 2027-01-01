# AAA Naiwa Manager / LX Manager User Guide

> Applies to version **0.24.0** (versionCode 54) · Arke core **v0.15.2** · Android 8.0 (API 26) and later
>
> This guide covers every feature in order from overview → daily use → advanced → rarely used. It applies to both editions.

## 1. About the App

AAA Naiwa Manager is an unofficial Android port of the desktop file manager [Arke](https://github.com/Koimsurai/Arke). The interface is written in Kotlin and Jetpack Compose. Sorting, filtering, content search, the global index, archive handling, text rendering, and network locations rely on the upstream Rust core (`arke-core`, `arke-formats`, `arke-remote`).

### 1.1 Two Editions

Starting with 0.20.0, every release ships two installable editions with identical features and core; only branding and application ID differ:

| | Naiwa edition (AAA奶蛙管理器) | Standard edition (LX管理器) |
| --- | --- | --- |
| Application ID | `com.lx.manager` | `com.lx.manager.standard` |
| Launcher icon | Naiwa icon (PNG foreground on white) | Red folder icon on `#C2410C` |
| Default wallpaper | Built-in wallpaper | None (plain paper) |
| Default accent | Amber orange `#C2410C` | Amber orange `#C2410C` (legacy palette) |
| Updates | Updates in place over 0.17.0+ | Fresh ID; can be installed side by side with Naiwa, with separate data |

Both editions share the same signing certificate, so either one can be installed over the other. Each edition is split by ABI into `arm64-v8a` and `x86_64` APKs; most modern phones should install **arm64-v8a**, while emulators / x86 devices use `x86_64`.

### 1.2 First Launch

1. The **Storage** page lists internal storage, removable SD cards / USB drives, the app-specific folder (`LX`), and saved network locations. The app-specific folder ships with `欢迎使用.md` (welcome), `使用指南.md` (Chinese guide), and `User Guide.md` (this guide); unmodified copies refresh with app updates (your edits are kept, and deleted copies are not restored).
2. On Android 11+, grant **All files access** in system settings to read and write internal storage and SD cards. A permission card appears at the top of the Storage page; tap **Grant access**, enable the switch, and come back.
3. Without that permission, the app-specific folder and folders authorized through SAF are still usable.
4. If the permission is revoked later, panes showing protected locations fall back to the Storage page, and invalid clipboard / preview state is cleared.

## 2. Main Interface and Basics

- **Top bar**: in single-pane mode the left arrow goes up one level (or exits selection; the Storage page shows a drawer button instead); the middle is a **breadcrumb** — "volume root › … › current folder" on one line; tap any segment to jump there, tap empty space to open the path jump box. The right side holds the customizable toolbar and **More**. In dual-pane mode each pane header carries its own back button and a compact breadcrumb, and the top bar keeps only the toolbar.
- **Tab strip**: create, switch, and close tabs; each tab keeps its own back stack.
- **File area**: list, grid, and photo views.
- **Bottom bar**: selection actions while items are selected; a paste bar when the clipboard has content.
- **Tap** an item to open a folder or preview a file; **long-press** to start selecting.
- **Dual pane**: stacked vertically on narrow screens and side by side on wide screens (≥ 600dp). Tap empty space, a pane header, or scroll a pane to make it active; the active pane is highlighted and receives new folder, paste, compress, etc.
- **Opening archives in dual pane**: with dual pane enabled, opening an archive opens it **inside the same pane you tapped** (both panes stay visible, and the other pane keeps showing its folder as the extraction target). Closing the archive page (top-left back or system back) returns to the previous folder. Select files / folders inside the archive and tap **Extract to other pane** at the bottom, or **Extract to other pane** in the top bar for the whole archive, to extract straight into the other pane's current folder.

## 3. Browsing and Navigation

### 3.1 Left Drawer & Category Shortcuts

- **Opening**: the drawer button at the top-left of the Storage page (or at the left of the top bar in dual-pane mode), or swipe in from the left screen edge; the drawer closes automatically after picking an item. The edge gesture pauses while selecting or searching.
- **Storage card**: internal storage and removable volumes (SD card / USB) with capacity bars, usage percentage and "used · free"; when capacity can't be read only the name is shown. The app-specific folder shares the internal-storage partition and gets no separate bar.
- **Category shortcuts**: Docs / Images / Videos / Audio / Archives / APKs / Recent, answered straight from the full-disk index (`ext:` / `file:` queries, no core changes), plus a Downloads shortcut; a pinned bar at the bottom of the drawer holds Network locations / Trash / Tasks / Settings.
- **Category pages**: Images / Videos use the photo waterfall (grouped by month); the rest are lists, with Recent grouped into Today / Yesterday / This week / Earlier; filter chips at the top narrow the list by source folder (top 5 folders by count).
- **Multi-select in category pages**: long-press to start, swipe for range selection; the bottom bar offers Copy / Move (to clipboard) / Rename / Properties / Delete / Share / Open with / Extract / Compress. Back clears the selection first, then leaves the page.
- **Refresh** at the top-right re-queries the index; if the index isn't ready the page explains why and offers "Open global search".

### 3.2 Views and Sorting


- **List**: the default view with name and a "size · modified" subtitle (when **Show folder sizes** is on, folders show "Folder · total size").
- **Grid**: adaptive columns with thumbnails and names.
- **Photos**: month-grouped staggered grid keeping original aspect ratios; pinned items form a separate "Pinned" group at the top.
- View mode and sorting are remembered per folder; folders without their own setting inherit the parent / default view.
- Sort by name, size, modified date, or type, ascending / descending, with folders first or mixed with files.
- Settings → Browsing controls default view, hidden files, thumbnails, folder sizes, and top-bar toolbar buttons.

### 3.3 Folder Sizes (Off by Default)

Settings → Browsing → **Show folder sizes** is off by default. When enabled:

- List and grid rows asynchronously compute and show the total size inside each folder; a folder first shows "Calculating…" and switches to its size when done.
- Up to 200,000 entries are traversed; results are cached by path + modified time and recomputed after the folder changes.
- Network locations are skipped; very large folders or SAF folders may take a while on first visit. Turn the switch off to hide sizes immediately.

### 3.4 Path Jump

Tap empty space in the top-bar breadcrumb (or a dual-pane header) to open the jump box. It accepts:

- Absolute paths: `/storage/emulated/0/DCIM`
- Built-in aliases: `内部存储/Download`, `应用专属目录/LX`
- Relative paths: `../folder`, `./subfolder`
- Network URLs: `sftp://`, `https://`, `http://`, `ftp://`

### 3.5 Bookmarks, Recent, Refresh

- **More → Bookmarks & recent** (also a toolbar action) lets you bookmark the current folder and jump back to recent locations (up to 30). The bookmarks panel adds the current folder or removes bookmarks.
- Refresh the current tab from the toolbar; rebuild the global index from Settings → Tools.
- SD card / USB insert and removal are detected with a hint and a refreshed Storage page; panes sitting on a removed volume fall back to the previous location.

## 4. Selection and File Operations

### 4.1 Selecting

- Long-press an item to enter selection; tap items to toggle.
- **Swipe-to-range**: while selecting, swipe left on an item to select everything from the previous anchor to that item (list, grid, and photo views). The anchor moves with the selection so you can keep extending.
- **Select all** selects all visible items in the current folder (excluding unauthorized entries).
- Back / Exit selection clears the selection.

### 4.2 Selection Bar

From left to right: Copy, Move, Stage, Pin / Unpin, Copy to other pane / Move to other pane (dual pane), Rename, Delete, Share, Compress, Properties; scroll horizontally on narrow screens.

- **Copy / Move** writes to the in-app clipboard; switch folders and tap **Paste here** on the bottom bar. Name conflicts prompt with Overwrite, Keep both, or Skip, optionally applied to all.
- **Rename**: single rename, or batch rename for multiple items with a preview that preserves extensions.
- **Delete** moves to the in-app trash by default; items on network locations are permanently deleted after confirmation. Permanent multi-delete asks for confirmation.
- **Share** sends files to other apps; folders cannot be shared.
- **Properties** shows name, path, size and modified time; for files it computes MD5, SHA-1 and SHA-256 and offers a box to paste a checksum for comparison (case and spaces ignored, algorithm picked by length). Folders get an item count and total size instead.
- **Undo** keeps the last 20 actions (copy, move, delete, rename, create, compress). When the snackbar action leaves further steps behind, the Undo button stays; after the snackbar is gone, use **More → Undo last action**, which also shows how many steps remain. There is no redo. Trashed items can still be restored from Trash.

### 4.3 Other Entries

- **More** menu: New tab, New folder, New file, Go to path, Back to Storage, Add bookmark, Pin folder to home screen, Refresh, Dual-pane mode, Close current tab, View, Show hidden files, Sort, Pin current folder, Shelf, Tasks, Trash, Settings.
- Floating button: New folder. Use **New file** in the More menu to create an empty file: enter a file name (the default is `New file.txt`, extension included) and it can be undone.
- Desktop shortcut menu pins a local folder to the home screen (local paths only).
- Receiving shares: files or text shared from other apps are saved to `下载/LX` through the task center with notifications.

## 5. Search and Indexing

### 5.1 Filter and Recursive Search

- Typing filters the current folder instantly; toggle **Include subfolders** on the search bar for recursive search (up to 500 results).
- Supported operators and wildcards:

| Operator | Meaning | Example |
| --- | --- | --- |
| `ext:` | Extensions | `ext:pdf,epub` |
| `size:` | Size comparison with `>` `<` and KB/MB/GB | `size:>10m` |
| `dm:` | Modified date (e.g. 7d, 2026-12-01) | `dm:7d` |
| `type:` | File category | `type:image` |
| `file:` / `folder:` | Files only / folders only | `folder:log` |
| `*` / `?` | Wildcards | `*.kt` |

- Name matching tries literal text, pinyin initials, and fuzzy matching; matched keywords are highlighted; the last 20 searches are remembered.
- **Forgiving filter syntax**: spaces after the colon, around the comparison operator, or between number and unit all work (`size: > 10 mb`, `size:> 10mb`, and `size > 10mb` all mean `size:>10mb`); full-width colons and spaces are accepted too.
- After **Include subfolders**, the search bar has two dropdown chips: **Size** (Empty files / Over 1 MB / 10 MB / 100 MB / 1 GB) and **Date** (Today / Yesterday / This week / This month / This year). Pick one to add the filter, pick it again to remove it; a new choice replaces the old filter of the same kind.
- **Content search**: with recursive search on, `content:keyword` searches inside files (text, Office, PDF, etc.) for local folders.

### 5.2 Global Search

- Enable **Global search** on the search bar to search across all indexed volumes as you type; it matches names and filter operators only and does not read content.
- The global index is built in the background (WorkManager), covers internal storage and removable volumes, holds up to 300,000 items, and skips build folders such as `node_modules`, `.git`, and `target`. SAF folders and network locations are not indexed.
- Settings → Tools → Full-disk index shows coverage and item count and offers **Rebuild**; the old index remains searchable during a rebuild.
- The index cache lives in private storage and is reused after restarts.
- When nothing matches: a filter-only query (like `size:>10mb`) says no files match these filters and lists the filters as tappable chips that remove each one, plus **Clear filters**; a half-typed filter (`size:`, `size:>`) says it isn't finished; a still-building index notes that more results may appear.
- Each result row shows the file size on the right, handy for checking size filters.
- **Search shortcuts**:
  - Long-press the app icon on your home screen and pick **Global search** — one tap straight into the search box (label follows the UI language);
  - In **More**, tap **Pin global search to Home** to create a desktop icon for an empty global search;
  - While a keyword or filter (like `size:>10mb`) is typed, **More** also offers **Pin current search to Home**: tapping the desktop icon then searches that exact keyword or filter right away.

## 6. Preview, APK, and Editing

### 6.1 File Previews

| Type | Support |
| --- | --- |
| Text / Markdown / code | Encoding detection, preserved line breaks, Markdown block parsing, syntax highlighting; long text and long Markdown render completely |
| Images | Sampled decoding, EXIF orientation, pinch zoom, double-tap reset |
| SVG | Static preview |
| Camera RAW | Embedded preview + dimensions / shooting info (JPEG only; TIFF shows a decode error) |
| EPUB | Cover image (full-text reading not yet supported) |
| Office | docx / xlsx / pptx rendered as HTML; legacy doc / xls / ppt only suggest opening with another app |
| PDF | Two engines in Settings → Tools: **Qingyue** (continuous scroll, zoom, overview, bookmarks, night modes) or **Native** (page by page) |
| Audio | Auto-play, play / pause, **draggable seekbar** (polling pauses while dragging, seeks on release), time labels |
| Video | Built-in `TextureView + MediaPlayer`, aspect-ratio letterboxing, auto-play, play / pause, draggable seekbar; failures show error codes |
| Archives | Opens the archive browser (see next section) |

The preview screen shows file info; text files have an **Edit** button at top right. Back or the top-left arrow closes the preview, and the list keeps its scroll position.

### 6.2 APK Preview and Installation

Tapping an `.apk` file opens an APK info screen that parses and shows:

- App icon, label, package name, version name and code, min / target Android version, APK size;
- Signer count and certificate SHA-256 fingerprint (matching the app signature shown by the system installer);
- Requested permissions;
- Activity / Service / Receiver / Provider components and counts (up to 120 names per category).

Actions:

- **Install** launches the system installer. On first use, tap **Allow unknown apps** to open the system permission page; once granted, returning to this page shows **Install** again. Installation is handled by the system — the app does not silently install, repackage, or re-sign APKs.
- **Open with other app** hands the APK to another installer or app.
- APKs on SAF / network locations are first copied to the app cache for parsing; local APKs are read directly.

### 6.3 Text / Code Editor

Open **Edit** from the preview of text, Markdown, configs, and common source files:

- In-place saving: atomic replace locally, overwrite through SAF, full upload for network locations; read-only files show a notice.
- Encoding detection and switching: UTF-8, UTF-8 BOM, UTF-16 LE/BE (with or without BOM), GB18030.
- Line numbers, monospace font, syntax highlighting (comments / strings / numbers / keywords), cursor line / column, modified marker, and unsaved-exit confirmation.
- Undo / redo (up to 100 steps; continuous typing or backspace merges into one step), auto-indent, bracket and quote pairing, Tab and multi-line indent, word-wrap toggle.
- Find / replace: case sensitivity, plain text or regex, previous / next, replace current / all; regex supports `$1` groups and reports invalid patterns or timeouts (600 ms per match).
- Files over 4 MB or binary files do not enter the editor to protect memory.

## 7. Archives

### 7.1 Browsing and Extracting

- Supported browsing formats: zip, 7z, RAR (RAR4 / RAR5), tar, tar.gz, tar.xz, tar.bz2, tar.zst, and split zip / 7z / RAR sets.
- In dual-pane mode, an opened archive is browsed inside the same pane (dual pane is kept, the other pane keeps its folder as the extraction target); **Extract to other pane** in the top bar extracts the whole archive, and **Extract to other pane** at the bottom extracts only the selection, both straight into the other pane's current folder (when it is a local folder); **Extract selected** / **Extract to…** still let you pick another folder. Previewing a file from inside the archive opens full screen and returns to the archive pane on close.
- **Split sets**: open the first volume `name.zip.001` / `name.7z.001`, WinZip-style `x.z01…x.zip`, or the first RAR volume such as `.part1.rar`. Missing volumes are reported with the missing file name.
- Encrypted zip / 7z prompts for a password and retries on errors; zip supports ZipCrypto / AES, 7z supports header encryption. Encrypted RAR is not supported.
- Files inside an archive can be previewed first; long-press an entry to multi-select and use **Extract selected** to extract only the chosen files / folders (folders expand to their contents) into the local destination you pick, with duplicates renamed instead of overwritten; **Extract** still extracts the whole archive. Extraction runs in the task center with byte progress, cancellation, and a choice of destination folder. Whole-archive extraction skips existing files and counts them; path traversal is blocked and links are skipped.
- **Search inside archive**: the magnifier in the top bar searches file names across the whole archive (case-insensitive); tap a file to preview it, tap a folder to jump to it.
- **Remote and SAF archives**: once browsing has the cached copy, Extract / Extract to… goes straight into a local folder — no manual download needed.
- Archive editing: only zip supports creating folders, adding files, renaming / moving, and deleting, using an atomic full rewrite; split, self-extracting, and signed zips cannot be edited.
- Archive listing shows at most the first 20,000 entries with a fixed notice above the list; extract to see everything. The latest 3 directory trees are cached (up to 300,000 entries), and zip extraction runs in parallel across available cores.

### 7.2 Creating Archives (select items → Compress)

The compression dialog offers format, name, password, and volume size:

| Format | Extension | Password encryption | Split volumes |
| --- | --- | --- | --- |
| ZIP | `.zip` | AES-256 | Supported |
| 7Z | `.7z` | Not supported for creation (reading encrypted 7z is supported) | Supported |
| TAR | `.tar` | Not supported | Not supported |
| TAR.GZ | `.tar.gz` | Not supported | Not supported |
| TAR.XZ | `.tar.xz` | Not supported | Not supported |
| TAR.BZ2 | `.tar.bz2` | Not supported | Not supported |

- **Name**: enter the base name without extension; the full file name is previewed. Existing names are adjusted to "name (1)".
- **Password**: the field appears for ZIP only; blank means no encryption. Uses AES-256, compatible with WinRAR / 7-Zip and other AES-capable tools.
- **Split**: no split, 10 MB, 50 MB, 100 MB, or 500 MB; creates `.001`, `.002`… volumes; open `.001` to browse or extract. Up to 999 volumes.
- **Scope**: advanced formats, encryption, and splitting require local source and destination paths. If the selection includes SAF or a network location, only a plain ZIP (no password or split) is available and the dialog explains this.
- Compression runs in the task center with byte progress and cancellation; failures and cancellations clean up temporary files and partial volumes. Success adds an Undo action that deletes the archive or all of its volumes.
- Symbolic links are skipped during compression; link cycles are avoided.

### 7.3 Limitations

- 7Z creation has no password support; TAR variants have no encryption or splitting; RAR creation is not supported.
- Encrypted RAR, RAR7 algorithms, searching / thumbnails / partial extraction inside archives are not supported.
- Listings show up to 20,000 entries; archives on network locations are downloaded to cache and browsed read-only.

## 8. Network Locations

- Protocols: **SFTP (password login)**, **WebDAV (HTTPS / HTTP)**, and **FTP**.
- Add, edit, and delete connections from the Storage page's top-right **Network locations…** menu. Passwords can be remembered using Android Keystore encryption.
- The first connection requires confirming the server host key; plain FTP / HTTP and untrusted HTTPS certificates require a second confirmation.
- Supports browsing, path jump, new folder, rename, permanent delete (bypasses Trash), copy / move (local ↔ remote, remote ↔ remote), saving edited text (full upload), compress-to-zip upload, and regular previews (text, Office, images, RAW, SVG, EPUB, audio / video, PDF, read-only archives).
- Remote / SAF archives can be extracted straight into a local folder with **Extract** / **Extract to…** — the cached copy fetched for browsing is used, so no manual download is needed.
- Limitations: no SMB, FTPS, SFTP key login, or cloud storage; single-file uploads / downloads cannot be cancelled and do not resume; remote search matches names only; cache lives in `cache/remote` and can be inspected and cleared in Settings → Tools → Remote cache; SFTP servers that only offer SHA-1 host keys are rejected.

## 9. Pinned Items and Staging Shelf

### 9.1 Pinned Favorites

- Select items and tap **Pin**, or use **More → Pin current folder**.
- Pinned items always stay at the top of the list with a pin badge (top-left badge in grid; a separate group in photo view); unpinning restores normal order.
- The Storage page shows a horizontal **Pinned** strip: tap to open or preview, tap the circle-cross to unpin.
- Works with local, SAF, and network locations; up to 100 items; stale references (deleted files, revoked access) are skipped with a notice.

### 9.2 Shelf

- Select items and tap **Stage** to add them to the shelf without moving the originals; the app reports how many were added and skips duplicates.
- Open from **More → Shelf** or the toolbar action. The bottom sheet shows the count, Clear, and the item list.
- Sheet actions: **Copy here** / **Move here** copies or moves staged items into the current active pane's folder using the task center and conflict handling; remove individual items; clear all; tap an item to jump to or preview it.
- Up to 100 items; stale references are removed or reported.

## 10. Appearance and Personalization

- **Theme**: Follow system / Light / Dark / Gray (a softer dark scheme for long viewing or bright environments).
- **Accent colors**: 10 presets (amber orange, blue, indigo, purple, pink, red, amber, green, teal, graphite) used by selection, progress bars, and primary buttons.
- **Text size**: Small 85% / Standard 100% / Large 115% / Extra large 130%, scaling text only on top of the system font scale.
- **List density**: Compact / Standard / Comfortable, affecting row height, icon size, and grid columns.
- **Thumbnails and default view**: thumbnails can be turned off to save decoding; default view is list, grid, or photos.
- **Background image**:
  - Naiwa edition ships with a built-in wallpaper drawn behind the file list under a paper-colored scrim;
  - Standard edition has no background (plain paper);
  - Both allow choosing a custom image in Settings → Appearance → Background image: copied into private storage (never uploaded), shown only behind the file list, not under the top or bottom bars; change or remove (Restore default on Naiwa); three scrim strengths: Clear 0.32 / Medium 0.48 / Soft 0.70.
- **Top-bar toolbar**: Settings → Browsing → Top-bar toolbar allows up to 4 buttons, defaulting to Search, Bookmarks & recent, Storage, and Refresh; optional New folder, Go to path, Dual-pane, Hidden files, Sort, Shelf, Tasks, Trash, and Settings. **More** always remains.
- **Tablet layout**: tablets can enable dual-pane by default; manual switches are remembered for the session. Wide-screen settings use a left navigation column and right content.
- **Language**: Settings → Appearance → Language offers Follow system / 简体中文 / English. English is an initial adaptation covering the main UI, settings, compression, APK preview, and common preview controls; some deeper panels (archive browsing, remote manager, PDF reader, editor) remain Chinese for now and will be translated gradually.

## 11. Task Center, Trash, and System Integration

- **Background tasks**: copy, move, delete, compress, extract, and share receive run as foreground-service tasks; notifications show progress and allow cancellation; they continue in the background or on a locked screen. Name conflicts suspend the task and ask from any screen.
- **Task panel**: **More → Tasks** shows running and recent tasks, allows cancellation and clearing finished tasks; unfinished tasks noticed at next launch are reported.
- **Trash**: private folder `LxTrash`; restore, permanently delete, or empty it. Network locations and permanent deletes bypass the trash.
- **Split screen / landscape / foldables**: dual panes sit side by side on wide screens and stack on portrait phones; photo grid columns adapt to width.
- **Session restore**: tabs, per-pane back stacks, selection, dual-pane state, and hidden-files toggle are saved and restored after the process is reclaimed.
- **Receiving shares**: files / text shared from other apps go to `下载/LX` through the task center; multiple files and plain text are supported.
- **Open with**: common text, media, and document types are registered so the app appears in the system "Open with" list. When a file is opened in this app from another app, the active pane first navigates to the file's folder (also for `content://` URIs whose real path can be resolved), so closing the preview leaves you right next to the file.
- **Desktop shortcuts**: pin local folders from the long-press menu; shortcut labels include the app name.
- **APK install permission**: used only by the Install button in APK preview; requires allowing "Install unknown apps" before the system installer opens.

## 12. Settings Quick Reference

- **Appearance**: theme mode, accent color, background image, text size, list density, language.
- **Browsing**: default view, show hidden files, show thumbnails, show folder sizes (off by default), dual pane by default on tablets, top-bar toolbar.
- **Tools**: PDF reader, full-disk index (status / rebuild), authorized folders, network locations.
- **About**: version info, release notes, open-source licenses (upstream Arke AGPL-3.0, etc.).

## 13. Data, Permissions, and Privacy

- **Permissions**:
  - `MANAGE_EXTERNAL_STORAGE` (Android 11+ All files access) for internal storage and SD cards;
  - `READ/WRITE_EXTERNAL_STORAGE` (Android 8–10);
  - `INTERNET`: only used when you open network locations or run remote operations;
  - foreground service (`FOREGROUND_SERVICE` / `DATA_SYNC`) and notifications (permission needed on Android 13+) for the task center;
  - `REQUEST_INSTALL_PACKAGES` only for invoking the system installer from APK preview;
  - WorkManager merges `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, and `RECEIVE_BOOT_COMPLETED`.
- **Data locations**: settings, bookmarks, recents, session, index, thumbnail cache, trash (`LxTrash`), backgrounds, remote connections (`arke_remotes`), and encrypted passwords (Android Keystore) live in app-private storage and are removed on uninstall; network download cache lives in `cache/remote`.
- **Privacy**: no telemetry, no ads; the app does not access the network unless you use remote features; sharing / opening uses system Intents.

## 14. Known Limitations and FAQ

### 14.1 Known Limitations

- **Upgrading**: builds up to 0.16.1 (`com.arke.android`) must be uninstalled first (data is not migrated). Standard edition uses `com.lx.manager.standard` and can coexist with Naiwa; Naiwa keeps `com.lx.manager` and upgrades in place from 0.17.0 onward. Debug and release signatures are not interchangeable.
- **Archives**: no RAR creation, encrypted RAR, RAR7 codecs, or some RAR4 VM filters; in-archive editing is zip-only (atomic whole-archive rewrite, slower for big files), with no 7z/tar/RAR editing or edit undo; 7Z creation has no passwords, TAR formats support neither encryption nor splitting; whole-archive extraction skips existing files (Extract selected renames duplicates to `name (1).ext` instead); no in-archive image thumbnails, streaming listings, or incremental zip updates; listings cap at 20,000 entries and inner-file previews at 128 MB.
- **Network**: SFTP (password login), WebDAV (HTTPS/HTTP), and FTP only — no SMB, FTPS, SFTP key login, or cloud drives. A single file upload/download cannot be cancelled mid-stream (tasks can skip remaining files), progress is reported per file, and transfers do not resume. Remote deletion is permanent (bypasses Trash); remote archives are read-only (they can be extracted to local storage from the cached copy, but editing requires downloading first); SFTP servers offering only SHA-1 host keys cannot be connected to; remote search matches names only.
- **Previews**: EPUB shows its cover only; legacy binary Office (.doc/.xls/.ppt) is not parsed; PDF (including Qingyue) has no text selection or full-text search, and Qingyue lacks internal-link navigation; RAW shows the embedded JPEG only; SVG is static; video uses system decoders and shows error codes for unsupported codecs.
- **Editor**: no multi-tab or hex editing, and files over 4 MB are not opened (syntax highlighting turns off above 120,000 characters or 4,000 tokens); legacy code pages (Big5, Shift-JIS, etc.) are unsupported; find/replace has no all-matches highlight (regex times out at 600 ms and returns up to 2,000 matches); undo/redo lasts only while the editor page is open (up to 100 steps / 400,000 characters), and unsaved edits are lost if the process is killed.
- **Interface and language**: interface strings, operation results, task notifications, previews, and the editor are covered in English (the version-history text in About remains in Chinese); on an English system the first frame may briefly show Chinese; text-size scaling affects text only, and 130% may ellipsize fixed-height bars; density and text size do not affect image, PDF, or video display sizes.
- **Folder sizes**: off by default; measuring large folders on first entry can be slow; network locations are skipped.
- **APK**: viewing and installing only — no decompiling, repackaging, signing, or modifying; component lists show up to 120 names per category.
- **Indexing and search**: the global index covers local volumes only (not SAF or network locations) up to 300,000 items and does not support `content:` searches (use **Include subfolders** in a local folder for content search); recursive search returns up to 500 hits from at most 200,000 scanned entries; SAF and network locations lack fuzzy ranking; background indexing can be delayed by battery saving and Doze.
- **Background tasks**: tasks run one at a time and do not resume after the app is force-stopped or killed (interrupted tasks are reported on next launch); tasks waiting for a filename-conflict decision keep the queue occupied.
- **Storage and system limits**: `Android/data` and `Android/obb` remain unreadable even with All Files Access; SAF folders cannot be pinned to the home screen; SAF archives over 64 MB cannot be browsed directly; external `content://` directory URIs open directly only when their local path can be resolved; session restore brings back tabs, paths, selection, dual-pane, and hidden-file state only (not search state, dialogs, or previews); checksum and folder size calculations can take time on large folders.

### 14.2 FAQ

- **What is the difference between Naiwa and LX Manager (Standard)?** Same features and Rust core, different appearance (mascot icon and default wallpaper vs classic orange-red colors and red folder icons). They have different package IDs, share one signing certificate, can be installed side by side without affecting each other's data, and most people only need one.
- **Where do deleted files go? Can I get them back?** Local and SAF files go to the in-app Trash: tap **Undo** on the snackbar right after deleting, or restore them later from **More → Trash**. Deletion on network locations is permanent and bypasses Trash, with a separate confirmation before deleting.
- **Will my settings and Trash survive an update?** Installing a release APK with the same signature on top (via `adb install -r` or the system installer) keeps settings, bookmarks, tabs, Trash, and index caches. Debug and release builds have different signatures and cannot overwrite one another.
- **Will uninstalling delete my files?** Files you created, extracted, or downloaded in storage are untouched, but data inside the app's private directory — settings, bookmarks, search history, index caches, and the **in-app Trash** — is removed. Restore anything you still want from Trash before uninstalling.

## 15. Licenses and Credits

- Released under **AGPL-3.0-only**. Upstream [Koimsurai/Arke](https://github.com/Koimsurai/Arke) core and UI assets retain their licenses and attribution; see `NOTICE`, `THIRD_PARTY_NOTICES.md`, and `LICENSE` in the repository.
- The Qingyue PDF reader is adapted from [sslongxx/qingyue](https://github.com/sslongxx/qingyue) (MIT).
- Repository: <https://github.com/sslongxx/AAA-Naiwa-Manager>; please report issues there.
