# 更新日志

本项目的显著变更记录在此文件中。格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，
版本号遵循语义化版本（`0.x` 阶段 API 与界面仍可能变化）。

## [0.24.0] — 2027-01-01

文件操作的收尾打磨：撤销可以连续用（最多 20 步），并且不再只能点提示条；属性页多了 MD5 / SHA-1，和一个粘贴即对比的校验框。

### 新增
- **多步撤销**（`BrowserViewModel.undoStack`、`pushUndo` / `undoLast`）：撤销栈保留最近 20 步（删除进回收站、重命名、新建文件夹 / 文件、粘贴、压缩），新操作不再清掉之前的步骤。提示条上的「撤销」撤完一步后若还有更早的步骤会继续出现；「更多」菜单顶部新增「撤销上一步」，右侧显示剩余步数，提示条消失后也能撤。没有重做。
- **校验和对比**（`FileInspect.checksums`、`ChecksumMatch`、属性页）：一次读取同时算出 MD5、SHA-1、SHA-256；下方输入框粘贴校验值（忽略大小写与空格，按 32 / 40 / 64 位判断算法），当场显示与哪一项一致或不一致。新增 `ChecksumMatchTest`（4 项）。

### 文档与文案
- 使用指南（中英）更新「属性」「撤销」两节；界面英文条目补 8 条，覆盖率 1120/1120；版本号 `0.24.0`（versionCode 54）。

## [0.23.0] — 2027-01-01

双栏与系统打开体验补齐：双栏内嵌压缩包浏览、外部「用本应用打开」后回到文件所在目录，另补「新建文件」。

### 新增
- **双栏内打开压缩包 + 解压到另一栏**（`PaneUiState.archiveEntry`、`BrowserViewModel.openArchiveInPane` / `closePaneArchive`、`PaneHost`、`ArchiveScreen.extractPeer`）：双栏模式下从某一栏打开压缩包，压缩包就在**这一栏内**打开浏览（与 MT 双窗口一致），两栏都保留，另一栏继续显示它原来的文件夹并作为解压目标；关闭压缩包（左上角返回或系统返回）后回到原文件夹。内嵌时顶栏提供「解压到另一栏」解整包，包内多选后底栏提供「解压到另一栏」只解所选，直接解压到另一栏当前文件夹（另一栏为本地文件夹时）；另一栏在压缩包内或非本地位置时不显示该入口。包内文件预览仍走全屏预览，关闭后回到压缩包所在栏；单栏模式下保持原有整页压缩包预览。返回键、搜索、切换目录与退出双栏时会正确清理或收起内嵌压缩包状态。
- **外部打开后定位到文件所在目录**（`core/intent/ContentPath.kt`、`BrowserSystemBridge.openLocalFile` / `openContentUri`）：从其他应用「用本应用打开」文件时，先把当前栏切到该文件所在目录再弹出预览，关闭预览后直接停在这个目录并看到文件。`content://` 地址会先尝试还原真实路径：支持文档提供方的 `primary:` / `<卷 UUID>:` / `raw:` / `home:` 文档 ID，以及 MediaStore 的 `_data` 列；能还原时按本机文件打开（目录则直接进入），还原不了仍按内容 URI 只读预览。
- **新建文件**：`Storage.createFile`、菜单「新建文件」与输入框（默认 `新建文件.txt`）、后台任务提示与撤销（`UndoOp.CreateFile`）。SAF 与网络位置同样可用。
- 新增 `ContentPathTest`（文档 ID 解析、raw / home、非法路径与路径穿越拒绝）。

### 文档与文案
- 使用指南（中英）补充双栏压缩包、新建文件、外部打开定位说明；已知限制中「外部 content:// 文件夹不能直接打开」更新为「可还原路径时直接打开」。
- 界面英文条目补 6 条，覆盖率继续保持全覆盖；版本号 `0.23.0`（versionCode 53）。

## [0.22.2] — 2027-01-01

新增搜索快捷方式：长按应用图标一键进全盘搜索，或把搜索（含当前关键词 / 条件）固定到桌面。

### 新增
- **长按桌面图标 →「全盘搜索」**（动态快捷方式，`ShortcutManagerCompat.setDynamicShortcuts`）：一点直接打开全局搜索，无需先进首页再开搜索；菜单文案跟随界面语言（中英文切换时自动更新）。
- **把搜索固定到桌面**（`core/intent/SearchShortcut.kt`，复用文件夹快捷方式的 `ShortcutManagerCompat.requestPinShortcut` 机制）：
  - 「更多」菜单新增「固定全盘搜索到桌面」：生成空白全盘搜索入口；
  - 搜索打开且关键词 / 条件非空时，「更多」菜单还会出现「固定当前搜索到桌面」：生成的图标一点就直接按该关键词或条件（如 `size:>10mb`）搜索；
  - 快捷方式通过自定义 action + `arke://search?query=…` 启动，不同关键词对应不同快捷方式 id，重复固定同一搜索只会更新而不会堆叠；桌面（launcher）不支持固定时给出提示。
- **入口体验细节**：快捷方式进入会清空旧搜索状态（多选、上一轮搜索统计等）并直接走全盘搜索；同时收起设置 / 任务 / 回收站 / 预览 / 编辑器 / 分类页等覆盖层，保证搜索页一定在最前面。
- 新增 `SearchShortcutTest`（query 规整与快捷方式 id 稳定性 / 区分度）；新增两条英文条目。版本号 `0.22.2`（versionCode 52）。

## [0.22.1] — 2027-01-01

全盘搜索优化：条件写法容错（修复 `size: > 10mb` 命中 0 项）、无结果页可点掉条件、大小 / 时间预设芯片。

### 新增与修复
- **条件写法容错**（`core/files/SearchQuery.kt`）：全盘搜索、递归搜索与当前目录筛选共用新的查询规范化——冒号后带空格（`size: > 10mb`）、比较符前后带空格（`size:> 10mb`）、数字与单位分开（`10 mb`）、省略冒号（`size > 10mb`）以及全角冒号 / 空格都能识别，规范化后交给内核；未知的 `foo:bar`（如网址）与普通关键词保持原样，`file:` / `folder:` 不吃后面的词。修复此前 `size: > 10mb` 被当成普通关键词导致「命中 0 项」的问题。
- **搜索无结果页升级**：区分「纯条件查询」与「带关键词的查询」；把查询里的条件词列成可点掉的芯片，可逐个移除或一键「清空条件」；条件写到一半（`size:`、`size:>`）提示还没写完；索引仍在建立时说明结果可能不全。
- **大小 / 时间预设芯片**：搜索栏在「包含子文件夹」后新增「大小」（空文件 / 大于 1 MB / 10 MB / 100 MB / 1 GB）与「时间」（今天 / 昨天 / 本周 / 本月 / 今年）两个下拉芯片，选一项即写入条件、再点取消，同类条件互斥替换。
- **结果行显示文件大小**；修复类型芯片文案在切换语言后不更新（顶层 `val` 固化了 `tr()` 结果）。
- 单测：`SearchQueryTest` 新增 4 组用例（空格 / 全角规范化、未知词与布尔条件保持原样、条件与名称词拆分、半截条件识别）；Rust 新增 `index::tests::filter_only_queries_match` 验证纯条件查询在索引上可用（`size:>1kb`、`ext:pdf`、`folder:`，两个索引测试串行加锁）。
- 英文条目新增 15 条，界面文案覆盖率保持 1095/1095；版本号 `0.22.1`（versionCode 51）。

## [0.22.0] — 2027-01-01

压缩包与网络位置补深：包内搜索、勾选解压（部分解压）、远程 / SAF 压缩包直接解压到本机，以及远程缓存管理。

### 新增
- **压缩包内搜索**（`ui/preview/ArchiveScreen.kt`、`core/files/ArchiveListing.kt`）：顶栏放大镜展开搜索框，在全包已读条目中按文件名搜索（忽略大小写，最多 200 条）；点文件直接预览、点目录跳到所在位置。
- **包内多选与「解压所选」**（部分解压）：长按条目进入多选，底部选区栏「解压所选」→ 选择目标本机目录；选中的目录自动展开为其下全部子文件，按包内相对路径写出，同名文件自动改名为「名字 (1).扩展名」不覆盖；走任务中心，逐项进度、可取消（`TaskOperations.extractPicked`）；加密包先提示密码。
- **远程 / SAF 压缩包直接解压到本机**：浏览远程或 SAF 压缩包时已生成的缓存副本可直接用于「解压 / 解压到…」——选择本机目录即可（在该目录建包名文件夹后解压），不再要求先手动下载整包。
- **远程缓存管理**（`core/remote/RemoteClient.kt`、设置 → 工具）：新增「远程缓存」条目，显示 `cache/remote` 占用大小并可一键清理（下载缓存与上传临时文件；连接配置与密码不受影响）。
- 英文条目补 12 条（搜索 / 解压所选 / 远程缓存相关），界面文案覆盖率保持 100%；`ArchiveListingTest` 新增 3 项单测（包内搜索、勾选展开、加密标记保留）。
- 版本号 `0.22.0`（versionCode 50）。

### 说明 / 仍留待后续
- SFTP 密钥登录与 SMB 受上游 `arke-remote` 限制（目前仅密码登录与三种协议），本轮未做；
- 包内图片缩略图、流式目录边读边显示、zip 条目增量更新、RAR 加密仍在路线图。

## [0.21.8] — 2027-01-01

英文适配第二阶段：界面文案基本全覆盖，英文用户可全程流畅使用。

### 变更
- **文案覆盖面大幅扩展**（`core/i18n/UiText.kt`）：新增约 545 条英文条目，覆盖此前完全未适配的区域——任务中心与通知、复制/移动/删除/压缩/解压/撤销的全部结果消息、同名冲突对话框、批量重命名、属性与统计、回收站、暂存架、网络位置（连接表单 / 主机指纹 / 明文警告）、全盘搜索与筛选面板、压缩包浏览页全部操作、PDF 阅读器（轻阅版）全部控件、文本编辑器与查找替换、图片 / RAW / SVG / 视频 / 音频 / PDF / EPUB / APK 预览的错误与状态文案、SD 卡热插拔提示、桌面快捷方式、系统分享接收等。
- **新增 `trF()` 模板翻译**（`core/i18n/UiText.kt`）：带数字 / 名称插值的消息改为 `%1$s` 占位模板 + `String.format`，统计、任务标题、通知等 250 余条动态消息可完整翻译；枚举显示名（主题、强调色、字号、密度、排序、视图、工具栏动作等）改为在使用处翻译，切换语言即时生效。
- **已知保留**：关于页的版本历史长文（0.9.x–0.21.x 更新说明）仍为中文存档；两份使用指南与欢迎示例本就是独立的中英文件，不受影响。
- **切换语言即时刷新缓存文案**（`ui/ArkeApp.kt`、`BrowserViewModel.kt`、`BrowserIndex.kt`）：切换语言后自动重列各栏目录并同步标签页标题、存储卡卷名、索引覆盖范围标签——此前这些位置名是切语言前算好缓存的，会残留中文。
- **应用名英文化**：新增英文应用名资源（奶蛙版 `AAA Naiwa Manager`、标准版 `LX Manager`），Android 13+ 切换应用内语言时同步写入系统「应用语言」，桌面图标名称跟随变化；关于页、通知标题等应用内展示同步跟随界面语言。
- **随包说明文档自动刷新**（`ui/browser/BrowserViewModel.kt`、`core/prefs/AppSettings.kt`）：应用专属目录里的 `使用指南.md` / `User Guide.md` / `欢迎使用.md` 改为按内容哈希判断——未改动过的文档在升级后自动更新为最新版（修复升级后仍显示旧版本号的问题），用户改过的保留原样，删除过的不会自动恢复。
- **指南与 README 补充新功能**：中英使用指南新增「左侧抽屉与分类直达」一节并更新顶栏面包屑、路径跳转的描述；README 功能清单同步补充抽屉 / 分类页 / 英文界面条目。
- 版本号 `0.21.8`（versionCode 49）。

## [0.21.7] — 2027-01-01

按真机截图反馈修正抽屉细节：容量数据不再误导、伪项与重复入口清理、图标统一线框风格、底部工具栏固定。

### 修复与调整
- **存储卡只放真实物理卷**（内部存储与可移除 SD/USB）：过滤掉「添加网络位置」动作伪项（动作入口统一在底部固定栏）；「应用专属目录」与内部存储同属一个分区，不再给它显示和内部存储一样的容量条，改为卡片下方普通行。
- **已保存的网络位置单独成组**：SFTP / WebDAV / FTP 连接在抽屉里显示为「网络位置」组（地球线框图标），点击进入远程目录；无连接时不显示该组。
- **底部工具栏固定吸底**：网络位置 / 回收站 / 任务 / 设置四项改为图标+小字固定在抽屉底部，上半部分独立滚动——横屏下也不会被挤出屏幕。
- **分类图标统一为线性风格并着色区分**：新增 `ic_arke_cat_doc/image/video/audio/apk/link` 六个 1.3px 描边圆角图标，替换原来的橙色实心块图标；每类配专属色（图片粉、视频紫、音频琥珀、文档蓝、安装包绿、压缩包灰蓝、最近文件青灰、下载主题色）。
- 版本号 `0.21.7`（versionCode 48）。

## [0.21.6] — 2027-01-01

分类页重做与抽屉升级：分类页从「骨架」长成「门面」，批量操作与页内过滤补齐；抽屉加存储容量卡与常用功能聚合。

### 新增
- **批量操作参数化**（`ui/browser/BrowserFiles.kt`）：删除 / 压缩 / 标记剪贴板从「绑定当前栏选择态」重构为「可接收任意条目列表」（`deleteEntries` / `compressEntries` / `markClipboardEntries`），分类页多选与浏览器多选共用同一套任务与对话框；解压目标目录在当前栏不在本机文件夹上时回退到压缩包所在目录。
- **分类页重做**（`ui/browser/Categories.kt`）：图片 / 视频分类改用照片瀑布流（复用 `PhotoGrid` 的分月分组与缩略图）；全部分类页支持长按多选与滑动范围多选，底部选区栏提供复制 / 移动（进剪贴板）/ 重命名 / 属性 / 删除 / 分享 / 用其他应用打开 / 解压 / 压缩；顶部按来源目录的二级过滤 chips（出现次数前 5 的目录）；「最近文件」按 今天 / 昨天 / 本周 / 更早 分组；多选时顶栏变为「已选 N 项 + 全选」，返回键先退出多选再退出页面。
- **抽屉升级**：顶部存储卡显示各卷容量条、百分比与「已用 / 剩余」（StatFs 读取，失败自动隐藏容量条，超 90% 变警示色）；底部新增网络位置 / 回收站 / 任务 / 设置快捷入口，「更多」菜单里的对应动作不减。
- **双栏标题条换面包屑**：每栏标题条的小字换成小号面包屑（逐段可点跳转该栏并激活），与单栏顶栏一致；存储位置页回退两行显示。
- 版本号 `0.21.6`（versionCode 47）。

## [0.21.5] — 2027-01-01

布局优化：MT 式左侧抽屉（分类直达）与顶栏面包屑导航。抽屉方向来自 0.22.0 的真机试用反馈（封存于 `wip/0.22.0-drawer` 分支），本次只摘回导航部分，应用内更新检查等其余内容仍在封存分支中。

### 新增
- **左侧抽屉（MT 式）**（`ui/browser/Categories.kt`、`BrowserScreen.kt`）：存储位置页顶栏左上角或左缘手势呼出；抽屉列出存储卷（内部存储 / SD 卡 / 应用专属目录）、分类直达（文档 / 图片 / 视频 / 音频 / 压缩包 / 安装包 / 最近文件，顺序对齐 MT）与下载。分类基于全盘索引的 `ext:` / `file:` 查询（Rust 零改动；「最近文件」就是 `file:` 一个条件，利用索引对只带过滤器查询默认按修改时间从新到旧排列），全屏分类页显示命中数与已索引条数、可刷新；索引未就绪时说明原因并提供「打开全盘搜索」入口。选中后自动收起抽屉，标签页与双栏模式不受影响。
- **顶栏面包屑导航**（`BrowserChrome.kt`、`BrowserViewModel.kt`）：单栏浏览时顶栏原来的「名称 + 路径」两行小字换成一行面包屑（卷根 › … › 当前目录），逐段可点直接跳转，跳转自动带上完整层级栈（返回键可逐级向上）；本地、SAF 与网络位置都能展开；点段与段之间的空白处仍呼出「跳转路径」对话框。存储位置页保留原标题与路径显示，双栏每栏标题条不变。
- 版本号 `0.21.5`（versionCode 46）。

## [0.21.4] — 2026-12-31

按外部用户反馈（Release v0.21.2 评论区）补充压缩包操作入口，两个版本同步。

### 新增
- **压缩包页「解压」浮动按钮**（`ui/preview/ArchiveScreen.kt`）：右下角 Extended FAB，一键把整个压缩包解压到所在目录（走任务中心，可取消 / 撤销）；压缩包未就绪、远程 / SAF 位置不显示。
- **「用其他应用打开」**：压缩包内文件的行菜单新增该项（提取到应用缓存后经 FileProvider 交给系统选择器，替代原来的仅重命名 / 删除）；所有预览页顶栏新增 open_with 按钮，本机 / SAF / 网络位置 / 压缩包内文件都可交给外部应用打开。
- **多选栏「解压」与解压选项对话框**（`ui/browser/SelectionBar.kt`、`ExtractOptionsDialog.kt`、`BrowserFiles.kt`、`TaskOperations.kt`）：选中压缩包（本机）时底部功能栏出现「解压」；对话框提供「解压到当前目录 / 解压到文件夹…（可改名）」「解压到另一窗口路径（双栏且另一栏在本机时）」「解压后删除源文件（移入回收站，可恢复）」；多选时逐个解压并汇总结果，单个失败不影响其余。
- 版本号 `0.21.4`（versionCode 45）。

## [0.21.2] — 2026-12-31

把使用指南随应用放到应用专属目录，并清理指南中的敏感信息。

### 变更
- **使用指南随机释放到应用专属目录**（`ui/browser/BrowserViewModel.kt`、`core/prefs/AppSettings.kt`）：启动时在应用专属目录 `LX/` 写入 `使用指南.md`（中文）与 `User Guide.md`（英文），和 `欢迎使用.md` 放在一起；首次启动与从旧版本升级都会补齐。用 `arke_settings` 的 `guide_seeded` 标记只写一次，用户删除后不会再次出现；已存在的同名文件不覆盖。
- **去除指南中的内部信息**（`docs/USER_GUIDE.md`、`docs/USER_GUIDE.en.md`、应用内 `assets/guide/` 两份）：删除签名证书主题里的密钥标识（`CN=…`），改为中性的「两版共用同一签名证书，可互相覆盖安装」描述。
- 欢迎示例补充了使用指南在应用专属目录中的位置说明；关于页、README、使用指南版本统一到 0.21.2（versionCode 42）。
- **结构与文档整理**：README / README.en 技术架构区块更新为 `com.lx.manager` 包路径、补充 i18n / 压缩创建 / 背景图 / 置顶暂存架等模块，JNI 符号数更正为 41；`THIRD_PARTY_NOTICES.md` 的 PDF 阅读器路径同步为新包名；`docs/{mt-comparison,archive-comparison,ui-parity}.md` 基线刷新到 0.21.2，补记 0.20–0.21 的双版本、预览覆盖层修复、APK 预览、压缩创建与英文适配进展；使用指南补充应用专属目录内三份文件的说明；移除 `ApkPreview` 中弃用的 `LocalLifecycleOwner` 引用。

## [0.21.1] — 2026-12-31

修复 0.20.1 改为覆盖层预览后，Markdown 与 PDF 等预览页面无法正常滑动且明显卡顿的问题。

### 修复
- **覆盖层不再拦截触摸**（`ui/ArkeApp.kt`）：`ModalLayer` 原先在 `PointerEventPass.Final` 无条件 `consume()` 所有指针事件；AndroidView（WebView、PDF 视图）的互操作过滤器在同一 pass 看到事件已被消费，会向内嵌视图发送 `ACTION_CANCEL`，滚动刚起步就被取消，表现为「滑不动、很卡」。现已移除该触摸消费。
- **预览打开时挂起下层浏览器**（`ui/ArkeApp.kt`）：不再只靠触摸消费挡住下层，而是用 `Modifier.layout` 把浏览器置为「已测量但不放置」：保留组合与列表滚动状态，但不绘制、不参与命中测试，避免下层列表在预览滚动时持续重绘拖慢 GPU，也防止 AndroidView 因 `shareWithSiblings` 把触摸传递给下层。
- **WebView 不再在每次重组时重载**（`ui/preview/PreviewScreen.kt`、`ui/settings/GuideDialog.kt`）：`AndroidView.update` 改为仅当 HTML 内容变化（对比 `tag`）时才 `loadDataWithBaseURL`，并在 `onRelease` 中停止加载与销毁 WebView；此前任何状态更新都会重载整页，导致滚动位置回到顶部并反复重排。
- **PDF 视图减少无谓重绘**（`ui/preview/pdf/PdfZoomScrollView.kt`）：`setFastBarInset` 改为幂等，值未变时不 `invalidate`。
- 版本号 `0.21.1`（versionCode 41）；功能与 0.21.0 相同。

## [0.21.0] — 2026-12-31

功能扩展版：文件夹大小显示、APK 查看与安装、压缩创建/解析深化（多格式、加密、分卷）、ABI 分包、初步英文界面与独立中英使用指南。

### 新增
- **文件夹大小显示**（默认关闭）：设置 → 浏览 → 「显示文件夹大小」。开启后列表 / 网格中的文件夹异步统计总大小（最多 20 万项），按「路径 + 修改时间」缓存，显示「正在计算…」后替换为实际大小；网络位置跳过，不改默认性能表现。
- **APK 查看与安装**：新增 `FileKind.APK` 与 `ApkPreview`。解析并显示应用图标、名称、包名、版本名 / 版本号、最低 / 目标 SDK、大小、签名者数量与证书 SHA-256、权限列表、Activity / Service / Receiver / Provider 组件（每类最多 120 项）。「安装」调用系统安装器（`REQUEST_INSTALL_PACKAGES`，未授权时跳转「安装未知应用」设置并回前台刷新）；「用其他应用打开」交给其他应用。不做反编译、重打包与签名。
- **压缩包创建深化**：多选「压缩」打开设置对话框，可选 ZIP / 7Z / TAR / TAR.GZ / TAR.XZ / TAR.BZ2、填写名称、ZIP 可选 AES-256 密码、ZIP / 7Z 可选 10 / 50 / 100 / 500 MB 分卷（生成 `.001`、`.002`…）。Rust 新增 `archive_create` 模块与 3 个 JNI 接口（`nativeArchiveCreate` / `Cancel` / `Progress`），支持进度轮询与取消清理临时文件 / 半成品分卷；本机路径走 Rust，SAF / 网络位置仍支持普通 ZIP 流式创建。完成后可撤销删除生成的压缩包或全部分卷。
- **压缩包解析深化**：验证并支持读取新创建的分卷 ZIP / 7Z（打开 `.001` 即可浏览、解压与单文件提取）、AES 加密 ZIP 与各 TAR 变体；保留原有 zip / 7z / RAR / tar 系列与密码流程。
- **ABI 分包**：Gradle `splits.abi` 按 `arm64-v8a` / `x86_64` 分别产出 APK（两版本 × 两 ABI 共四个安装包），单个 APK 不再包含两份原生库。
- **语言设置与初步英文**：新增 `AppLanguage` 设置（跟随系统 / 简体中文 / English）与轻量 `UiLang` / `tr()` 映射表（245 条）。英文覆盖主界面、设置、压缩、APK 预览与常用预览控件；部分深层面板后续补齐，未收录文案回退中文。
- **使用指南**：新增独立的中英双语详细文档 `docs/USER_GUIDE.md` 与 `docs/USER_GUIDE.en.md`（按总览 → 常用 → 进阶编排），并内置于应用 `assets/guide/`，关于页新增「使用指南」入口全屏阅读。
- 新增单测：`ArchiveCreatorTest`（文件名清理与格式能力）、`UiTextTest`（中英切换与回退）；`FileKindsTest` 将 `.apk` 更新为 `FileKind.APK`。

### 变更
- 关于页、欢迎示例、README / README.en、使用指南版本号统一 0.21.0（versionCode 40）；JNI 函数 38 → 41。
- 依赖：桥接层新增/转为正式依赖 `zip`（aes-crypto）、`flate2`、`sevenz-rust2`（compress）。

### 验证
- Rust 单测 43 项通过（新增 6 项：ZIP 创建读取、AES 加密密码校验、分卷 ZIP、7Z / 分卷 7Z、TAR 四格式、非法组合拒绝）。
- Kotlin 单测 120 项 × 两个风味通过；两个风味 × 两个 ABI 的 Release 构建成功，JNI 符号 41 个。

## [0.20.1] — 2026-12-31

修复外部用户反馈（Issue #1）中的三个 Bug，两个版本同步更新。

### 修复
- **关闭文件预览后列表跳回顶部**（`ui/ArkeApp.kt`）：预览与编辑器不再替换整个浏览器页面，而是作为覆盖层显示在仍保持组合的 `BrowserScreen` 之上，并用全屏触摸拦截层避免点透到下层列表。关闭预览后 `LazyColumn` 的滚动位置、展开状态与选择上下文都保留；进入编辑器再返回同样不丢位置。
- **音乐预览无法拖动进度条**（`ui/preview/MediaPreviews.kt`）：原来只画了不可交互的 `LinearProgressIndicator`。现改为 Material3 `Slider`：拖动时暂停位置轮询并实时预览目标时间，松手调用 `MediaPlayer.seekTo()`；播放/暂停与播完重播逻辑一并适配。视频预览也使用同一套可拖动进度条。
- **MP4 视频预览**（`ui/preview/MediaPreviews.kt`）：由 `VideoView + MediaController` 改为 `TextureView + MediaPlayer` 在 Compose 内播放，避免 SurfaceView 在部分新系统 / 定制 ROM 上的层级与显示问题；按视频宽高比居中缩放不变形，自动播放，底部提供播放/暂停、进度条与时间，失败时显示明确的 `what/extra` 错误码，便于继续定位个别编码问题。
- **关于页 / 欢迎示例**：补充 0.20.1 更新说明。

### 验证
- Kotlin 单测 117 项 × 两个风味全部通过；Rust 37 项通过。
- 两个风味 Debug / Release 构建成功，v1 + v2 + v3 签名校验通过。

## [0.20.0] — 2026-12-31

拆分为两个可同时安装的版本：**奶蛙版（AAA奶蛙管理器）** 与 **标准版（LX管理器）**，功能与内核完全一致，每次发版编译两个安装包。

### 新增
- **两个产品风味**（`app/build.gradle.kts` 的 `flavorDimensions "edition"`）：
  - `naiwa`（奶蛙版）：保留 `com.lx.manager`，现有用户可直接覆盖升级；奶蛙图标与内置默认背景。
  - `standard`（标准版，LX管理器）：新包名 `com.lx.manager.standard`，可与奶蛙版同时安装、数据独立；无默认背景，默认旧版橙红配色 `#C2410C`，恢复旧版红色文件夹启动图标（`src/standard/res/drawable/ic_launcher_foreground.xml` + `#C2410C`）。
  - 同一张签名证书，两个版本共用同一份原生库；版本号统一 `0.20.0`（versionCode 38）。
- **品牌差异层**（`src/{naiwa,standard}/java/com/lx/manager/core/Branding.kt`）：应用名、版本标签、是否有默认背景按风味切换；关于页、设置页、任务通知、桌面快捷方式、存储位置兜底名称全部改用 `Branding.APP_NAME`。
- **标准版背景行为**：`rememberWallpaper` 在标准版不再回退到内置背景图（依然支持自选背景图、三档遮罩与移除）；设置页背景卡片按是否内置默认图切换标题、按钮文案与说明。
- **内核文案中性化**：`nativeVersion()` 改为「内核 0.3.0 · 上游 Arke @ a49b6f81」，预览页页眉改为「内核 0.3.0」，不再带奶蛙品牌，两个版本共用；重编 `arm64-v8a` / `x86_64` 原生库。
- **欢迎示例**：`欢迎使用.md` 按风味拆分为奶蛙版与标准版两份，标准版为正式口径并说明两个版本的区别；`seedSamples` 逻辑不变（各自从 assets 读取）。
- 构建命令更新：`assembleNaiwaDebug/Release`、`assembleStandardDebug/Release`、`testNaiwaDebugUnitTest` / `testStandardDebugUnitTest`；CI 改为同时运行两个风味的单测。

### 升级与共存
- 奶蛙版：包名与签名不变，0.17.0 及之后的版本可直接覆盖升级至 0.20.0。
- 标准版：全新包名 `com.lx.manager.standard`，安装后与奶蛙版并存，各自保存设置与数据。
- 版本号 `0.20.0`（versionCode 38）；Kotlin 单测 117 项、Rust 单测 37 项均通过（在两个风味下各运行一遍）。

## [0.19.0] — 2026-12-31

升级上游 Arke 内核依赖：`5336b7c2`（0.14.0+3，2026-12-19）→ v0.15.2（`a49b6f81`，2026-12-28），并重编两个 ABI 的原生库。

### 上游内核带来的修复
- **搜索**：PDF 内容搜索补充读取字体的 ToUnicode 映射；内容搜索不再跳过大文本文件与长 PDF，并统计未搜索文件；「代码」类型筛选覆盖 notebook、项目文件、构建配置及更多脚本类型；搜索中不再因索引重建反复重来。
- **预览**：长 Markdown 全文渲染不再截断；压缩包内长文本预览完整；JPEG XL 透明背景与 DNG 缩略图修复。RAW 内嵌预览现在可能是未压缩 TIFF，Android 端只解码 JPEG，TIFF 会在预览页提示无法解码。
- **压缩包**：zip 加密包密码额外尝试系统代码页；RAR 损坏 / 缺文件报错更准确；解压与粘贴并发时的路径冲突修复；RAR 保护与校验错误区分。
- **网络位置**：FTP 大目录完整列出、FTP 只读授权与时间解析修复；WebDAV 只补斜杠的重定向；SFTP 服务器只提供 RSA 主机密钥时给出明确结果；网络复制保留修改时间。
- 桌面端 0.15 新增的标签、工作区、收藏夹分组等界面功能属于桌面应用层，不在本次依赖升级范围内，后续按移动端交互另行评估。

### 桥接适配（`rust/arke-android-bridge`）
- `archive.rs`：`ExtractOptions` 新增 `taken: None`（两处解压调用）。
- `index.rs`：`IndexOptions` 补齐 `defaults`（Android 用空的 `DefaultExclusions`，不套用 Windows 系统目录规则）、`private_bytes`、`searches`。
- `formats.rs`：`RawPreview.jpeg` → `picture`。
- `remote.rs`：`download_file` 增加修改时间参数（传 `None`）；新增 `RemoteError::OldHostKey` 映射（提示「只支持已过时的 SHA-1 主机密钥」，错误码 `old_host_key`）。
- `lib.rs`：`ARKE_REV` 更新为 `a49b6f81`。
- **Android 编译兼容**：v0.15.2 的 `arke-core` 只在 `target_os = "linux"` 下声明 `libc`，而 Android 同属 unix，`vcs/sqlite.rs` 的 `dlopen` 分支会因缺少 `libc` 编译失败。`scripts/build-rust.sh` 在交叉编译前为本机 cargo 缓存中的固定提交 Cargo.toml 追加 `[target.'cfg(target_os = "android")'.dependencies] libc.workspace = true`（不改上游仓库，上游修复后可删）。

### 构建与验证
- Rust 单测 36 项通过；`arm64-v8a` / `x86_64` 两份 `libarke_android.so` 均导出 38 个 `com.lx.manager` 前缀 JNI 符号，0 个旧符号。
- 欢迎示例 `欢迎使用.md` 扩充为完整使用指南（首次启动 / 浏览 / 选择与操作 / 置顶与暂存架 / 搜索 / 预览与编辑 / 压缩包 / 网络位置 / 外观 / 数据与限制）；预览页与关于页中残留的「Arke Android 毛坯」旧称谓替换为「AAA奶蛙管理器 内核」。
- 新增 `renders_long_markdown_to_the_end` 测试确认长 Markdown 通过桥接层完整渲染；`maps_errors_to_stable_codes` 补充 `old_host_key` 断言。Rust 单测 37 项、Kotlin 单测 117 项通过。

## [0.18.3] — 2026-12-26

发布包签名方案升级，功能与 0.18.2 相同。

### 变更
- **APK 签名 v1 + v2 + v3**（`app/build.gradle.kts`）：release 签名配置显式启用 `enableV1Signing`、`enableV2Signing`、`enableV3Signing`，同一张证书（`CN=Arke Android Key`，SHA-256 `64:D8:28:AB…46:48`）同时输出 JAR v1、APK Signature Scheme v2 与 v3；Android 8（API 26–27）使用 v2，Android 9+ 优先校验 v3，旧工具可校验 v1。证书、私钥、包名与 versionCode 升级链不变（0.18.2 可直接覆盖安装）。
- 版本号 `0.18.3`（versionCode 36）。

## [0.18.2] — 2026-12-26

修复 0.17.0 改包名后遗留的 JNI 符号失配：0.17.0 – 0.18.1 中所有调用原生库的功能实际上都处于失效状态。

### 修复
- **JNI 符号与新包名同步**（`rust/arke-android-bridge/src/lib.rs`、`app/src/main/jniLibs/{arm64-v8a,x86_64}/libarke_android.so`）：Kotlin 类已从 `com.arke.android.nativebridge.ArkeNative` 迁到 `com.lx.manager.nativebridge.ArkeNative`，但 Rust 导出的 38 个 JNI 函数名仍为 `Java_com_arke_android_nativebridge_ArkeNative_*`，运行时找不到实现抛 `UnsatisfiedLinkError`，又被各处 `runCatching` 吞掉。表现为：全盘索引从不启动、点「重建」提示「全盘索引暂不可用」；排序 / 筛选退回简化实现；原生搜索提示不可用；Markdown / Office / RAW / 压缩包 / 网络位置等预览与操作失败或退回兜底。现将符号统一改为 `Java_com_lx_manager_nativebridge_ArkeNative_*`，并重新交叉编译两个 ABI 的 `libarke_android.so`；Rust 36 项单测通过。
- **护栏单测**（`app/src/test/java/com/lx/manager/nativebridge/JniBindingTest.kt`）：读取 `ArkeNative.kt` 的 `external fun` 方法与 `lib.rs` 的 JNI 导出符号，断言所有方法都有当前包名的实现且不存在旧包名符号，避免以后改名时再次静默失效。
- 版本号 `0.18.2`（versionCode 35）；Kotlin 单测 117 项。

## [0.18.1] — 2026-12-26

品牌调整：应用更名为 **AAA奶蛙管理器**，换用新的启动图标，并将角色图设为内置默认背景；功能与 0.18.0 相同。仓库名 `LxManager` 与包名 `com.lx.manager` 保持不变，0.17.0 / 0.18.0 可直接覆盖安装。

### 变更
- **应用更名**（`strings.xml`、`BrowserDialogs.kt`、`SettingsScreen.kt`、`SettingsSections.kt`、`TaskNotifications.kt`、`FolderShortcut.kt`、`StorageModels.kt`、`AndroidManifest.xml` 注释）：应用名、关于页、设置页版本信息、任务通知标题、桌面快捷方式名前缀与文档统一改为「AAA奶蛙管理器」；应用目录 `LX`、回收站 `LxTrash` 与 SharedPreferences 键名等内部标识不变，不影响已有数据。
- **新启动图标**（`res/drawable-nodpi/ic_launcher_foreground.png`、`res/values/colors.xml`）：从角色图片抠出黄色主体（头部与手势），透明背景居中放入自适应图标前景，背景色改为纯白；圆形与圆角方形遮罩下主体完整。文件类型与界面图标（`ic_arke_*`）沿用。
- **内置默认背景**（`res/drawable-nodpi/wallpaper_default.webp`、`core/media/Wallpaper.kt`、`ui/theme/Wallpaper.kt`、`ui/settings/SettingsSections.kt`、`PaneHost.kt`）：未设置自定义背景（或自定义图读取失败）时使用第二张透明底角色图，铺在文件列表区域并按当前栏纸色叠加遮罩；设置 → 外观 → 背景图可换成自己的图片，「恢复默认」回到内置背景。背景明显度三档透明度整体调低（明显 0.32 / 适中 0.48 / 柔和 0.70），让背景图更清晰。
- 修复关于页 0.17.0 说明中的 `\n` 未转义字符与欢迎示例中的字面换行。
- 版本号 `0.18.1`（versionCode 34）。

## [0.18.0] — 2026-12-25

P2 体验项：深灰主题、自定义背景图、收藏置顶与跨目录暂存架。

### 新增
- **深灰主题**（`ui/theme/Theme.kt`、`ui/settings/SettingsSections.kt`）：`ThemeMode` 新增 `GRAY("深灰")`，`buildArkeColors` 支持独立的深灰配色（`#222222` / `#2C2C2C` / `#383838`、`#DEDEDE` 文字），比深色更柔和；新增 `ThemeMode.prefersDark`，设置页主题模式变为四档并带对应预览。
- **自定义背景图**（`core/media/Wallpaper.kt`、`ui/theme/Wallpaper.kt`、`settings`、`ui/browser/PaneHost.kt`）：设置 → 外观 → 背景图可选图（系统文件选择器），复制到应用私有目录 `files/wallpaper/`（不依赖外部授权、不上传），按最大边 1800px 降采样解码；铺在文件列表区域并叠纸色遮罩，遮挡浓度提供「明显 / 适中 / 柔和」三档，可更换或移除。仅浏览器文件列表区域生效，不覆盖顶栏、标签条与底部操作栏。
- **收藏置顶**（`core/prefs/EntryRefs.kt`、`BrowserViewModel.kt`、`EntryViews.kt`、`PaneHost.kt`、`BrowserMenu.kt`、`SelectionBar.kt`）：`EntryRef` 持久化本机 / SAF / 远程文件与文件夹引用，`PinnedStore` 保存在 `arke_pinned`；多选栏新增「置顶 / 取消置顶」，「更多」菜单可置顶当前文件夹。置顶项始终排在列表最前并带图钉（网格为左上角标，照片视图单独成组）；「存储位置」首页显示「收藏置顶」快捷条，可点开定位 / 预览或取消置顶。
- **暂存架**（`core/prefs/EntryRefs.kt`、`ShelfSheet.kt`、`BrowserViewModel.kt`、`BrowserMenu.kt`、`SelectionBar.kt`、`ToolbarAction.SHELF`）：跨目录收集文件 / 文件夹，`ShelfStore` 保存在 `arke_shelf`；多选栏新增「暂存」，底部面板可「复制到此 / 移动到此」（复用任务中心与冲突处理）、逐项移除、清空，点条目可定位或预览；入口在「更多 → 暂存架」与可选的顶栏工具栏动作。
- 多选操作栏统一改为横向滚动，避免操作增多后在大字号下文字被截断。
- 版本号 `0.18.0`（versionCode 33）。

### 测试
- 新增 `EntryRefTest`：引用 JSON 往返（本机 / SAF 分段 / 远程）、损坏数据跳过、`pinnedFirst` 置顶排序；`AppearanceTest` 补充深灰主题与背景遮罩取值。

## [0.17.0] — 2026-12-25

项目更名为 **LX管理器**（仓库 `LxManager`），应用名、包名与文档标识统一更新；功能沿用 0.16.1，图标暂保持不变。

### 更名
- **应用名**：`strings.xml` 的 `app_name` 改为「LX管理器」；关于对话框、设置页版本信息、任务通知标题、桌面快捷方式名称、分享保存目录（`下载/LX`、应用专属 `LX`）与回收站目录（`LxTrash`）同步调整；界面中的「Arke 原生」阅读器改称「原生阅读」。
- **包名**：Kotlin 源码与测试从 `com.arke.android` 迁移到 `com.lx.manager`（目录 `app/src/{main,test}/java/com/lx/manager`），`namespace` 与 `applicationId` 均改为 `com.lx.manager`。**包名变化后无法覆盖安装 0.16.1 及更早版本**，需先卸载旧版，旧数据不会迁移。
- **仓库与文档**：GitHub 仓库改名为 `sslongxx/LxManager`；README、README.en、NOTICE、THIRD_PARTY_NOTICES、docs 与示例文档中的项目名称及链接同步更新；保留基于 Arke 内核与素材的署名与 AGPL-3.0-only 许可说明。
- 图标资源未改动（后续单独设计替换）；Rust 桥接 crate 与 `libarke_android.so` 名称保持内部不变。
- 版本号 `0.17.0`（versionCode 32）。

## [0.16.1] — 2026-12-22

真机 UI 测试报告（`0.15.2`，iFLYTEK CB-C6-STU / Android 9）发现问题的修复。

### 修复
- **回收站重新进入不刷新**（`ui/trash/TrashViewModel.kt`、`ui/trash/TrashScreen.kt`）：`TrashViewModel` 不再只在 `init` 中加载；`TrashScreen` 每次进入组合时通过 `LaunchedEffect(Unit)` 调用 `load()`。先打开空回收站、关闭后删除文件再进来，会立即看到新条目；既有的还原 / 永久删除 / 清空仍会在操作后重新加载。
- **压缩包截断提示位置**（`ui/preview/ArchiveScreen.kt`）：超过 20000 条（或条目未读全）时，「压缩包条目很多，只列出了前 20000 项；解压后可查看完整内容。」从 20000 项列表的末尾移到列表上方固定条幅（`signalWash` 底色），不随滚动消失。

### 无障碍
- **设置页控件语义**（`ui/theme/ArkeControls.kt`、`ui/settings/SettingsSections.kt`）：`ArkeSegmented` 改为 `selectableGroup` + `selectable(role = RadioButton)`；主题模式与强调色色点同样使用单选语义并带名称（色点 `contentDescription = 颜色名`）；`ArkeSwitch` 新增可选 `contentDescription` 并在显示隐藏文件 / 缩略图 / 平板默认双栏三处传入标题；工具栏自定义项改为 `toggleable(role = Checkbox)`。读屏与无障碍节点树可读出选项名称与选中状态。
- 版本号 `0.16.1`（versionCode 31）。

## [0.16.0] — 2026-12-22

「操作手感」：补上双栏每栏导航、工具栏自定义、栏激活与滑动范围多选，并对照原版 Arke 梳理桌面与手机差异。

### 新增 / 变更
- **双栏每栏返回键**（`ui/browser/BrowserChrome.kt`、`ui/browser/BrowserScreen.kt`）：双栏时每栏头部左上角显示该栏自己的返回键（多选时变为退出多选），顶栏不再显示双栏的返回 / 关闭键，标题也不再重复，双栏顶栏收为 40dp 只留工具栏；单栏保留顶栏左侧返回（图标统一为向左箭头）。
- **工具栏自定义**（`core/prefs/AppSettings.kt`、`ui/settings/SettingsSections.kt`、`ui/browser/BrowserScreen.kt`）：新增 `ToolbarAction` 与 `toolbar_actions` 设置项；设置 → 浏览 → 顶栏工具栏可勾选最多 4 个按钮，默认搜索 / 书签与最近 / 存储位置 / 刷新，可选新建文件夹、跳转路径、双栏模式、隐藏文件、排序、任务、回收站、设置；「更多」始终保留，菜单项不变。`ArkeTheme` 通过 `Arke.toolbarActions` 下发。
- **双栏点击 / 滑动激活**（`ui/browser/PaneHost.kt`）：在 Initial pass 观察触摸，非活动栏点击空白、点条目、点栏头或滑动列表都会切换到该栏，不消费事件、不影响滚动与点击。
- **多选左滑范围选择**（`ui/browser/BrowserSelection.kt`、`BrowserViewModel.kt`、`EntryViews.kt`）：`PaneUiState` 记录 `selectionAnchorKey`；长按 / 单击更新锚点，选择状态下在条目上向左滑动（阈值 24dp）把锚点到当前条目之间全部选中，锚点随之前移，可连续扩展；列表、网格、照片三种视图均支持。
- **原版对照分析**（`docs/ui-parity.md`）：梳理原版 Arke 的顶部工具栏、竖排侧边栏、每窗格路径栏、布局编辑器、右键与拖拽等，区分设备差异与移植缺口，并列出剩余桌面专属能力。
- 版本号 `0.16.0`（versionCode 30）。

### 测试
- 新增 `BrowserSelectionTest`（范围选择前向 / 后向 / 缺失锚点 / 缺失目标）与 `ToolbarAction.parse` 默认值、空值、去重与上限单测。

## [0.15.2] — 2026-12-22

「顶部收紧」：按 MT 的参考图压低顶部占用，并把「上一级」明确放到左上角。

### 新增 / 变更
- **左上角「上一级」**（`ui/browser/BrowserScreen.kt`）：顶栏左侧改为向上箭头，点击回到上一级目录（作用于当前栏，多选时仍是退出多选）；系统返回键行为不变。
- **紧凑顶栏**：用 48dp 的自定义顶栏替换 64dp 的 Material `TopAppBar`，标题改为 `titleSmall` + `labelSmall` 两行小字，动作图标收为 40dp 按钮 / 20dp 图标，「回到存储位置」改用同色系矢量图标。
- **标签条与双栏标题条收紧**（`ui/browser/BrowserChrome.kt`）：标签条最小高度 40 → 34dp（标签 35 → 30dp，关闭 / 新建 / 双栏按钮同步缩小）；双栏标题条上下内边距 6 → 3dp，名称与路径字号降一档，跳转按钮 34 → 30dp。
- 版本号 `0.15.2`（versionCode 29）。

### 测试
- Kotlin 单测 107 项、Rust 单测 36 项均保持通过。

## [0.15.1] — 2026-12-22

修复 0.15.0 的界面回归：标签页条改成最小高度后，内部滚动行仍使用 `fillMaxSize()`，在约束放宽后被撑到整屏高度，把下方的列表区挤成 0 高度，表现为顶栏与底部标签可见但看不到文件。

### 修复
- **标签页条撑满高度**（`ui/browser/BrowserChrome.kt`）：去掉内部行多余的 `fillMaxSize()`，标签条按内容高度（最小 40dp）展开，列表区恢复正常。
- 版本号 `0.15.1`（versionCode 28）。

### 回退部分界面精简
- **顶栏**（`ui/browser/BrowserScreen.kt`）：恢复「回到存储位置」与「刷新」两个图标；单栏且不在存储位置页时显示回到存储位置。
- **「更多」菜单**（`ui/browser/BrowserMenu.kt`）：恢复新建标签页、添加书签、双栏模式、关闭当前标签页（多标签时）与显示隐藏文件；打开授权文件夹、重建全盘索引、网络位置管理与关于仍留在设置页。
- **平板默认双栏**（`core/prefs/AppSettings.kt`）：改为默认关闭，需要时在设置里开启；手动切换后仍由会话记住。

### 测试
- Kotlin 单测 107 项、Rust 单测 36 项均保持通过。

## [0.15.0] — 2026-12-22

「界面与平板适配」：在不偏离原版 Arke 视觉体系的前提下，按手机与平板整理信息层级，把低频选项收进设置，并加入界面字号、列表密度与缩略图开关。

### 新增
- **界面字号**（`core/prefs/AppSettings.kt`、`ui/theme/Theme.kt`、`ui/settings/SettingsScreen.kt`）：提供小（85%）、标准（100%）、大（115%）、特大（130%）四档，通过 `LocalDensity.fontScale` 只缩放文字并叠加系统字体大小，立即作用于整棵界面树并写入 `ui_scale`；设置页内附实时示例。
- **列表密度**（`core/prefs/AppSettings.kt`、`ui/browser/EntryViews.kt`）：紧凑 / 标准 / 舒适三档，调整列表行高、图标盒与图标大小、网格最小列宽，写入 `list_density`。
- **显示选项**：设置页可切换「显示隐藏文件」（移入 `show_hidden` 并兼容旧会话迁移）、「显示缩略图」（`show_thumbnails`，关闭后列表与网格显示文件图标以省去解码）、默认视图（列表 / 网格 / 照片，`FolderPrefsStore.saveDefaultView`）。
- **平板布局**：平板设备（最小宽度 ≥ 600dp）首次启动默认进入双栏，可在设置切换并写入 `tablet_auto_dual`，手动切换后由会话记住；宽屏（≥ 720dp）设置页改为左侧分组导航（外观 / 浏览 / 工具 / 关于）与右侧内容，右栏限制最大宽度并居中。
- **设置页重组**（`ui/settings/SettingsScreen.kt`、`ui/settings/SettingsSections.kt`）：新增分段选择控件 `ArkeSegmented`（仿原版 Arke 的凹槽抬起式 choice）、`ArkeSwitch` 与 `ArkeSettingRow`；分组为外观（主题模式、强调色、界面字号、列表密度）、浏览（默认视图、隐藏文件、缩略图、平板布局）、工具（PDF 阅读器、全盘索引、授权文件夹、网络位置）、关于（版本、更新说明、开源许可）。
- **菜单瘦身**（`ui/browser/BrowserMenu.kt`、`BrowserScreen.kt`）：顶栏只保留搜索、书签与最近、更多三个图标；「更多」菜单去掉新建标签页、添加书签、双栏、关闭标签页、显示隐藏文件、重建索引、打开授权文件夹、网络位置、关于等入口，只留当前文件夹动作（新建、跳转、回到存储位置、固定到桌面、刷新、视图、排序）与任务 / 回收站 / 设置；被移出的入口全部在设置页可达，网络位置管理对话框与关于对话框提升到根界面统一托管。

### 变更
- 标签页条改为最小高度自适应，选择栏文字增加省略处理，空文件夹状态图标加圆形淡底，设置页底部适配手势导航栏。
- 版本号 `0.15.0`（versionCode 27）。

### 测试
- Kotlin 单测 105 → 107 项（新增界面字号档位夹取与列表密度回退 2 项）。
- Rust 单测 36 项不变。

### 说明
- 界面字号只缩放文字；不在本轮改动指标（图标、间距）。

## [0.14.0] — 2026-12-22

「编辑器深化」与「压缩包性能」：补齐正则查找替换、自动换行、自动缩进与括号配对；压缩包的解压、列目录、取单文件与创建向桌面版对齐，并按手机内存与闪存收紧。

### 新增
- **正则查找 / 替换**（`core/files/TextSearch.kt`、`ui/editor/EditorScreen.kt`、`FindReplacePanel.kt`）：查找面板新增 `.*` 开关，可在纯文本与 Java 正则之间切换；正则替换支持 `$1`、`${name}` 分组引用；非法正则、错误分组引用与匹配超时给出中文提示；单次正则匹配有 600 ms 时间预算，最多返回 2000 条命中；全部替换在后台计算并检测文本是否变化。
- **自动换行**（`ui/editor/CodeEditorView.kt`、`AppSettings.kt`）：顶栏可切换，偏好持久保存（`editor_wrap_lines`）；关闭自动换行时按逻辑行换行并显示逻辑行号，光标行列按逻辑行计算。
- **自动缩进与输入配对**（`core/files/EditorTyping.kt`）：回车继承当前行缩进，`{`、`(`、`[` 后自动加一级，右侧已有对应右括号时把右括号移到下一行；括号与引号自动配对，输入右括号 / 引号可跳过已有配对，选中文本后输入左括号会包裹选区；Tab 插入一级缩进，多行选区按行缩进。
- **zip 并行解压**（`rust/arke-android-bridge/src/archive.rs`）：按设备可用核心数把 `workers` 交给 `arke-core`（并发安全、冲突回退与取消由内核判定），其余格式保持单线程。
- **目录树缓存**：最近列过目录的压缩包目录树在内存中保留 3 份、合计上限 30 万条（桌面版为 4 份 / 100 万条，按手机内存收紧），按路径、大小与修改时间识别；单棵树超过 30 万条不缓存；列目录、取包内文件与包内修改共用；zip 修改成功后主动失效，避免读到旧目录。
- **压缩判断与缓冲**（`core/files/ZipCompression.kt`、`ZipCreator.kt`）：创建 zip 时先跳过预压缩扩展名（图片、音视频、压缩包、Office / EPUB 等），其余文件取开头 64 KB 用最快档试压，节省不足 5% 时直接存储；样本直接写入条目，不重开输入流，兼容 SAF 与网络位置；输出缓冲 128 KB，进度每 512 KB 汇报一次；解压与取单文件使用 256 KB 缓冲，读取压缩 tar 时套 64 KB 缓冲。
- **SAF 压缩包流式缓存**（`ui/preview/ArchiveScreen.kt`）：从 `readBytes()` 整包读入内存改为 256 KB 缓冲流式复制到 `cache/archive-saf/`，失败时清理临时目录。

### 变更
- 压缩包相关代码整理：`archive.rs` 测试拆到 `archive/tests.rs`，统一缓存锁、错误映射与解压等待；`extra.rs` 复用主模块的路径解码，抽出 `TarSource`、`Listing::default()` 与错误构造；`ZipCreator` 拆出进度、目录条目与文件写入辅助；压缩包条目行拆为 `ArchiveChildRow.kt`。
- 版本号 `0.14.0`（versionCode 26）。

### 说明 / 已知限制
- 流式压缩包（tar 系列、RAR）仍是读完目录后才显示列表，尚未提供原版每 250 ms 的增量显示；`rar-codec` 取单个文件时会先把整条目解到内存，超大条目预览有内存风险。
- 真机走验：0.12.0、0.13.0 与 0.14.0 尚未走验；本次仅完成编译、打包与单元测试校验。

### 测试
- Rust 单测 33 → 36 项（新增目录树缓存复用与修改失效、LRU 上限、72 个文件并行解压）。
- Kotlin 单测 94 → 105 项（新增编辑器输入增强 5 项、正则查找替换与超时 / 分组引用等 4 项、压缩判断 2 项）。

## [0.13.0] — 2026-12-21

「网络位置」：复用上游 `arke-remote` 接入 SFTP、WebDAV（HTTPS / HTTP）与 FTP，打通浏览、传输、预览与编辑。

### 新增
- **网络能力（Rust 桥接）**：`rust/arke-android-bridge/src/remote.rs` 新增 `UreqTransport`（`ureq` + `rustls`，内置 Mozilla 根证书）与 13 个 JNI 导出：
  `nativeRemoteInit(knownHostsPath, cacheDir)`、`nativeRemoteConnect(url, password, allowInsecure)`、
  `nativeRemoteTrustHostKey(host, algorithm, fingerprint, key)`、`nativeRemoteDisconnect`、`nativeRemoteList`、`nativeRemoteStat`、
  `nativeRemoteMkdir`、`nativeRemoteCreateEmpty`、`nativeRemoteRename`、`nativeRemoteDelete`、`nativeRemoteFetch`、
  `nativeRemoteDownload`、`nativeRemoteUpload`。所有错误映射为稳定 `code`（`needs_login` / `login_failed` / `host_unknown` /
  `host_changed` / `insecure` / `not_found` / `denied` / `exists` / `too_large` / `unsupported` 等）与中文文案。
- **连接管理**（`core/remote/RemoteStore.kt`、`ui/browser/RemoteDialogs.kt`）：协议（SFTP / WebDAV HTTPS / WebDAV HTTP / FTP）、
  名称、主机、端口（随协议切换默认值）、用户名、密码、起始文件夹；勾选「记住密码」时经 Android Keystore（AES-256-GCM）加密保存，
  否则只保存在内存；连接与密码仅存本机 SharedPreferences。
- **安全确认**：首次连接弹出主机指纹确认，指纹变化时以危险样式提示并需「仍然信任」；明文协议（FTP / WebDAV HTTP）首次连接需二次确认；
  `known_hosts` 存在应用私有目录 `files/remote/known_hosts`。
- **浏览与操作**（`core/storage/RemoteNode.kt`、`core/remote/RemoteClient.kt`、`core/remote/RemoteModels.kt`）：
  `StorageNode` 新增 `RemoteNode`，存储位置首页列出已保存连接与「添加网络位置」入口，菜单新增「网络位置…」；
  路径跳转支持直接输入 `sftp://` / `https://` / `http://` / `ftp://` URL；书签、最近记录、会话恢复与标签页均支持远程位置；
  支持新建文件夹、新建空白文件、重命名、永久删除、同服务器内移动、复制（经下载 / 上传）与「压缩为 zip」上传；
  筛选与通配符可用，递归搜索按名称匹配（不可用 `content:`）。
- **预览与编辑**：图片、文本 / 代码、Markdown、Office、EPUB、PDF（轻阅）、音频、视频、RAW 均可预览（先取缓存副本）；
  视频 / 音频、分享与「用其他应用打开」在后台线程生成 `content://` 地址并显示加载态；文本 / 代码编辑保存为整份上传；
  远程压缩包先下载到缓存后只读浏览，解压 / 包内修改提示先下载到本机目录。
- 新增依赖：`arke-remote`（上游固定提交）、`ureq 3.5`（解析为 3.6.0，`rustls` 默认 `aws-lc-rs` 提供者）。

### 变更
- `StorageNode` 增加 `RemoteNode`；`Entry` 增加 `action: EntryAction?`（`ADD_REMOTE`）；`TaskKind` 增加 `DELETE("永久删除")`；
  远程删除不进回收站且不可撤销，冲突确认弹框区分「永久删除？」与「移到回收站？」。
- `PlaceRef.key` 区分 `saf:` / `remote:` / `local:`；`FolderPrefs`、`TextFileStore`、`Thumbnails`、`Trash`、PDF 阅读器与
  `contentUri` 补齐 `RemoteNode` 分支；`Trash` 拒绝远程项目。
- `AndroidManifest.xml` 新增 `android.permission.INTERNET`（仅在用户打开网络位置时联网，无后台上传）；`MainActivity.onCreate` 初始化 `RemoteSession`。
- JNI 符号 25 → 38 个（新增 13 个 `nativeRemote*`）；`libarke_android.so` 因引入 TLS / SSH 栈增大到约 17.2 MB（arm64-v8a）/ 18.6 MB（x86_64）。
- 新增正式签名构建：`assembleRelease` 从仓库根目录 `keystore.properties`（不入库）或环境变量读取签名配置，密钥库使用 PKCS12、RSA 4096 位、别名 `Arke Android Key`；调试签名与正式签名不同，切换时需先卸载调试版。
- 版本号 `0.13.0`（versionCode 25）。

### 说明 / 已知限制
- 仅支持 SFTP、WebDAV（HTTPS / HTTP）、明文 FTP；不支持 SMB、FTPS、SFTP 密钥登录与各类云盘。
- 目录与文件操作为逐项同步调用，大目录 / 大文件较慢；单文件上传下载期间不能取消；无断点续传。
- 远程压缩包不能直接解压或修改；远程文本保存为整份上传；缓存目录 `cache/remote` 暂无界面清理入口。
- 仅完成编译、打包与单元测试校验，**尚未真机走验**。

### 测试
- Rust 单测 31 → 33 项（新增错误码映射、同服务器重定向判断）。
- Kotlin 单测 88 → 94 项（新增远程 URL 解析 / 归一 / 父级 / 拼接 / 连接序列化往返 6 项）。

## [0.12.0] — 2026-12-21

「压缩包深化」：补齐常见格式与密码输入，解压可选目录，zip 包内可增删改名。

### 新增
- **更多格式**（`rust/arke-android-bridge/src/archive/extra.rs`）：`tar.xz`（`lzma-rust2` XZ 解码）、`tar.bz2`（`bzip2` 的 `MultiBzDecoder`，默认纯 Rust 后端）、`tar.zst`（`ruzstd` 流式解码）与 RAR（`rar-codec` 0.7，Apache-2.0，纯 Rust：RAR4 / RAR5 存储、LZ / Huffman、PPMd，固实包，RAR5 分卷）。Android 不再依赖 Windows 自带 libarchive，全部在桥接层用纯 Rust 补齐。
- **RAR 分卷**：从 `.part1.rar`（按原数字位数补零续卷）或 `.rar + .r00/.r01…` 打开，同目录自动找齐；从中间卷打开会提示从第 1 卷开始；分卷用只读 `mmap` 映射，不整包复制到堆。加密 RAR、RAR7 新压缩算法与未覆盖的过滤器会给出明确中文提示（错误码 `unsupported`）。
- **密码输入**：压缩包 JNI 接口增加可选 `password`，列目录 / 解压 / 取单文件 / 包内修改全链路支持；错误统一映射为稳定 `code`（`encrypted` / `wrong_password` / `unsupported` / `unchangeable` / `exists` / `format` / `corrupt` / `other`）。加密 zip（ZipCrypto / AES）与 7z（含头部加密）弹密码框，输错提示「密码不正确，请重试」；密码只在当前压缩包页内保存，不持久化。
- **解压到自选目录**：`TaskOperations.extract` 支持 `destParent`，在所选本机目录下新建同名文件夹（重名自动加序号），后台任务、进度、取消照旧；新增应用内文件夹选择器（压缩包所在目录 / 内部存储 / 下载快捷入口、上一级、子目录列表）。默认解压文件夹名兼容分卷（`photos.zip.001` → `photos`、`movie.part1.rar` → `movie`）。
- **zip 包内编辑**：新增 `nativeArchiveChange(archivePath, opsJson, password)`，经上游 `change_zip` 支持新增 / 移动（重命名）/ 新建文件夹 / 删除；未改动条目按原始字节拷贝，写临时文件 + 读回校验 + 原子替换，失败或取消不损坏原包；非 zip、分卷、签名、自解压壳、多密码、嵌套包返回明确原因。压缩包页提供「新建文件夹」「添加文件…」（可一次多选，复制到缓存后添加）、行内「重命名」「删除」（危险确认）；加密 zip 修改带密码；名称校验禁止 `/`、`\`、`.`、`..`。
- **压缩包页重做**（`ui/preview/ArchiveScreen.kt`、`ArchiveDialogs.kt`、`core/files/ArchiveListing.kt`）：按路径列目录（`nativeArchiveEntriesPath`）、目录归并与隐式目录补全（目录优先排序）、顶部统计（格式、文件数、文件夹数、解压后约多大、已加密、可编辑、条目未读全）、单文件预览上限 128 MB、加密条目点开再弹密码；SAF 压缩包 ≤ 64 MB 先复制到缓存再走同一套浏览 / 预览逻辑（只读，编辑入口禁用），离开页面清理缓存。
- 新增 Rust 依赖：`lzma-rust2`、`bzip2`、`ruzstd`、`rar-codec`、`tar`、`memmap2`、`serde`、`serde_json`；`zip` 仅测试用（含 `aes-crypto`）。

### 变更
- JNI：`nativeArchiveEntriesPath(path, max, password)`、`nativeArchiveExtractStart(archivePath, destPath, password)`、`nativeArchiveExtractOne(archivePath, entryPath, destDir, password)`、新增 `nativeArchiveChange(…, password)`；移除 `nativeArchiveEntriesBytes`（SAF 改为缓存副本按路径处理）；Kotlin 数据类补充 `changeable` / `changeError` / `encrypted` / `passwordSupported` / `errorCode`。
- `FileNames.archiveFolderName` 支持 `.zip.001`、`.tar.gz.001`、`.part1.rar` 等分卷命名。

### 说明 / 已知限制
- 压缩创建仍仅 zip（默认压缩级别，不支持加密与分卷）；7z / tar 创建未做。
- 包内编辑仅 zip，且为整包重写（大包耗时与临时空间翻倍）；包内文件「编辑后写回压缩包」、任意路径移动、编辑撤销未接入。
- 加密 RAR、RAR7 新压缩算法与部分 RAR4 VM 过滤器不支持（有明确提示）。
- 压缩包内搜索、图片缩略图、勾选部分解压、常用密码库、解压同名冲突策略（覆盖 / 重命名）未做；SAF 压缩包 > 64 MB 不能浏览。
- 仅完成编译、打包与单元测试校验，**尚未真机走验**。

### 测试
- Rust 单测 27 → 31 项（新增 tar.xz / bz2 / zst 往返、RAR5 存储包列目录与解压、加密 zip 弹密码、zip 新增 / 重命名 / 新建文件夹 / 删除）；解压相关用例串行执行，避免全局解压状态互相干扰。
- Kotlin 单测 80 → 88 项（新增压缩包目录归并 7 项、分卷文件夹名 1 项）。

## [0.11.1] — 2026-12-21

「编辑体验」精简版：撤销 / 重做与纯文本查找 / 替换。按「手机上先保持简洁、0.13 之后再做深度与性能对齐」的思路，只补最常用的两块。

### 新增
- **撤销 / 重做**（`core/files/TextEditHistory.kt`）：轻量改动栈（只记改动区间，不存整篇快照），连续输入、连续退格、
  连续前向删除在 800 ms 内合并成一步；默认最多 100 步、40 万字符预算，超出丢弃最旧步骤；新的输入清空重做栈；
  整篇替换记为单独一步。编辑页工具栏提供撤销 / 重做按钮，两者状态实时联动。
- **查找 / 替换**（`core/files/TextSearch.kt`、`ui/editor/FindReplacePanel.kt`）：纯文本字面查找（无正则），
  默认区分大小写可切换；查询停顿 120 ms 后在后台线程计算，最多显示 2000 条命中；上一个 / 下一个循环跳转、
  选中并滚动到可见；支持替换当前与全部替换（全部替换提示「已替换 N 处」）；只读文件也能查找但不显示替换行；
  面板打开时在正文里继续打字不会被查找结果抢走光标。
- 编辑页工具栏新增撤销、重做、查找替换三个按钮；查找面板打开时返回键先关闭面板。
- 新增 `ic_arke_redo`、`ic_arke_arrow_down` 两个矢量图标（随包图标 244 个）。
- 单元测试增至 80 项（新增查找命中 / 大小写 / 不重叠 / 数量上限 / 字面替换，以及撤销重做往返、
  输入与退格合并、停顿拆分、重做清空、步数与字符预算）。

### 说明
- 本版刻意保持简洁：正则查找、自动缩进、括号配对、自动换行开关、多标签编辑、十六进制与性能打磨留到 0.13 之后统一处理。
- 查找只选中当前命中、不做全文高亮底色；撤销栈随编辑页关闭清空，不跨会话保存；撤销回到原文后「已修改」标记仍保留（保守提示）。
- 仅完成编译、打包与单元测试校验，**尚未真机走验**。

## [0.11.0] — 2026-12-21

「文本 / 代码编辑」：就地保存、编码识别与切换、行号与语法高亮。

### 新增
- **编辑入口与文本类型**：`FileKind.TEXT` 扩展到 80 余种扩展名与无扩展名文件（文本、Markdown、配置、网页与常见源码），
  这些文件现在可直接预览；预览页顶栏新增「编辑」进入编辑页。
- **文本 / 代码预览改进**（`rust/arke-android-bridge/src/preview.rs`）：非 Markdown 文本改为 `<pre>` 保留换行并按扩展名高亮
  （与编辑器共用 `arke-formats::highlight`），此前按 Markdown 解析会把换行折成空格。
- **就地保存**（`core/files/TextFileStore.kt`）：本机先写同目录临时文件再覆盖替换（写失败不损坏原文件），SAF 走输出流覆盖；
  只读文件（无写权限位 / SAF 只读文档）进入只读模式：可选中复制、不弹键盘、隐藏保存按钮。
- **编码识别与切换**（`core/files/TextCodec.kt`）：自动识别 UTF-8、UTF-8 BOM、UTF-16 LE / BE（含无 BOM）、GB18030（GBK 超集）；
  含 NUL 或控制字符过多的二进制文件拒绝进入编辑器；顶栏可切换保存编码（UTF-8 / UTF-8（BOM）/ GB18030 / UTF-16 LE / UTF-16 BE），
  切换编码记为未保存修改；保留原文件是否带 BOM。
- **编辑器界面**（`ui/editor/`）：系统 `EditText` 负责输入法、选区、滚动与长按菜单，关闭自动换行；左侧行号随总行数自动加宽；
  语法高亮由 Rust 新增的 `nativeHighlightTokens` 提供（按 UTF-16 下标返回注释 / 字符串 / 数字 / 关键字四类区间，规避 emoji 代理对偏移），
  输入停顿 160 ms 后在后台线程重算并套 `ForegroundColorSpan`；等宽字体、随深浅色切换的语法配色；顶栏显示保存编码、
  「只读 / 已修改」与光标行列；未保存返回时询问（取消 / 放弃 / 保存并退出），保存成功提示「已保存」。
- **保护**：超过 4 MB 的文件不进入编辑器（提示回预览页查看）；超过 12 万字符或 4000 个分词时跳过语法高亮但仍可编辑；
  卷被拔出、权限被收回时自动关闭对应编辑页。
- 单元测试增至 65 项（新增编码识别与编解码、高亮分词解析、文本读写、文本类型判定）；Rust 单测增至 27 项
  （高亮 UTF-16 偏移换算含 emoji、代码预览换行与转义）。

### 说明
- 撤销 / 重做、查找替换、自动缩进、括号配对、自动换行开关留待 0.11.1。
- 编辑内容不参与会话恢复：编辑过程中应用进程被系统回收，未保存的修改会丢失。
- 仅完成编译、打包与单元测试校验，**尚未真机走验**。

## [0.10.3] — 2026-12-21

「安卓底座」第三步（二）：补完原定 0.10.2「存储与生命周期」的其余项。

### 新增
- **权限回收检测**：`MainActivity.onResume` 统一检查「所有文件访问」权限（任何页面都能感知）。
  权限被收回时，停留在受保护本机卷上的栏退回「存储位置」，位置栈里的受保护项被摘掉、SAF / 应用专属目录保留；
  剪贴板里来自受保护卷的项被清空；正在预览受保护卷上的文件会自动关闭预览；并提示原因。重新授权时刷新位置页并重启索引。
- **会话恢复**（`core/prefs/SessionStore.kt`）：持续保存（并在 `onStop` 再落盘一次）标签页、每栏位置栈、选中项、
  双栏开关、隐藏文件开关与活动标签/栏；应用进程被系统回收后重新打开时恢复现场。
  已失效的位置（目录被删、卷拔出、权限被收回）自动跳过，全部失效退回「存储位置」；非当前标签页切到时再列目录；
  选中项按恢复后的目录重新过滤。书签/最近与会话共用 `PlaceRef` 的 JSON 编解码。
- **索引后台化**（`core/index/IndexWork.kt`）：引入 WorkManager；`IndexWorker` 启动或复用全盘索引服务并等待扫描完成，
  一次性任务在应用内开始索引时入队（切后台/锁屏也保活到缓存写完），另有 12 小时一次的定期刷新（电量/存储不低时运行）。
- **宽屏 / 折叠屏 / 横屏走查**：清单 `configChanges` 增加 `smallestScreenSize`（折叠展开与多窗口尺寸变化不重建 Activity）；
  照片视图由固定 2 列改为自适应列数（手机竖屏仍 2 列，横屏/平板自动加列）；对话框、任务面板、选择栏、双栏布局复核无溢出。
- 单元测试增至 39 项（新增会话编码解码、损坏数据、越界下标、失效位置跳过）。

### 说明
- 会话不恢复搜索状态、打开的弹窗与文件预览；搜索历史仍单独保存在设置里。
- 后台索引由系统 WorkManager 调度，省电模式 / Doze 下可能延后。
- 仅完成编译、打包与单元测试校验，**尚未真机走验**。

## [0.10.2] — 2026-12-21

「安卓底座」第三步（一）：SD 卡 / U 盘热插拔监听。

### 新增
- **可移除卷监听**（`core/storage/StorageVolumes.kt`）：`StorageWatcher` 在 Android 11+ 注册
  `StorageManager.registerStorageVolumeCallback`，同时为所有版本挂动态广播（`MEDIA_MOUNTED` / `UNMOUNTED` /
  `EJECT` / `REMOVED` / `BAD_REMOVAL` / `UNMOUNTABLE`）兜底；收到信号后延迟 300 ms 在后台线程重新取已挂载可移除卷快照，
  与上次快照做差集（`VolumeDiff`），只有变化才通知，避免系统连发多个广播造成重复提示。
- **挂载提示与刷新**：插入 SD 卡 / U 盘时提示「已挂载「…」」，停在「存储位置」页的标签与栏自动刷新出新卷；
  已授权「所有文件访问」时按新的卷列表重启全盘索引。
- **拔出保护**：正在浏览被拔出卷上的目录时，沿位置栈退回该卷外的上一位置（没有则回「存储位置」），
  提示「已移除，已退回上一位置」；仅出现在更早历史位置里的该卷条目被悄悄摘掉；正在预览该卷上的文件时自动关闭预览；
  停在「存储位置」页的栏同步刷新去掉该卷。
- 可移除卷枚举统一到 `StorageVolumes.mounted()`：`StorageRepository` 的存储位置页、位置文字、路径跳转、索引根目录共用同一份来源。
- 单元测试增至 34 项（新增卷差异、路径归属判断、位置栈清理）。

### 说明
- 卷监听在 ViewModel 生命周期内有效（应用进程存活期间）；应用被杀后重新打开会按当前卷重新取快照。
- 正在进行中的复制 / 移动 / 解压任务遇到卷拔出会按项失败并在任务面板报告，不会自动重试。
- 仅完成编译、打包与单元测试校验，**尚未真机走验**。

## [0.10.1] — 2026-12-21

「安卓底座」第二步：接入 Android 系统入口（分享、打开方式、桌面快捷方式），并整理项目结构。

### 新增
- **分享给 Arke**（`ACTION_SEND` / `ACTION_SEND_MULTIPLE`）：其他应用分享文件或纯文本时可选 Arke。
  接收走任务中心（新任务类型 `TaskKind.RECEIVE`「接收」），可在通知里看进度与取消；
  有「所有文件访问」时保存到 `下载/Arke`，否则退回应用专属目录 `Android/data/com.lx.manager/files/Arke`（无需权限）；
  重名自动加序号，纯文本存为 `分享文本-yyyyMMdd-HHmmss.txt`，取消时未写完的半成品会删掉。
- **设为打开方式**（`ACTION_VIEW` `content://` / `file://`）：系统文件管理器或其他应用的「打开方式」里可选 Arke。
  可预览的类型直接打开预览（`content://` 用单文件 SAF 节点只读打开，不落盘复制）；暂不支持的类型，
  `content://` 保存到接收目录，`file://` 定位到所在文件夹。
- **固定文件夹到桌面**（`FolderShortcut`）：更多菜单「固定当前文件夹到桌面」，用 `ShortcutManagerCompat` 请求固定；
  快捷方式通过自定义 action + `arke://folder?path=…` 启动主界面直接进入该目录。
- **结构整理**：`core/` 按 `storage/`、`files/`、`prefs/`、`media/`、`task/`、`intent/` 分包；
  `BrowserScreen.kt` 拆为 `BrowserScreen.kt`（主屏）、`EntryViews.kt`（列表/网格/照片条目）、
  `SelectionBar.kt`（选择栏与剪贴板栏）、`BrowserDialogs.kt`（重命名/忙碌/关于/空态/错误态）。
- 单元测试增至 27 项（新增快捷方式标题截断、接收文件名清洗、扩展名补全、分享文本命名）。

### 变更
- `MainActivity` 改为 `singleTask` 并用 Activity 作用域的 `BrowserViewModel`，统一消费通知、快捷方式、
  分享与打开方式 Intent；消费后清掉 `action` / `data`，避免 Activity 重建时重复触发。
- 清单为 `MainActivity` 新增 `VIEW`（`content` / `file`，`*/*`）、`SEND`、`SEND_MULTIPLE` 意图过滤器。

### 说明
- 仅本机文件夹可固定到桌面（SAF 授权文件夹不支持）；是否直接固定还是弹确认框取决于桌面（launcher）。
- 「用 Arke 打开」只直接预览内置支持的类型；不支持的类型按上文保存或定位，不会崩溃或静默失败。
- 仅完成编译、打包与单元测试校验，**尚未真机走验**。

## [0.10.0] — 2026-12-21

「安卓底座」第一步：把耗时的文件操作从界面生命周期中解放出来，加入应用级任务中心与前台服务。

### 新增
- **任务中心**（`core/task/`）：复制、移动、移到回收站、压缩、解压统一进入串行队列，脱离 ViewModel / 页面作用域运行。
- **前台服务与通知**（`TaskService`、`TaskNotifications`）：`dataSync` 前台服务保持进程存活，通知栏显示当前任务、
  阶段/字节进度、排队数量与「取消」按钮；任务完成 / 失败 / 取消后发结果通知，点击回到应用并打开任务面板。
  适配 Android 13+ 通知权限（首次发起任务时请求）与 Android 15+ `dataSync` 超时（`onTimeout` 取消任务并退出）。
- **任务面板**（`ui/tasks/TasksSheet.kt`）：顶栏菜单「任务」入口 + 活动任务条；查看进行中 / 最近任务，取消、清除已完成；
  处理等待确认的任务。
- **同名冲突处理**：粘贴遇到同名项时任务挂起（`WAITING_CONFLICT`），冲突对话框提升到根界面（任何页面弹出），
  同时发高优先级通知；回答后继续，可勾选后续沿用。
- **中断提示**：未完成任务记录持久化到 `arke_tasks` 偏好；应用在任务完成前被关闭时，下次启动列出中断任务并提示。
- **工程化**：GitHub Actions（`:app:testDebugUnitTest` + `:app:compileDebugKotlin` + `cargo test`）；
  首批 Kotlin 单元测试 21 项（`FileNames`、`BatchRename`、`NodeIo`、`SortOrder`、任务模型）。

### 变更
- 复制 / 移动 / 删除 / 压缩不再显示模态进度弹窗，界面不阻塞；解压从压缩包页面移到任务中心，离开页面后继续执行。
- `Clipboard` 增加 `id`，异步完成的任务只清理自己那一批剪贴板。
- `RenameRule` 由 `sealed interface` 改为普通 `interface`，便于测试与后续扩展。
- `UndoOp` 移到 `core/task/TaskModel.kt`，任务完成后通过事件交回界面（撤销语义不变）。

### 说明
- 0.10.0 只做「后台继续 + 取消 + 通知」，暂停 / 恢复、校验、重做尚未做；进程被强制结束时不会续跑，只会提示中断。
- 仅完成编译、打包与单元测试校验，**尚未真机走验**。

## [0.9.1] — 2026-12-21

根据 Android 9 真机性能测试报告（20,000 文件目录、全盘搜索、2.6–686 MB PDF）修复的问题。

### 修复
- **PDF 阅读器退出后内存不回退**（`QingYuePdfView.kt`）：缓存淘汰与关闭时只丢引用、不 `Bitmap.recycle()`，
  Java 堆只有几 MB 时 GC 不会启动，每页约 19 MB 的 native 位图持续残留（686 MB / 511 页文档滚动峰值约 608 MB，
  关闭 30 秒后仍约 290 MB）。现在淘汰/替换/关闭/换文档/夜间切换时显式回收位图，
  与缩略图线程的缩放共用 `bitmapLock`（worker 读缓存位图也在该锁内），可安全回收；
  位图缓存预算由 `min(96, heap/2)` 收紧为 `min(64, heap/3)`（192 MB heap 设备为 64 MB）。
- **总览页缩略图泄漏**（`QingYuePdfOverviewView.kt`）：面板关闭/换文档后才返回的缩略图结果直接回收。
- **目录项重复读取元数据**（`StorageNode.kt`）：`LocalNode` 改为一次 `Os.stat` 读出目录/大小/修改时间并缓存，
  构造一个 `Entry` 从最多 4 次 stat 降为 1 次，缓解 20,000 项目录在 FUSE 设备上 1.4 秒以上的加载耗时。
- **回收站路径写死包名**（`TrashScreen.kt`）：副标题改用 `context.packageName`，探针包或其他 applicationId 不再显示错误路径。
- **索引监听不全的提示**（`BrowserViewModel.kt` / `BrowserScreen.kt`）：读取索引状态里的 `partial`，
  部分文件夹未实时监听时在索引状态行提示可手动「重建索引」。

### 说明
- 帧率统计口径（`FrameMetrics.TOTAL_DURATION` 与帧回调数不自洽）属于探针测量问题：
  59 fps 的窗口里 `window_ms / count ≈ 16.9 ms` 才是真实帧间隔，`TOTAL_DURATION` 是单帧从开始到呈现的延迟
  （受双/三缓冲流水影响通常 20–40 ms），不能用来判定掉帧；应用侧未做改动。
- 0.9.1 仅完成编译与打包校验，**尚未在真机复测**；0.9.0 已于 2026-12-21 在 Android 9 设备上完成首轮真机测试。

## [0.9.0] — 2026-12-20

对外观做系统性重做，对齐原版 Arke 的视觉体系；并把移植自轻阅的 PDF 阅读器界面纳入 Arke 主题。

### 新增
- **主题模式**：跟随系统 / 浅色 / 深色，设置页即时切换并持久化。
- **10 种强调色**：Arke 橙、蓝、靛青、紫、粉、红、琥珀、绿、青、石墨；浅/深色各自按 OKLCH 校正对比度。
- **独立设置页**（⋮ → 设置）：主题模式预览块、强调色色块、PDF 阅读器选择、关于。
- **图标体系**：241 个 VectorDrawable——彩色文件类型图标（36 类静态艺术 + 61 个扩展名变体，按 OKLCH 着色并带字母徽标）、
  琥珀色分层文件夹图标（大小两套）、单色线框界面图标；由上游 SVG 模板生成，运行时不解析 SVG。
- `ui/theme/Theme.kt`：`ArkeColors` 语义色、`ArkeFolder` 琥珀色、`ArkeAccent`、`ArkeTypography`、`ArkeShapes`、
  Material3 ColorScheme 映射；状态栏/导航栏图标深浅随主题切换。
- `ui/theme/ArkeUi.kt`：`ArkeDialog`、`ArkePrimaryButton`、`ArkeSecondaryButton`、`ArkeTextButton`、
  `ArkeCard`、`ArkeCardHeading`、`ArkeHairline`、`ArkePaper` 等通用控件。
- `ui/icons/ArkeIcons.kt` / `ArkeFileIconRes.kt`：`ArkeEntryIcon`、`ArkeNameIcon`、`ArkeFileIcon`、
  `ArkeFolderIcon`，扩展名 → 图标查表与 3×5 像素字母绘制。
- `AppSettings` 新增 `themeMode`（`theme_mode`）与 `accent`（`accent`）两项持久化设置。
- 开源声明与文档：重写 `README.md` / `NOTICE` / `THIRD_PARTY_NOTICES.md`，新增本 `CHANGELOG.md`。

### 变更
- 主界面（`BrowserScreen.kt`）：顶栏/菜单/选区栏/剪贴板栏换用 `ic_arke_*` 图标与语义色；列表/网格/照片统一选中淡底、
  圆角与细边；双栏活动栏纸页 `activePaper`；删除确认、重命名、忙碌框、空/错误状态、关于框改 Arke 风格。
- 书签与最近面板、路径跳转、标签条与栏标题（`PlacesUi.kt`）：底部面板 overlay + 12dp 圆角；行图标改为线框；
  路径跳转改为 `ArkeDialog`。
- 搜索（`SearchUi.kt`）：筛选 chips 用强调色淡底；命中高亮改为半透明底色；搜索历史、结果列表去掉行间分隔线；
  搜索行改用文件图标与纸页风格。
- 操作对话框（`OperationDialogs.kt`）：同名冲突、批量重命名、属性页统一为 `ArkeDialog` 与按钮层级。
- 回收站（`TrashScreen.kt`）：纸页列表、`ArkeNameIcon`、危险操作按钮、确认框改 `ArkeDialog`。
- 压缩包页（`ArchiveScreen.kt`）：ground 顶栏、`ArkePaper` 列表、`ArkeNameIcon`、解压按钮改文字按钮、
  进度对话框改 `ArkeDialog`。
- 预览页（`PreviewScreen.kt` / `SpecialPreviews.kt`）：顶栏、进度指示、音频页、PDF 原生翻页、
  不支持格式提示等改用 Arke 配色与 `ic_arke_*` 图标。
- **轻阅 PDF 阅读器适配**（`QingYuePdfReader.kt` 及 `PdfZoomScrollView.kt`、`PdfOverviewSupport.kt`、
  `QingYuePdfOverviewView.kt`）：写死的蓝色强调色 `#4A9BF5` 与蓝灰底色改为 Arke 语义色与用户强调色；
  浅色主题下开启阅读器夜间模式自动切到 Arke 深色语义色；顶/底胶囊改圆角 + 细边；返回/总览/更多换线框图标；
  跳页、添加书签、书签列表、删除书签对话框改 `ArkeDialog`；总览页与快速滚动条底色、纸张、当前页描边和页码
  跟随主题（原生 Canvas 侧新增 `setBackdropColor` / `setAccent` 注入接口）。
- `window_background` 改为浅色 `#F3F3F3`、深色 `#101012`，与 Arke ground 对齐。
- 版本号：`versionCode 16` / `versionName 0.9.0`。

### 说明
- 0.9.0 仅完成 Kotlin 编译与 APK 打包校验，**尚未真机走查**。
- 图标由仓库外的生成脚本从上游 SVG 模板转换，覆盖常用文件类型与界面图标，并非上游全部图标一一对应。

## [0.8.0] — 2026-12-20

### 新增
- **多标签页**：顶部标签条新建 / 切换 / 关闭，每个标签页保存自己的位置栈。
- **双栏模式**：手机上下分栏、宽屏左右分栏；每栏独立路径 / 视图 / 选中 / 搜索；点栏标题切换活动栏；
  选区栏支持「复制到另栏 / 移到另栏」。
- **书签与最近**：底部面板管理书签（收藏当前文件夹、从最近添加 / 清空）与最近 30 个访问目录。
- **路径跳转**：支持绝对路径、`内部存储/…`、SD 卡名、`应用专属目录/…` 与相对路径；跳转后按完整上级链返回。
- **搜索体验**：关键词高亮、最近搜索历史（最多 20 条）、结果显示所在路径。

### 变更
- 每个文件夹分别记住自己的视图与排序，未设置时沿上级继承。

### 说明
- 仅完成 Kotlin 编译与 APK 打包校验，尚未真机走查。

## [0.7.0] — 2026-12-20

### 新增
- **压缩包逐层浏览**：复用 `arke-core::archive`，独立压缩包页面，按路径列目录不整包读入；点内部文件取到缓存直接预览。
- **解压**：解到压缩包旁同名文件夹，后台进度 + 取消，安全路径、不覆盖已有文件；最多同时一个任务。
- **压缩为 zip**：多选底部「压缩」流式生成 zip，可取消，完成后可撤销。
- **相机 RAW 预览**：20 种格式读取内嵌 JPEG 预览、方向与拍摄信息。
- **SVG 预览**：关闭脚本的 WebView 静态渲染。
- Rust 桥接层新增压缩包列目录、后台解压、取单文件能力，`cargo test` 增至 21 项、24 个 JNI 符号。

### 说明
- 尚未真机走查；Rust 重新交叉编译并通过测试。

## [0.6.0] — 2026-12-20

### 新增
- **操作可靠性**：本机同卷删除 / 还原 / 移动直接 `renameTo`；删除、重命名、新建、粘贴后提示条可撤销。
- **同名冲突询问**：保留两者（自动加序号）/ 覆盖已有项目 / 跳过这一项 / 取消剩余操作，可全部应用；
  覆盖文件夹有警示；文件夹粘贴进自身有防护。
- **批量重命名**：加序号 / 查找替换两种规则，实时预览，自动避让重名。
- **属性页**：流式 SHA-256、文件夹条目数与总大小统计。

### 说明
- 尚未真机走查。

## [0.5.4] — 2026-12-20

### 新增
- 集成**轻阅版 PDF 阅读器**（移植自 `sslongxx/qingyue`，MIT）：连续滚动、16%–400% 双指缩放、双击缩放、
  页面总览、跳页、书签、右侧快速滚动条、三档夜间模式、适应宽度、锁定倍率、阅读常亮、按文档记住页码与倍率。
- 设置里可在「轻阅版」与 Arke 原生逐页预览之间切换（默认轻阅版）。

### 修复
- 修复轻阅版 PDF 报 `File descriptor not seekable`：同一视图只打开一次，使用 `dup` 独立 fd 并校验代次；
  SAF 文档先流式复制到缓存再打开。
- 重做底部倍率胶囊：去掉默认滑块与刻度圆点，改为「− / 细轨道滑块 / ＋ / 百分比 / 分隔线 / 页码胶囊」，
  拖动与点按吸附到最近档位。

### 说明
- 未包含轻阅的 PDF 内部链接跳页；其余功能尚未实机走查（fd 问题已经真机确认修复）。

## [0.4.1] — 2026-12-20

### 修复
- 修复 `Thumbnails.decode` 与 `imageRatio` 中 `inJustDecodeBounds` 的误判导致图片预览/缩略图报「无法解码」。
- 增加 Android 9+ `ImageDecoder` 兜底，支持 HEIC / AVIF 等 BitmapFactory 无法解码的格式。

## [0.4.0] — 2026-12-20

### 新增
- 列表 / 网格 / 照片三种视图：网格自适应列数，照片视图按月分组并按原比例完整显示。
- 缩略图：图片（含 EXIF 方向）、视频首帧、PDF 首页、文件夹四宫格拼图。
- 每文件夹记住视图与排序，沿上级继承。
- 历史版本 0.4.x 起增加以上能力，尚未实机走查。

## [0.3.0] — 2026-12-20

### 新增
- **全盘持久索引**（`arke-core::index_service`）：内部存储 / 可移除卷后台建索引，缓存于应用私有目录，
  启动直接加载并增量刷新；「全盘搜索」即输即搜，支持拼音、模糊与 `ext:` `size:` `dm:` `type:` 筛选；
  菜单可手动重建。

### 说明
- 已在真机确认（存储位置页显示已索引 6914 项，覆盖内部存储与存储卡）。

## [0.2.0] — 2026-12-20

### 新增
- 所有文件访问权限引导（Android 11+ `MANAGE_EXTERNAL_STORAGE`，Android 8–10 旧版权限）。
- 存储位置首页：内部存储、可移除 SD 卡、应用专属目录。
- 基础目录浏览、多选与常用文件操作、自建回收站（还原 / 永久删除 / 清空）。

### 说明
- 权限与基本浏览已由用户真机确认正常。

## [0.1.0] — 2026-12-20

### 新增
- Rust JNI 桥接层接入：复用 `arke-core` / `arke-formats`，完成交叉编译脚本与预编译 `.so` 打包。
- Kotlin + Compose 工程骨架、文本 / Markdown / Office / EPUB / 图片预览。

## [0.0.1] — 2026-12-20

### 新增
- 项目起步：Android 毛坯工程与首个可安装 APK。

---

[0.13.0]: https://github.com/sslongxx/AAA-Naiwa-Manager/releases/tag/v0.13.0
[0.12.0]: https://github.com/sslongxx/AAA-Naiwa-Manager/releases/tag/v0.12.0
[0.11.1]: https://github.com/sslongxx/AAA-Naiwa-Manager/releases/tag/v0.11.1
[0.11.0]: https://github.com/sslongxx/AAA-Naiwa-Manager/releases/tag/v0.11.0
[0.10.3]: https://github.com/sslongxx/AAA-Naiwa-Manager/releases/tag/v0.10.3
[0.10.2]: https://github.com/sslongxx/AAA-Naiwa-Manager/releases/tag/v0.10.2
[0.10.1]: https://github.com/sslongxx/AAA-Naiwa-Manager/releases/tag/v0.10.1
[0.10.0]: https://github.com/sslongxx/AAA-Naiwa-Manager/releases/tag/v0.10.0
[0.9.1]: https://github.com/sslongxx/AAA-Naiwa-Manager/releases/tag/v0.9.1
[0.9.0]: https://github.com/sslongxx/AAA-Naiwa-Manager/releases/tag/v0.9.0
