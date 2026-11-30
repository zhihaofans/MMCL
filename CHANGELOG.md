# 更新日志

本文件的格式遵循 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，
版本号遵循 [语义化版本](https://semver.org/lang/zh-CN/)。

## [Unreleased]

### 变更

- 实例页新增「诊断」：读取最新 `crash-reports/crash-*.txt`，归类内存不足、Java 版本、
  缺少依赖、Mod 冲突、图形/驱动、Mixin 失败等常见原因，显示证据行并支持复制完整报告
- 修复首次向导的下载源持久化：即使不再点一次已选中的源，Skip/Next/Finish 也会写入
  `version.source`；BMCLAPI 插件优先级 10 → 200，官方源默认在前，镜像作为回退
  （`source-bmclapi` 升到 0.0.4）
- 内容页 Mod 更新检查：读取本地 `mods/` 的 SHA-1，向 Modrinth 查询匹配当前加载器/游戏版本的最新版本；
  可一键更新（下载后删除旧文件），检查结果只对当次列表有效
- 版本流程：版本号只在发版提交统一修改；插件 `minLauncherVersion` 不得高于当前启动器版本
- README 记录 0.0.8 发布结果与 Linux 待复测项（仅文档）
- Linux 验证结果：Debian 13 到标题画面且关窗退出正常；Ubuntu 22.04 上官方 0.0.8 deb
  可干净安装（0.0.7 因 t64 依赖装不上）；README 测试状态已拆分记录

## [0.0.8] - 2026-11-29

### 新增

- README 增加「系统要求」（启动器 + Minecraft 26.x 官方最低/推荐）；内置 `ui-about` 插件
  （0.0.3）的关于页显示本机系统/CPU/内存与 26.x 最低配置提示（只提示不拦）；
  修复物理内存读取（走公开接口，macOS/Linux 命令回退），jlink 增加 `jdk.management`
- 内容页新增已安装 Mod 管理：列表（读取 `fabric.mod.json` 的名称/版本）、
  启用/停用（`.jar` ↔ `.jar.disabled`）、删除确认、同 id 冲突标记；
  core 新增 `ModManager` 与 4 个测试
- 内置 `update-checker` 插件：新增「更新」页，检查启动器与插件更新；
  启动器只打开发布页，非内置插件可直接下载新 JAR（SHA-256 校验）并提示重启
- CI 生成 `update-index.json`（启动器版本 + 非内置插件 id/version/sha256）并随 Release 分发，
  更新检查不调用 GitHub API
- 仓库采用 **MIT** 许可证，补充 README（下载/支持范围/构建）
- 插件页新增「安装插件…」：选择本地 JAR 复制到 `<数据目录>/plugins/`，提示重启后生效；
  无源引导不再要求本地编译，改为打开 GitHub Release / 复制下载页地址
- 内容页 + `download-modrinth` 插件（0.0.1）：按实例的加载器与游戏版本搜索 Modrinth，
  列版本、安装 mod 到实例 `mods/`，自动解析必需依赖（如 Fabric API），已存在文件不覆盖
- `ContentSource` 能力：内容插件只返回搜索/版本/文件地址与哈希，下载与依赖解析由 core 负责
- `Plugin.minLauncherVersion`：插件可声明最低启动器版本，低于要求时拒绝加载（`INCOMPATIBLE_LAUNCHER`）；
  `download-modrinth` 要求 MMCL ≥ 0.0.8
- 存储页：统计实例、游戏版本、加载器版本、Java 运行时与共享资源（libraries/assets/cache/logs/plugins）
  的占用；可删除未使用内容，删除前检查实例引用、版本继承、游戏运行状态与受保护运行时，
  并显示将释放的空间；支持清理缓存
- 下载页新增「下载列表」：集中展示所有任务（排队/进行中/完成/失败/取消），
  支持取消、重试失败任务、清理单个或全部已结束任务

### 变更

- 非内置插件补充 `minLauncherVersion`：`auth-microsoft` 0.0.6、`loader-fabric` 0.0.7、
  `source-bmclapi` 0.0.7（三个插件升到 0.0.3）；`download-modrinth` 要求 0.0.8
- Release 的 `SHA256SUMS` 改为覆盖全部资产（平台安装包 + 插件 + `update-index.json`），
  不再只有插件 JAR；发布时由 publish job 重新生成

### 修复

- Linux：关闭窗口后 JVM 进程可能残留（窗口消失但进程还在）；关闭回调在 `manager.close()`
  后显式 `exitProcess(0)`
- Linux deb 兼容 Ubuntu 22.04：把 24.04 的 `libasound2t64` / `libpng16-16t64` 依赖补成
  “t64 或旧包名”二选一，并让精简系统上的 `xdg-desktop-menu` 失败不阻塞安装配置

## [0.0.7] - 2026-11-23

### 新增

- `locale-zh-tw` 插件补全为 288 条台湾用语翻译（原仅 55 条），新增 `verifyLocaleKeys`
  校验 en / zh-CN / zh-TW 的 key 与占位符一致（`packagePlugins` 依赖）
- 实例卡片「目录」菜单：打开游戏目录 / mods / resourcepacks / shaderpacks / saves
  （目录不存在时自动创建）
- `UrlMirror` 能力：镜像插件可改写下载地址；`source-bmclapi` 注册 Fabric Maven → BMCLAPI
  （实测 JAR 与官方字节一致；BMCLAPI 不代理 `.sha1`，哈希仍取官方）
- `loader-fabric` 库归一化：写入 `downloads.artifact`（含 sha1/size），缺 sha1 时取官方 `.sha1`，
  并应用镜像；`source-bmclapi` / `loader-fabric` 升到 0.0.2
- 游戏页「新建实例」支持 Fabric 加载器：调用 `loader-fabric` 插件生成 overlay、
  写入 `versions/<id>/`、加入下载队列并创建实例；镜像/缺字段等警告显示在状态栏
- `loader-fabric` 插件：查询 Fabric meta（官方优先、BMCLAPI 回退）、选 stable loader、
  校验 profile 并返回 overlay 版本 JSON；安装编排与写盘仍由启动器负责
- 实例「参数」对话框支持重命名：只改展示名，实例 id 与目录不变
- 游戏页「新建实例」：扫描 `versions/` 里已安装的版本创建实例（可选名称），
  不再只能靠首次启动向导创建
- 设置 → Java 运行时：可选「按需下载（默认）/ 自动准备自带 JDK」（`java.runtime.policy`）；
  按需下载只在自带 JDK 存在时优先用它，否则用系统 JDK；自动准备会在缺失时先下载
  `<dataDir>/runtime` 下的 JDK，失败或没有运行时来源时回退系统 JDK
- 设置页可直接下载「最新正式版所需的 JDK」（显示进度，按来源插件逐个尝试），
  已下载的版本在设置里可见；下载后检测器优先使用自带运行时

### 修复

- i18n 补齐与统一：补上 `instances.java.auto_prepare`（缺失时界面会显示原始 key）；
  三种语言统一「退出码 / 模组 / 认证插件 / 资料夹」等说法；英文把 `ships endpoints` 改为
  `does not include any download sources`；zh-TW 按台湾用语打磨 15 处
- macOS 原生标题栏没有跟随主题：系统浅色 + 深色主题时标题是黑字、看不清。
  实测 JDK 27 不支持 `apple.awt.windowAppearance`，改为隐藏原生标题
  （`apple.awt.windowTitleVisible=false`），由顶栏用 Compose/主题色绘制「MMCL vX.Y.Z」
- 下载的 JDK 解压时没有还原 tar 的 POSIX 权限，`bin/java` 变成不可执行，
  启动游戏时进程根本起不来（也没有游戏日志）；现在按条目 mode 还原，并兜底给 `bin` 下文件加可执行位
- 同一实例（或任何实例）在游戏运行期间禁止再次启动，按钮禁用并在入口做并发检查，
  避免连点拉起多个游戏进程
- Java 运行时选择：原来取第一个「大版本 ≥ 需求」的候选，机器上同时装了 25/27 时会拿 27 跑
  需要 21/25 的版本（实测 1.21.11 出现 LWJGL JNI 与 JNA restricted method 警告）；
  现在优先精确版本、没有时选最接近的更高版本；macOS 上枚举「已安装的全部 JDK」而不是只查精确版本
- 首次启动向导之前只按 `isRelease` 过滤版本，能选到 1.21.x 等旧大版本并安装/启动；
  现在与下载页一致，只列最新正式版系列，安装前再校验一次，不支持的版本会明确提示
- 游戏页启动/修复实例时补支持范围校验：清单里能查到的旧大版本或快照直接拒绝启动/修复；
  清单还没加载时先按需拉一次再判断（之前依赖异步加载，点得快仍能绕过），
  只有确实没有下载源、无法判断时才放行本机实例

## [0.0.6] - 2026-11-20

### 新增

- 插件页：状态标签本地化（不再直接显示 `ENABLED`），并支持点击启用/禁用；
  禁用写入 `plugins.disabled`，**重启后生效**（不做运行中热卸载）
- 插件加载完整性：加载时算 JAR 的 SHA-256 并校验签名，签名无效直接拒绝；未签名允许但插件页标记；
  同 id 多版本按语义化版本选最高，同版本不同内容保留先发现的，冲突 JAR 列在插件页
- 首页/顶栏皮肤头像：认证插件通过 `AuthProvider.skinUrl` 提供档案里的皮肤地址，
  启动器下载后裁出 8×8 脸部按像素风放大显示；`dataDir/cache/skins` 磁盘缓存 + 内存缓存，
  加载失败或离线账户显示首字母占位头像
- 非内置插件 JAR 随 Release 发布（8 个 + `SHA256SUMS`，CI 从 tag 构建并上传；内置三个仍随 app 打包）
- `./gradlew verifyPluginVersions` 校验插件两处版本号一致，`packagePlugins` 依赖它

### 变更

- `LoaderInstaller` API 重做：`listVersions` + `install` 返回 overlay 版本 JSON 与警告，
  插件不再直接写实例目录；删除旧的 `install(mc, targetDir)`，`ApiLevel.CURRENT` 升到 2（API-BREAK）
- `auth-microsoft` 插件升到 **0.0.2**：登录/刷新时把皮肤地址随令牌一起落盘（`tokens.properties`），
  渲染头像不再发网络请求；旧登录态启动时后台补齐一次，皮肤地址统一升级为 https
- Release 正文附带全部资产的 **SHA-256**（发布前 CI 下载资产计算并写入，再解除草稿）；
  插件另有 `SHA256SUMS` 文件
- 内置插件 `auth-offline` / `theme-sakura` / `ui-about` 版本升到 **0.0.2**（0.0.4 之后有改动但版本未升的历史遗留）

## [0.0.5] - 2026-11-19

### 新增

- 设置 → 账户：可选择启动时使用的认证方式（自动 / 微软 / 离线，`auth.activeProvider`），
  并可直接修改离线玩家名（`player.name`）；选中的账户未登录时自动回退到可用账户
- 首次启动向导：下载源 →（可选）Java 运行时来源 → 选版本 → 安装并自动创建实例；
  没有下载源时给安装指引，可整体跳过（写 `ui.onboarded`，之后不再自动弹出），
  设置页「关于」下方可重新打开
- 插件设置页：新增 `SettingsSection` 能力 + `SettingItem`（文本 / 开关 / 单选），
  插件声明设置项、`app` 在「设置 → 插件设置」统一渲染并读写 `SettingsService`，
  非 UI 插件也能有设置页；`auth-microsoft` 据此暴露 client ID（离线玩家名在「设置 → 账户」）
- `source-bmclapi` 插件：版本清单、版本 JSON、库、client jar、资源对象全部走 BMCLAPI 国内镜像；
  新增 `VersionManifestSource.resolveUrl`（普通文件地址改写，默认不改）与 `attribution`（来源标注），
  设置页下载源列表与下载页会显示「资源来自 BMCLAPI」（其使用条款要求标明出处）
- `auth-microsoft` 插件：微软账号设备码登录（`XboxLive.signin offline_access`），
  登录后过 Xbox Live → XSTS → Minecraft Services → 游戏权益 → 档案，拿到的会话注入 `${auth_access_token}`；
  刷新令牌存插件数据目录（`tokens.properties`，权限 0600、原子替换），过期时启动前静默刷新；
  新增账户页（登录状态、显示验证码、打开浏览器、退出登录），登录任务挂在插件作用域，切页面不中断；
  已用真实账号端到端验证：登录后成功启动 26.3 进入世界
- `AuthProvider.isSignedIn`（默认 `true`）：启动器只在已登录的认证方式里选，
  装了微软插件但没登录时不会把离线账户挤掉

### 修复

- 文件下载：上次中断留下的临时文件已经和远端一样长时，续传会一直收到 **HTTP 416**；
  现在遇到 416 直接丢弃本地内容从头下载
- 文件下载：镜像缺少某个对象（实测 BMCLAPI 缺 `log_configs` 时返回 404）时，
  现在会回退到版本 JSON 里的原地址（`VersionManifestSource.resolveUrl` 改写过的地址都保留原地址作为回退）
- 首页 / 游戏页的账户名：登录微软账号后仍显示离线玩家名（`player.name`，默认 `Player`）；
  新增 `AuthProvider.accountName`（默认 `null`），已登录时优先显示账户的游戏内名称
- 微软登录：设备码轮询时微软用 **HTTP 400** 返回 `authorization_pending`，之前被当成网络错误，
  用户还没在浏览器确认就提示「网络请求失败」；现在 400 按错误信封解析，等待期间保持「等待完成登录」
- 设置页「跟随系统」行的副标题显示的是当前生效语言（选 English 就变 `en`），应固定为系统语言；改用 `LocaleController.systemLocale()`
- 英文界面残留中文：设置页「未安装下载源插件」提示、字体 / 背景图文件对话框标题、安全模式徽标改为走 i18n；
  内置插件的展示名（离线账户、Mojang 官方、国内镜像源、樱花主题、foojay 等）改为跟随 `PluginContext.locale`，
  切到英文后不再出现中英混排

### 变更

- `auth.microsoft.clientId` 从账户页输入框迁到「设置 → 插件设置 → 微软账号」，与其它插件设置统一入口；
  账户页只显示是否已配置
- 离线玩家名从 `auth-offline` 的插件设置区移到「设置 → 账户」，避免同一个键出现两处
- 打包流程：推 tag 时三平台构建完直接上传到 GitHub Release（先建草稿，全部成功才解除草稿），
  不再使用 Actions artifact 中转，避免安装包把 artifact 存储额度占满；
  手动触发可指定 tag，并校验 tag 与 `gradle.properties` 版本一致

## [0.0.4] - 2026-11-03

### 新增

- 插件可跟随语言：`PluginContext.locale` 给非 UI 插件读当前语言；`api-ui` 新增 `LocalLauncherLocale`，
  UI 插件在组合中读取即可随语言切换重组；`UiPage.LocalizedTitle()` 支持插件页面标题本地化
  （内置 `ui-about` 插件已按此本地化关于页、首页卡片与状态栏标记）
- 插件元信息：`Plugin` 增加 `title`（展示名，缺省用 id）、`author`、`icon`（`PluginIcon` 语义枚举），
  插件页改为显示「图标 + 展示名 + id · 版本 · 作者」；9 个现有插件补齐元信息
- 示例插件 `plugins/locale-zh-tw`（不内置）：繁體中文（台灣）语言包，覆盖当前全部 key，
  演示 `LocalePack` 扩展点；缺译时回退到内置简体中文、再回退英文
- 插件 API 级别：`api` 新增 `ApiLevel.CURRENT` 与 `Plugin.apiLevel`，插件声明自己按哪一级 API 编译；
  启动器**拒绝加载要求高于当前的插件**（状态 `INCOMPATIBLE_API`，日志写明需要的级别），未声明的旧插件按兼容处理并告警
- 界面多语言：内置 **英文 / 简体中文**，缺省跟随系统（`zh*` → 简体中文，其余 → 英文）；
  设置页「外观 → 语言」可手动切换并立即生效。壳层（导航、顶栏、状态栏）与设置页已迁移，
  壳层、设置页、首页、游戏、下载、插件页与日志面板/空源引导全部迁移完成；缺翻译的 key 回退英文，不会显示空白
- `LocalePack` 扩展点：插件可注册额外语言包覆盖/补充文案，key 用层级命名（`page.settings.title`）
- 自定义背景图：设置页「外观 → 背景图」可选 .png / .jpg / .jpeg / .webp，整窗铺满；
  导航栏、状态栏与根面板自动转半透明保证文字可读，图片无效时退回主题（`ui.background.image`）
- 自定义字体：设置页「外观 → 字体」可选 .ttf / .otf / .ttc，选中后界面立即重排；
  文件被删或损坏时自动退回系统默认，不会让启动器起不来（`ui.font.file`）
- 界面缩放覆盖：`MMCL_UI_SCALE`（或 `-Dmmcl.uiScale`）可指定 0.5–4.0 倍缩放，
  用来兜底 Linux 上 GTK 分数缩放下 JDK 只报整数倍、界面偏小/发糊的问题
- 窗口自适应：按宽度分三档（<900dp 折叠成纯图标导航、<1280dp、≥1280dp），
  窗口最小尺寸随屏幕可用工作区动态夹取，高缩小小屏上不会再出现"最小尺寸比屏幕还大"
- 窗口状态记忆：大小、位置、最大化跨启动保留；拔掉外接屏或改了分辨率后再启动，
  越界坐标自动退回居中（`window.*` 设置项）
- macOS 透明标题栏：内容延伸到标题栏，只保留原生红黄绿按钮，缩放 / 阴影 / 全屏仍由系统处理；
  Windows / Linux 保留系统标题栏（无边框自绘的代价太大，暂不做）

### 变更

- Windows 安装位置改为 **per-user**（`%LOCALAPPDATA%\MMCL`，免管理员），需要安装时不再提权；
  `0.0.2` 是 per-machine（装进 `C:\Program Files`），两者属于不同安装上下文，**从 0.0.2 升级需先手动卸载旧版**；
  数据目录 `%APPDATA%\MMCL` 不受影响，卸载不会丢实例与设置（详见 `BUILD_WINDOWS.md` §5.7）

## [0.0.3] - 2026-11-03

### 新增

- 空下载源引导：首页 / 下载页 / 游戏页在没有任何 `VersionManifestSource` 时给出三步说明
  （编译 `source-mojang` → 放进插件目录 → 重启），带「打开插件目录」与「复制命令」按钮
- 实例「校验/修复」：按 SHA-1 重新核对共享文件，完好的跳过、缺失或损坏的重下，任务走后台下载队列
- 启动参数面板：每个实例可覆盖堆上限、额外 JVM 参数、额外环境变量（`KEY=VALUE` 每行一条），
  环境变量在拉起游戏进程时注入
- 日志面板：新增「复制」「导出…」「停止」「强制结束」；强制结束用于游戏卡死、`stop()` 不生效时
- 断点续传：下载重试从已写长度用 `Range` 续传，服务器不支持时自动整份重下；SHA-1 不符的残留会被清掉
- Windows 安装包配置：`windows { upgradeUuid（固定）, menuGroup, perUserInstall, dirChooser }`
- GitHub Actions 三平台打包（`.github/workflows/package.yml`）：手动触发或推送版本 tag 时产出
  dmg / msi / deb 并上传 artifact；macOS job 额外用 JDK 27 打包，三个平台版本号一致（真实版本）
- 三平台安装包首次出包成功：`workflow_dispatch` 运行 `41431690295` 产出 macOS dmg / Windows msi /
  Linux deb 三个 artifact，均可下载

### 修复

- Linux「打开插件目录」：优先系统文件管理器（Thunar 等），找不到再退回 `xdg-open`，避免被 `$BROWSER` 当成网页打开
- 版本映射只在手动 `-PpackageJdk` 指定 JDK < 27 且在 macOS 打包时触发（实测 JDK 21 同样拒绝 0.x）；
  默认 JDK 27 下三平台都不映射
- Windows MSI 打包失败：安装包元信息里的中文超出 MSI 数据库代码页 1252，`light.exe` 报 LGHT0311；
  打包用的 `description` 改为 ASCII，界面内中文不受影响
- `DirectoryLauncherTest` 的期望值改用 `Path.toString()`，Windows 上不再因 `/` 与 `\` 差异失败
- 运行时来源解析不再静默吞异常：记录来源 id 与原因，且只捕获 `Exception`
- 安装器对插件提供的 `fileName` 只取 basename 并走路径校验，防止写出临时目录
- 平台校验把空的 `OS_NAME` / `OS_ARCH` 视同缺失，不再误杀合法运行时
- 运行时来源回退覆盖**安装阶段**失败：来源给错平台的包时自动尝试下一个来源

### 变更

- 构建工具链升级到 **JDK 27**（`jvmToolchain(27)`，字节码目标仍是 17）：编译与 jpackage 共用
  同一个 JDK，三平台安装包版本号统一为真实版本；CI 也只装 JDK 27

- 设置页「Java 运行时来源」增加「自动（按优先级）」选项，选错可一键回到自动
- 「打开插件目录」移到 IO 线程执行，不再阻塞界面
- 运行时安装按魔数识别 zip / tar.gz：来源把格式标错也能正确解压
- 文档重整：`TODO.md` 补可玩闭环、启动参数／日志／修复、整合包与阻塞决策；去掉对其它启动器项目的对照表述（含 `UI_DESIGN.md`／`CHANGELOG` 历史措辞）

## [0.0.2] - 2026-11-01

### 新增

- 下载失败重试：单文件最多 3 次、指数退避；只重试网络错误 / 429 / 5xx，404/403 与 SHA-1 不符不重试
- 下载限速：设置页「限速（KB/s）」写入 `download.maxKbPerSecond`，所有并发下载共享一个令牌桶
- Java 运行时下载：`JavaRuntimeProvider` 扩展点 + core `JavaRuntimeInstaller`
  （下载 → 校验 SHA-1 → 解压 zip/tar.gz → 校验 `release` 版本 → 安装到 `runtime/<os>-<arch>/jdk-<major>/`）；
  缺少 Java 时游戏页可直接下载并自动重试启动
- `plugins/runtime-adoptium`：Adoptium Temurin 来源示例（不内置，需单独安装）
- `UiWidget` / `UiSlot` 插槽小部件：插件可往顶栏（`TOP_BAR`）、状态栏（`STATUS_BAR`）、
  首页卡片区（`HOME`）加内容；`UiRegistry` 统一收集、去重、排序，安全模式全部忽略
- `plugins/ui-about` 注册一张首页卡片与一个状态栏标记，作为 widget 示例
- 首页（默认页）：账户与下载源状态、最近实例（最多 3 个，可一键启动）、快捷入口
  （安装新版本 / 下载 / 插件 / 设置）；「启动」跳转游戏页执行，日志与停止只有一份实现
- `Instance` 增加 `lastLaunchedAtEpochMillis`（旧 `instances.json` 直接用默认值 0 兼容），
  `InstanceService` 增加 `markLaunched(id)` 与 `recent(limit)`，启动成功后自动记录
- `BUILD_WINDOWS.md`：Windows 上的编译、测试、运行与打包手册
- `BUILD_WINDOWS.md` 增补「编译并安装插件」：内置 / 非内置插件对照表、`gradlew :plugins:<name>:jar`、
  复制到 `%APPDATA%\MMCL\plugins` 后重启验证，以及 JAR 声明、多版本、Compose 冲突三个坑
- Java 运行时来源可选：「设置 → Java 运行时来源」列出已装插件注册的来源，点击即写入 `java.runtime.provider`；
  `JavaRuntimeProvider` 增加 `priority`（默认 100），用户没选时按优先级自动挑，插件卸载后设置自动失效
- `plugins/runtime-foojay`（不内置）：通过 foojay Disco API 一次提供 Zulu / Liberica / Microsoft / Corretto /
  Dragonwell / Oracle OpenJDK 多个发行版，已自动按宿主 `os`/`arch` 过滤，不再自己拼压缩包名
- 设置页新增「打开插件目录」按钮：按平台用 `open` / `explorer.exe` / `xdg-open` 打开插件目录，目录不存在时先创建；
  打不开就在按钮下方显示原因，不弹错误框也不中断界面
- `plugins/runtime-mirror`（不内置）：国内镜像来源——清华 TUNA / 中科大 USTC 的 Temurin、
  华为云的 Oracle OpenJDK。镜像站没有"最新版"接口，插件读目录列表按版本号挑最高的包
- 下载 Java 时按来源顺序逐个尝试：来源不支持该平台或请求失败就换下一个，用第一个能给出的，
  镜像站缺某个平台的包时不会直接报"该来源不支持"

### 修复

- `app/build.gradle.kts` 不再在配置阶段强查 JDK 27 工具链：`launcherFor{...}.getOrNull()` 在找不到匹配
  工具链时实际会抛 `ToolchainProvisioningException`，导致没有 JDK 27 的机器连 `help` 都跑不了；
  现改为捕获异常，并按**实际打包 JDK 的主版本**决定是否把 `0.x` 映射成 `1.x`
- `-PpackageJdk` 支持 JDK 根目录 / `bin` 目录 / `java` 路径三种写法；路径非法时打告警并继续，
  不再退化成 `Task 'Files\Eclipse' not found` 这种误导性报错
- 打包格式按宿主平台选择（Windows `Msi` / macOS `Dmg` / Linux `Deb`）：原脚本硬编码 `Dmg`，
  Windows 上 `packageMsi` 任务根本不存在
- 测试跨平台化，修复 Windows 上 4 个失败：`MinecraftLauncherTest` 不再依赖 `/bin/sh`
  （改用当前 JDK 的单文件源码模式造进程），`LaunchCommandBuilderTest` / `JavaRuntimeInstallerTest`
  的路径断言先统一分隔符再比较
- `BUILD_WINDOWS.md` 修正渲染测试的描述：`AppShellRenderTest` 实际是 11 个用例（不是 10 个），
  且用 `ImageComposeScene` 离屏渲染、不创建窗口，headless 环境同样能跑（附软件渲染的开启方式）
- Java 运行时安装前校验平台：读取压缩包内 `release` 的 `OS_NAME` / `OS_ARCH`，与宿主不符就拒绝安装并说明原因。
  此前只校验大版本，macOS arm64 上装了 x64 的包也能装进去，要到启动游戏才因架构不兼容而崩

### 移除

- `hello` 示例插件不再随应用内置（模块保留，开发时可手动安装）
- 删除 `GamePrepCard` 与渲染测试里的安装演示：下载页的版本行/任务行已接管，
  组件只剩截图用途；同时清理不再使用的测试桩

## [0.0.1] - 2026-11-01

第一个可玩的版本：能构建、能跑、能加载插件、界面可换肤、能下载并校验游戏文件，
并在 macOS Apple Silicon 上**真实启动 Minecraft `26.3`**（内置离线账户、多实例、游戏日志）。

### 新增

- 仓库文档：`AGENTS.md`、`ARCHITECTURE.md`、`PLUGIN_DEV.md`、`UI_DESIGN.md`、`TODO.md`、`CHANGELOG.md`
- Gradle 多模块：`api` / `api-ui` / `ui-kit` / `core` / `app` / `plugins:hello|ui-about|theme-sakura`；
  启动器版本单一来源 `gradle.properties`
- `api`：`Plugin`、`PluginContext`、`LauncherInfo`、`EventBus`、`ServiceRegistry`、`SettingsService`、
  能力接口（`AuthProvider` / `DownloadSource` / `LoaderInstaller`）、内置事件
- `core`：`ServiceLoader` 插件发现、依赖拓扑排序（含循环/缺失标记）、生命周期异常隔离、
  事件总线、服务注册表、跨平台数据目录、内置插件同步（带清单清理）、`FileSettingsService`
- `app`：外壳布局（左导航 / 顶栏 / 内容区 / 状态栏），内置 游戏 / 下载 / 插件 / 设置 四页
- `api-ui` + `ui-kit`：`UiPage` / `AppNavigator` / `LauncherTheme` 契约，以及调色板、图标映射、
  `PageScaffold`、`EmptyState`、`SimpleLauncherTheme`
- 主题：`ThemeController` 热切换 + 持久化，内置深色/浅色；插件主题示例 `plugins/theme-sakura`
- UI 插件示例 `plugins/ui-about`（往导航栏加一页）
- 安全阀：`--safe-mode` / `MMCL_SAFE_MODE=1` 跳过全部插件主题与页面
- 构建校验 `:app:verifyPluginJars`：插件 JAR 禁止打包 `androidx/compose/**`
- 无头渲染测试 `AppShellRenderTest`，截图输出到 `app/build/screenshots/`
- 版本清单：`VersionManifest` 模型 + `VersionManifestService`（多源逐个尝试、30 分钟缓存、
  离线回退到过期缓存、临时文件 + 原子写盘；脏 JSON 不落盘）
- `api`：`VersionManifestSource` 能力接口，源完全由插件提供
- 插件 `plugins/source-mojang`（0.0.1）：Mojang 官方源，**不进入 `builtin-plugins/`，需另行安装**
- 游戏页：有源时可刷新版本清单并显示最新正式版/快照；无源时提示安装版本源插件
- 设置页：下载源列表与当前缓存来源，可切换优先源（`version.source`）
- 下载引擎：`HttpTransport` / `JdkHttpTransport`、`FileDownloader`（并发、SHA-1 校验、
  临时文件 + 原子落盘、跳过已校验文件、拒绝路径穿越）
- 版本详情：`VersionDetail` 模型 + `VersionDetailService`（按清单 URL 拉取、本地缓存、坏缓存自愈）
- 文件规划：`GameFilePlanner`（客户端 JAR、按平台 `rules` 过滤的库、资源索引、日志配置；
  natives/classifiers 只告警不下载）
- 编排：`GameInstaller`（`plan` 只规划，`install` 规划 + 下载）
- 游戏页 UI 接线：最新正式版卡片提供「检查文件」「下载游戏文件」，带确定性进度条、
  失败原因与跳过项提示；字节数按 MB/KB 格式化
- Java 运行时检测：`JavaRuntimeDetector` 按「设置指定 → 自带 runtime → `JAVA_HOME` →
  `PATH` → macOS `java_home`」顺序找够用的 JDK，只读 `release` 文件判版本（不拉起进程），
  `1.8.0_392` 归一为 8
- 游戏页准备卡片显示 Java 状态：`Java 21（系统 JDK）` 或 `缺少 Java ≥21` 提示
- 测试：用 JDK 内置 `HttpServer` 跑通"详情 → 规划 → 下载 → 校验"全链路；
  `MMCL_NET_TESTS=1` 可跑真实 Mojang 冒烟
- 版本支持策略：`VersionSupport` 按「最新正式版 + 同主版本系列」判定；版本清单里标注
  `支持 / 不受支持`，快照与旧大版本只展示、不可下载或启动
- 平台策略：macOS 仅 Apple Silicon（Intel Mac 启动时告警但不拦），Windows 默认目标 Win11
- 启动执行链：`LaunchRequest` / `LaunchCommandBuilder`（`arguments` 按 rules/features 求值、
  占位符替换、classpath 拼接、log4j 配置、离线 UUID）/ `MinecraftLauncher`（起进程、逐行日志、
  `GameLaunching` / `GameExited` 事件、停止游戏）
- natives 按库名架构标识过滤（`natives-macos` vs `natives-macos-arm64`），规划与 classpath 共用同一份过滤结果
- 游戏页：下载完成后出现「启动游戏 / 停止游戏」与运行状态
- 冒烟门槛改用 Gradle 属性：`-Pmmcl.netTests=1`（真实清单）、`-Pmmcl.realLaunch=1`（真实下载并启动）
- 离线账户改为内置插件 `plugins/auth-offline`：读设置 `player.name` 生成离线 UUID、token `0`、
  `userType=legacy`；随应用分发（`builtin-plugins/`），可删除或禁用
- `api`：`AuthProvider` 增加 `displayName` / `priority` / `createSession`，
  `Account` 增加 `accessToken` / `userType`（都有默认值）
- core 启动链不再内置离线占位：`LaunchRequest` 改收 `Account`，删除 `offlineUuid()`；
  没有认证插件时启动被拦下并提示
- `hello` 示例插件不再注册 `AuthProvider`，避免示例抢占真实能力
- 下载页接通：版本清单 + 安装/修复共享文件（自动建实例开关），版本列表可滚动、
  支持「正式版 / 快照 / 全部」筛选，无源时引导去设置装插件；
  游戏页只保留实例、启动与日志，缺文件时显示徽标/横幅并跳转下载页
- core 新增 `DownloadsService`：串行任务队列、同版本去重、`StateFlow` 暴露状态，
  任务属于应用级作用域，**切页不取消**；状态栏显示下载进度
- core 新增 `Installer` 接口（`GameInstaller` 实现），便于测试与后续加载器复用队列
- 页面间用 app 内部 `NavigationIntent` 传递“去下载某版本”，不改 `api-ui` 的 `AppNavigator`
- macOS 打包：`:app:packageDmg` / `:app:createDistributable`；`bundleID = dev.mmcl.launcher`、
  dock 名；打包优先使用 JDK 27（jpackage 24~26 拒绝 `0.x` 版本，JDK-8380634 在 27 修复），
  找不到 27 时才退回 `1.x` 映射；jlink 补齐
  `java.naming` / `java.sql` / `java.net.http` / `jdk.crypto.ec` / `jdk.unsupported`
- 资源对象下载：`AssetIndex` 模型 + `AssetPlanner`；来源插件新增 `assetObjectUrl(hash)` 能力
  （官方源返回资源 CDN 地址），补齐 `assets/objects` 后游戏不再因缺贴图崩溃（实测 5147 个对象 / 473MB）
- 游戏日志面板：实例卡片下方展开，500 行环形缓冲、自动滚到底、显示运行中/退出码、可清空；
  日志来自 `LaunchSession.output`（`SharedFlow<String>`），同时保留 `snapshot()` 供补齐历史
- 完整游戏日志落盘 `<dataDir>/logs/latest.log`（每次启动覆盖，退出前 flush，保留原始 log4j2 XML）
- 日志格式化：`GameLogFormatter` 把 log4j2 XML 事件合并成
  `[时间] [线程/级别] [类名] 消息`，异常堆栈缩进保留；解析失败退回原始内容，界面与缓冲用可读行
- 启动前检查共享文件：客户端 JAR 缺失时直接提示「先检查/下载文件」，不再让游戏进程报错
- 实例管理：`Instance` / `InstanceStore`（JSON 原子读写、坏文件自愈）/ `InstanceService`
  （创建、删除、自动重名后缀；实例目录含 saves/mods/config）
- 游戏页改为实例列表：新建（用最新正式版）、启动、删除（二次确认，说明会删存档）；
  libraries / assets / versions 在所有实例间共享，只有存档与配置在实例目录里
- 启动参数拆分 `sharedRoot`（共享文件）与 `instanceDir`（`game_directory`），
  同一份文件可以被多个实例复用

### 修复

- 无下载源时游戏页不再被空态盖住：实例列表照常显示，仍可启动本机已装好的实例
  （版本详情优先读本地缓存）；只在启动缺少详情时提示
- 无源提示统一写「下载源插件」，界面与日志不再点名具体插件（应用保持来源中立）

### 变更

- `UiContribution` → `UiPage`；删除 `UiPanelRegistry`（**API-BREAK: minor**）
- `PluginContext` 新增 `settings` 字段（**API-BREAK: minor**）
- `prepareBuiltinPlugins` 由 `Copy` 改为 `Sync`，内置插件同步增加 `.builtin-plugins.manifest`
- 插件版本与启动器版本解耦：所有插件统一从 `0.0.1` 起
- **应用内移除全部下载地址**：删除内置清单 URL 与 `JdkHttpFetcher`，HTTP 实现归插件所有
- 核心边界收窄为"启动已安装的游戏"：获取游戏文件的一切来源都是插件
- **支持范围收缩**：macOS 只做 arm64；Windows 默认 Win11；游戏与加载器只维护最新正式版系列

### 变更

- `LaunchRequest` 的 `gameDir` 拆成 `sharedRoot` + `instanceDir`（core 内部类型，不影响插件 API）

### 修复

- 并发下载时进度回调顺序可能倒退（出现过 `[2, 1]`）：完成计数与回调改为串行执行

### 已知限制

- 默认账户来自内置 `auth-offline`：仍是离线账户，不能登录正版服务器（`auth-microsoft` 未实现）
- 游戏启动后没有把输出流到界面（只写日志与内部回调）
- 首页/实例页还是空状态，等 `core` 的实例与账户服务
- 尚未做账户认证、下载源、加载器安装等实际插件
- 尚未产出 Windows / Linux 安装包；macOS 产物未签名/未公证

### 验证

- 工具链：Gradle 9.6.1 wrapper + JDK 21 toolchain（Temurin 21.0.13 arm64），字节码目标 17
- `./gradlew build` 通过；161 个单元测试全绿（core 131 / app 19 / 插件 11）
- **真实启动成功**（过版本闸门）：`26.3` 下载 70 个文件 / 124 MB、0 失败，用 Zulu 25 拉起，
  日志出现 `Setting user: SmokeTest` 与 `Backend library: LWJGL version 3.4.3+4`，发出 `GameLaunching`
- `./gradlew :app:run` 在 macOS 27.2（Apple Silicon）显示窗口，插件均 `ENABLED`
- `--safe-mode` 实跑：页面 4 个（插件页 0）、主题 2 个
- 无头渲染出深色 / 樱花主题 / 设置页 / 插件页 / 版本清单 / 未安装源（含实例仍可见） / 安装卡片 / 安装进度 / 实例卡片 / 游戏日志 / 下载页 十一张截图
- 本机实跑截图确认：导航含插件页「关于」，设置页显示三个主题与下载源（mojang）
- Java 检测新增 10 个用例：来源优先级、版本不够跳过、缺 `release` 不误认、macOS 兜底、版本归一
- 真实冒烟：最新正式版 26.3 解析出 83 个待下载文件、约 127 MB、0 条告警
- 实跑：未装源插件时日志告警且不发起请求；把 `source-mojang` 放进 `plugins/` 后重启，
  成功拉取清单（最新正式版 26.3，921 个版本）并写入缓存
