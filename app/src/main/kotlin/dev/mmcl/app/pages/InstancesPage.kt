package dev.mmcl.app.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import dev.mmcl.app.i18n.LocalStrings
import dev.mmcl.app.i18n.Strings
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.mmcl.api.Architecture
import dev.mmcl.api.OperatingSystem
import dev.mmcl.api.capability.AuthProvider
import dev.mmcl.api.ui.AppNavigator
import dev.mmcl.api.ui.UiGroup
import dev.mmcl.api.ui.UiIcon
import dev.mmcl.app.auth.activeAccount
import dev.mmcl.api.ui.UiPage
import dev.mmcl.app.NavigationIntent
import dev.mmcl.core.instance.Instance
import dev.mmcl.core.crash.CrashAnalysis
import dev.mmcl.core.crash.CrashCause
import dev.mmcl.core.crash.CrashDiagnoser
import dev.mmcl.core.instance.InstanceService
import dev.mmcl.app.java.JAVA_POLICY_BUNDLED
import dev.mmcl.app.loader.LoaderInstallStore
import dev.mmcl.api.capability.LoaderInstallRequest
import dev.mmcl.api.capability.LoaderInstaller
import dev.mmcl.app.java.JAVA_POLICY_SYSTEM
import dev.mmcl.core.java.JavaRuntimeDetector
import dev.mmcl.core.java.JavaRuntimeSource
import dev.mmcl.core.download.DownloadsService
import dev.mmcl.core.java.JavaRuntimeInstaller
import dev.mmcl.core.java.JavaRuntimeSources
import dev.mmcl.core.launch.LaunchRequest
import dev.mmcl.core.launch.LaunchSession
import dev.mmcl.core.launch.MinecraftLauncher
import dev.mmcl.core.platform.DirectoryLauncher
import dev.mmcl.core.version.NoVersionSourceException
import dev.mmcl.core.version.VersionDetailService
import dev.mmcl.app.version.isLaunchable
import dev.mmcl.core.version.VersionManifestEntry
import dev.mmcl.core.version.VersionSupport
import dev.mmcl.core.version.VersionManifestService
import dev.mmcl.ui.kit.EmptyState
import dev.mmcl.ui.kit.MmclSpacing
import dev.mmcl.ui.kit.PageScaffold
import java.awt.FileDialog
import java.awt.Frame
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 启动所需的环境信息，由 `Main` 组装。
 *
 * @property sharedRoot 共享根（`<dataDir>`）：libraries / assets / versions
 * @property playerName 离线占位玩家名（等 `auth-*` 插件落地后替换）
 */
data class LaunchContext(
    val sharedRoot: Path,
    val launcherVersion: String,
    val os: OperatingSystem,
    val arch: Architecture,
    val playerName: String = "Player",
)

/**
 * 游戏页：实例列表 + 启动 + 日志。
 *
 * 共享文件（libraries / assets / versions）的安装与修复在「下载」页；
 * 这里只显示缺文件状态，并给一个跳过去的入口。
 */
class InstancesPage(
    private val manifests: VersionManifestService? = null,
    private val instanceService: InstanceService? = null,
    private val detailService: VersionDetailService? = null,
    private val javaDetector: JavaRuntimeDetector? = null,
    private val javaInstaller: JavaRuntimeInstaller? = null,
    private val javaSources: JavaRuntimeSources? = null,
    private val policyProvider: () -> String = { JAVA_POLICY_SYSTEM },
    private val launcher: MinecraftLauncher? = null,
    private val launchContext: LaunchContext? = null,
    private val authProviders: List<AuthProvider> = emptyList(),
    private val activeProviderId: () -> String? = { null },
    private val intent: NavigationIntent? = null,
    private val autoLoad: Boolean = false,
    private val pluginFolder: PluginFolder? = null,
    private val downloads: DownloadsService? = null,
    private val loaderInstallers: () -> List<LoaderInstaller> = { emptyList() },
    private val loaderStore: LoaderInstallStore? = null,
    private val directoryLauncher: DirectoryLauncher? = null,
    private val onRunningInstanceChanged: (String?) -> Unit = {},
    private val crashDiagnoser: CrashDiagnoser? = null,
) : UiPage {
    override val id: String = INSTANCES_PAGE_ID
    override val title: String = "游戏"
    override val titleKey: String = "page.instances.title"
    override val icon: UiIcon = UiIcon.GAME
    override val group: UiGroup = UiGroup.MAIN
    override val order: Int = 0

    companion object {
        /** 页面 id，供其它页面跳转。 */
        const val PAGE_ID: String = INSTANCES_PAGE_ID
    }

    @Composable
    override fun Content(navigator: AppNavigator) {
        val strings = LocalStrings.current
        var state by remember { mutableStateOf<ManifestUiState>(ManifestUiState.Idle) }
        var launchStatus by remember { mutableStateOf<String?>(null) }
        var instances by remember { mutableStateOf<List<Instance>>(emptyList()) }
        var pendingDelete by remember { mutableStateOf<Instance?>(null) }
        var crashAnalysis by remember { mutableStateOf<CrashAnalysis?>(null) }
        var editingParams by remember { mutableStateOf<Instance?>(null) }
        var runningSession by remember { mutableStateOf<LaunchSession?>(null) }
        var launchInFlight by remember { mutableStateOf(false) }
        var runningInstanceId by remember { mutableStateOf<String?>(null) }
        var logLines by remember { mutableStateOf<List<String>>(emptyList()) }
        var exitedCode by remember { mutableStateOf<Int?>(null) }
        var logOwnerName by remember { mutableStateOf<String?>(null) }
        var missingJava by remember { mutableStateOf<Int?>(null) }
        var javaMessage by remember { mutableStateOf<String?>(null) }
        var javaBusy by remember { mutableStateOf(false) }
        var pendingJavaInstance by remember { mutableStateOf<Instance?>(null) }
        var autoLoadTriggered by remember { mutableStateOf(false) }
        var createDialogOpen by remember { mutableStateOf(false) }
        var createVersions by remember { mutableStateOf<List<String>>(emptyList()) }
        var createVersionId by remember { mutableStateOf<String?>(null) }
        var createName by remember { mutableStateOf("") }
        var createLoaderId by remember { mutableStateOf<String?>(null) }
        val scope = rememberCoroutineScope()
        val clipboard = LocalClipboardManager.current
        val hasSource = manifests?.hasSource() == true

        fun refreshInstances() {
            instances = instanceService?.list().orEmpty()
        }

        fun refresh(force: Boolean) {
            val service = manifests ?: return
            state = ManifestUiState.Loading
            scope.launch {
                state =
                    try {
                        ManifestUiState.Loaded(service.load(forceRefresh = force))
                    } catch (t: NoVersionSourceException) {
                        ManifestUiState.Failed(strings.t("downloads.error.no_source"))
                    } catch (t: Throwable) {
                        ManifestUiState.Failed(t.message ?: t::class.simpleName ?: strings.t("downloads.error.unknown"))
                    }
            }
        }

        fun clientJar(versionId: String): Path? =
            launchContext?.sharedRoot?.resolve("versions")?.resolve(versionId)?.resolve("$versionId.jar")

        fun hasFiles(instance: Instance): Boolean {
            val root = launchContext?.sharedRoot ?: return true
            val versionsDir = root.resolve("versions")
            val detailFile = versionsDir.resolve(instance.versionId).resolve("${instance.versionId}.json")
            if (!Files.isRegularFile(detailFile)) return false
            // 加载器版本没有自己的 client jar，实际文件在 inheritsFrom 指的基础版本目录
            val parentId =
                runCatching { Files.readString(detailFile) }.getOrNull()
                    ?.let { INHERITS_FROM_PATTERN.find(it)?.groupValues?.get(1) }
                    ?.takeIf { it.isNotBlank() }
            val base = parentId ?: instance.versionId
            return Files.isRegularFile(versionsDir.resolve(base).resolve("$base.jar"))
        }

        fun openDownloads(versionId: String? = null) {
            if (versionId != null) intent?.requestDownload(versionId)
            navigator.navigate(DownloadsPage.PAGE_ID)
        }

        /** 当前清单；没有加载时按需拉一次，并同步到页面状态。无法加载时返回 `null`。 */
        suspend fun resolveManifest(): dev.mmcl.core.version.VersionManifest? {
            (state as? ManifestUiState.Loaded)?.manifest?.let { return it }
            val loaded = manifests?.let { runCatching { it.load() }.getOrNull() } ?: return null
            state = ManifestUiState.Loaded(loaded)
            return loaded
        }

        /** 校验并修复：重新规划文件后由下载器跳过完好文件、补下缺失与损坏的。 */
        fun repairInstance(instance: Instance) {
            val queue = downloads
            if (queue == null) {
                launchStatus = strings.t("instances.launch.no_queue")
                return
            }
            scope.launch {
                // 清单有可能还在加载：修复前按需补一次，避免绕过支持范围
                val manifest = resolveManifest()
                if (manifest != null && !isLaunchable(instance.versionId, manifest)) {
                    launchStatus = strings.t("instances.launch.unsupported", VersionSupport.latestSeries(manifest))
                    return@launch
                }
                val entry = manifest?.find(instance.versionId) ?: VersionManifestEntry(instance.versionId, "release", "")
                queue.enqueue(entry, forceRefresh = true)
                launchStatus = strings.t("instances.launch.queued", instance.versionId)
            }
        }

        // downloadJava 在 launchInstance 之前定义，成功后的重试通过这个回调晚绑定
        var launchRetry: ((Instance) -> Unit)? = null
        // 自带优先：每次启动最多自动下载一次，避免检测异常时反复下载
        var bundledDownloadTried by remember { mutableStateOf(false) }

        fun downloadJava(required: Int) {
            val installer = javaInstaller
            val context = launchContext
            val sources = javaSources
            if (installer == null || context == null || sources == null) {
                javaMessage = strings.t("instances.java.no_source")
                return
            }
            javaBusy = true
            javaMessage = strings.t("instances.java.parsing", required)
            scope.launch {
                try {
                    // 镜像站常缺某个平台/版本；安装期失败（例如错平台的包）也会自动换下一个来源
                    val installed =
                        sources.installFirst(required, context.os, context.arch, installer) { bytes ->
                            javaMessage = strings.t("instances.java.downloaded", bytes / 1024 / 1024)
                        }
                            ?: error(
                                if (sources.hasProvider()) {
                                    strings.t("instances.java.unsupported", context.os, context.arch)
                                } else {
                                    strings.t("instances.java.no_source")
                                },
                            )
                    val (provider, home) = installed
                    javaMessage = strings.t("instances.java.installed", provider.displayName, required)
                    missingJava = null
                    javaBusy = false
                    pendingJavaInstance?.let { pending -> launchRetry?.invoke(pending) }
                    pendingJavaInstance = null
                } catch (t: Throwable) {
                    javaBusy = false
                    javaMessage = strings.t("instances.java.failed", t.message ?: t::class.simpleName)
                }
            }
        }

        fun launchInstance(instance: Instance) {
            if (launchInFlight || runningSession != null) {
                launchStatus = strings.t("instances.launch.busy")
                return
            }
            val details = detailService
            val detector = javaDetector
            val process = launcher
            val context = launchContext
            val service = instanceService
            if (details == null || detector == null || process == null || context == null || service == null) {
                launchStatus = strings.t("instances.launch.no_launcher")
                return
            }
            if (!hasFiles(instance)) {
                launchStatus = strings.t("instances.launch.missing_files", instance.versionId)
                return
            }
            val provider = authProviders.activeAccount(activeProviderId())
            if (provider == null) {
                launchStatus = strings.t("instances.launch.no_auth")
                return
            }
            launchStatus = strings.t("instances.launch.starting", instance.name)
            launchInFlight = true
            scope.launch {
                try {
                    // 产品边界：启动前确保有清单，再判断版本是否在支持范围内（不能依赖异步加载是否已完成）
                    val manifest = resolveManifest()
                    if (manifest != null && !isLaunchable(instance.versionId, manifest)) {
                        launchStatus = strings.t("instances.launch.unsupported", VersionSupport.latestSeries(manifest))
                        return@launch
                    }
                    // 没有清单源时退回空 URL：详情服务会优先读本地缓存
                    val entry =
                        manifest?.find(instance.versionId)
                            ?: VersionManifestEntry(instance.versionId, "release", "")
                    val detail = details.load(entry)
                    val required = detail.javaVersion?.majorVersion ?: 0
                    val runtime = detector.detect(required)
                    if (runtime == null) {
                        missingJava = required
                        pendingJavaInstance = instance
                        launchStatus = strings.t("instances.launch.missing_java", required, instance.name)
                        return@launch
                    }
                    // 「自带优先」：系统 JDK 虽然够用，也先下载/使用启动器管理的运行时
                    if (policyProvider() == JAVA_POLICY_BUNDLED &&
                        runtime.source != JavaRuntimeSource.BUNDLED &&
                        !bundledDownloadTried &&
                        javaSources?.hasProvider() == true
                    ) {
                        bundledDownloadTried = true
                        missingJava = required
                        pendingJavaInstance = instance
                        launchStatus = strings.t("instances.java.auto_prepare", required)
                        downloadJava(required)
                        return@launch
                    }
                    val auth = provider.createSession(context.playerName)
                    val session =
                        process.launch(
                            LaunchRequest(
                                detail = detail,
                                sharedRoot = context.sharedRoot,
                                instanceDir = service.directoryOf(instance),
                                javaExecutable = runtime.executable,
                                launcherVersion = context.launcherVersion,
                                os = context.os,
                                arch = context.arch,
                                auth = auth,
                                maxMemoryMb = instance.memoryMb ?: DEFAULT_MEMORY_MB,
                                extraJvmArgs = splitJvmArgs(instance.extraJvmArgs),
                                environment = parseEnvVars(instance.envVars),
                            ),
                        )
                    runCatching { service.markLaunched(instance.id) }
                    logLines = session.snapshot()
                    exitedCode = null
                    logOwnerName = instance.name
                    runningSession = session
                    runningInstanceId = instance.id
                    onRunningInstanceChanged(instance.id)
                    launchStatus = strings.t("instances.launch.started", instance.name, session.pid)
                } catch (t: Throwable) {
                    launchStatus = strings.t("instances.launch.failed", t.message ?: t::class.simpleName)
                    runningSession = null
                    runningInstanceId = null
                    onRunningInstanceChanged(null)
                } finally {
                    launchInFlight = false
                }
            }
        }

        // 两个函数都定义完后再绑定重试入口
        launchRetry = { launchInstance(it) }

        LaunchedEffect(Unit) {
            refreshInstances()
            intent?.consumeLaunchInstance()?.let { id -> instances.firstOrNull { it.id == id }?.let { launchInstance(it) } }
            if (autoLoad && !autoLoadTriggered && hasSource) {
                autoLoadTriggered = true
                refresh(force = false)
            }
        }

        LaunchedEffect(runningSession) {
            val session = runningSession ?: return@LaunchedEffect
            logLines = session.snapshot()
            launch {
                session.output.collect { line ->
                    logLines = (logLines + line).takeLast(LaunchSession.MAX_LINES)
                }
            }
            while (session.isRunning) delay(500)
            logLines = session.snapshot()
            exitedCode = session.process.exitValue()
            launchStatus = strings.t("instances.launch.exited", exitedCode)
            runningSession = null
            runningInstanceId = null
            onRunningInstanceChanged(null)
        }


        /** 已安装到 `versions/` 的版本（有 `<id>.json`）；清单可用时只列支持范围内的。 */
        fun scanInstalledVersions(): List<String> {
            val root = launchContext?.sharedRoot?.resolve("versions") ?: return emptyList()
            if (!Files.isDirectory(root)) return emptyList()
            val manifest = (state as? ManifestUiState.Loaded)?.manifest
            return runCatching {
                Files.list(root).use { stream ->
                    stream
                        .filter { Files.isDirectory(it) }
                        .filter { Files.isRegularFile(it.resolve("${it.fileName}.json")) }
                        .map { it.fileName.toString() }
                        .sorted()
                        .toList()
                }
            }.getOrDefault(emptyList())
                .filter { id -> manifest == null || isLaunchable(id, manifest) }
        }

        fun diagnose(instance: Instance) {
            val diagnoser = crashDiagnoser
            val root = launchContext?.sharedRoot
            if (diagnoser == null || root == null) return
            val dir = root.resolve("instances").resolve(instance.id)
            scope.launch {
                val analysis = withContext(Dispatchers.IO) { diagnoser.latest(dir) }
                if (analysis == null) {
                    launchStatus = strings.t("instances.diagnose.empty")
                } else {
                    crashAnalysis = analysis
                }
            }
        }

        fun openInstanceDir(instance: Instance, subdirectory: String?) {
            val launcher = directoryLauncher
            val root = launchContext?.sharedRoot
            if (launcher == null || root == null) {
                launchStatus = strings.t("instances.open_dir.unavailable")
                return
            }
            val dir =
                root.resolve("instances")
                    .resolve(instance.id)
                    .let { if (subdirectory != null) it.resolve(subdirectory) else it }
            launcher.open(dir).onFailure {
                launchStatus = strings.t("instances.open_dir.failed", it.message ?: it::class.simpleName ?: "")
            }
        }

        fun createInstanceNow(baseVersionId: String) {
            val name = createName.trim().ifBlank { null }
            val loaderId = createLoaderId
            if (loaderId == null) {
                instanceService?.create(baseVersionId, name)
                refreshInstances()
                createDialogOpen = false
                return
            }
            val installer = loaderInstallers().firstOrNull { it.loaderId == loaderId }
            val store = loaderStore
            if (installer == null || store == null) {
                launchStatus = strings.t("instances.loader.unavailable")
                return
            }
            createDialogOpen = false
            launchStatus = strings.t("instances.loader.installing", loaderDisplayName(loaderId))
            scope.launch {
                try {
                    val result = installer.install(LoaderInstallRequest(gameVersionId = baseVersionId))
                    store.save(result.versionId, result.detailJson)
                    downloads?.enqueue(VersionManifestEntry(result.versionId, "release", ""))
                    val instance = instanceService?.create(result.versionId, name)
                    refreshInstances()
                    launchStatus =
                        strings.t(
                            "instances.loader.installed",
                            instance?.name ?: result.versionId,
                            loaderDisplayName(loaderId),
                        )
                    result.warnings.firstOrNull()?.let { warning ->
                        launchStatus = "$launchStatus（$warning）"
                    }
                } catch (t: Throwable) {
                    launchStatus = strings.t("instances.loader.failed", t.message ?: t::class.simpleName ?: "")
                }
            }
        }

        PageScaffold(
            title = strings.t("page.instances.title"),
            subtitle = strings.t("instances.subtitle"),
            actions = {
                if (hasSource) {
                    OutlinedButton(
                        onClick = { refresh(force = true) },
                        enabled = state != ManifestUiState.Loading,
                    ) {
                        Text(if (state == ManifestUiState.Loading) strings.t("downloads.loading") else strings.t("downloads.refresh"))
                    }
                }
                if (instanceService != null) {
                    OutlinedButton(
                        onClick = {
                            createVersions = scanInstalledVersions()
                            createVersionId = createVersions.firstOrNull()
                            createName = ""
                            createDialogOpen = true
                        },
                    ) { Text(strings.t("instances.create")) }
                }
                if (instanceService != null) {
                    Button(onClick = { openDownloads() }) { Text(strings.t("home.install_new")) }
                }
            },
        ) {
            val account = authProviders.activeAccount(activeProviderId())
            val missing = instances.filter { !hasFiles(it) }
            Column(verticalArrangement = Arrangement.spacedBy(MmclSpacing.m)) {
                Text(
                    text = if (account == null) {
                        strings.t("instances.account.none")
                    } else {
                        strings.t(
                            "instances.account",
                            account.displayName,
                            account.accountName ?: launchContext?.playerName ?: "Player",
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (account == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (!hasSource) {
                    NoSourceGuide(folder = pluginFolder)
                    Text(
                        text = strings.t("instances.no_source_hint"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (missing.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f))
                            .padding(MmclSpacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.t("instances.missing_files", missing.size),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = { openDownloads(missing.first().versionId) }) { Text(strings.t("instances.action.go_downloads")) }
                    }
                }

                if (instances.isEmpty()) {
                    EmptyState(
                        icon = UiIcon.GAME,
                        text = strings.t("instances.empty.title"),
                        hint = if (hasSource) {
                            strings.t("instances.empty.hint_install")
                        } else {
                            strings.t("instances.empty.hint_no_source")
                        },
                    )
                } else {
                    instances.forEach { instance ->
                        InstanceCard(
                            instance = instance,
                            missingFiles = !hasFiles(instance),
                            running = runningInstanceId == instance.id,
                            launchAllowed = launchInFlight || runningSession == null,
                            onLaunch = { launchInstance(instance) },
                            onRepair = { repairInstance(instance) },
                            onEditParams = { editingParams = instance },
                            onDiagnose = { diagnose(instance) },
                            onOpenSubdirectory = { sub -> openInstanceDir(instance, sub) },
                            onDelete = { pendingDelete = instance },
                        )
                    }
                }

                if (logOwnerName != null && (logLines.isNotEmpty() || runningSession != null || exitedCode != null)) {
                    GameLogPanel(
                        title = strings.t("instances.log.title", logOwnerName),
                        lines = logLines,
                        running = runningSession != null,
                        exitCode = exitedCode,
                        onClear = { logLines = emptyList() },
                        onCopy = {
                            clipboard.setText(AnnotatedString(logLines.joinToString("\n")))
                            launchStatus = strings.t("instances.log.copied")
                        },
                        onExport = {
                            launchStatus =
                                exportLog(logLines.joinToString("\n"), strings).fold(
                                    onSuccess = { strings.t("instances.log.exported", it) },
                                    onFailure = { strings.t("instances.log.export_failed", it.message ?: it::class.simpleName) },
                                )
                        },
                        onStop = {
                            runningSession?.stop()
                            launchStatus = strings.t("instances.log.stop_requested")
                        },
                        onForceStop = {
                            runningSession?.forceStop()
                            launchStatus = strings.t("instances.log.force_stopped")
                        },
                    )
                }

                launchStatus?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                missingJava?.let { required ->
                    val provider = javaSources?.current()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f))
                            .padding(MmclSpacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (provider == null) {
                                strings.t("instances.java.missing_hint", required)
                            } else {
                                strings.t("instances.java.missing_from", required, provider.displayName)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = { downloadJava(required) }, enabled = provider != null && !javaBusy) {
                            Text(if (javaBusy) strings.t("downloads.task.downloading") else strings.t("instances.java.download", required))
                        }
                    }
                }
                javaMessage?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                when (val current = state) {
                    ManifestUiState.Loading ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(MmclSpacing.s))
                            Text(strings.t("instances.manifest.loading"), style = MaterialTheme.typography.labelSmall)
                        }
                    is ManifestUiState.Failed ->
                        Text(
                            text = strings.t("instances.manifest.failed", current.message),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    else -> Unit
                }
            }
        }

        if (createDialogOpen) {
            AlertDialog(
                onDismissRequest = { createDialogOpen = false },
                title = { Text(strings.t("instances.create.title")) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(MmclSpacing.s)) {
                        if (createVersions.isEmpty()) {
                            Text(strings.t("instances.create.none"))
                        } else {
                            Text(strings.t("instances.create.version"), style = MaterialTheme.typography.labelMedium)
                            createVersions.forEach { id ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(
                                        selected = createVersionId == id,
                                        onClick = { createVersionId = id },
                                    )
                                    Text(id)
                                }
                            }
                        }
                        val availableLoaders = loaderInstallers()
                        if (availableLoaders.isNotEmpty()) {
                            Text(strings.t("instances.create.loader"), style = MaterialTheme.typography.labelMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = createLoaderId == null,
                                    onClick = { createLoaderId = null },
                                )
                                Text(strings.t("instances.create.loader.none"))
                            }
                            availableLoaders.forEach { installer ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(
                                        selected = createLoaderId == installer.loaderId,
                                        onClick = { createLoaderId = installer.loaderId },
                                    )
                                    Text(loaderDisplayName(installer.loaderId))
                                }
                            }
                        }
                        OutlinedTextField(
                            value = createName,
                            onValueChange = { createName = it },
                            label = { Text(strings.t("instances.create.name")) },
                            singleLine = true,
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = createVersionId != null,
                        onClick = {
                            createVersionId?.let { id -> createInstanceNow(id) }
                        },
                    ) { Text(strings.t("instances.create.confirm")) }
                },
                dismissButton = {
                    TextButton(onClick = { createDialogOpen = false }) { Text(strings.t("instances.action.cancel")) }
                },
            )
        }

        editingParams?.let { target ->
            LaunchParamsDialog(
                instance = target,
                onDismiss = { editingParams = null },
                onSave = { name, memory, jvmArgs, envVars ->
                    instanceService?.rename(target.id, name)
                    val ok = instanceService?.updateLaunchSettings(target.id, memory, jvmArgs, envVars) == true
                    editingParams = null
                    refreshInstances()
                    launchStatus =
                        if (ok) {
                            strings.t("instances.params.saved", target.name)
                        } else {
                            strings.t("instances.params.save_failed")
                        }
                },
            )
        }

        crashAnalysis?.let { analysis ->
            AlertDialog(
                onDismissRequest = { crashAnalysis = null },
                title = { Text(strings.t("instances.diagnose.title")) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.t("instances.diagnose.report", analysis.fileName),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        analysis.description?.let { description ->
                            Text(
                                text = strings.t("instances.diagnose.description", description),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        analysis.findings.forEach { finding ->
                            Text(
                                text = crashCauseText(strings, finding.cause),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = finding.evidence,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(analysis.text))
                            launchStatus = strings.t("instances.diagnose.copied")
                            crashAnalysis = null
                        },
                    ) { Text(strings.t("instances.diagnose.copy")) }
                },
                dismissButton = {
                    TextButton(onClick = { crashAnalysis = null }) {
                        Text(strings.t("instances.diagnose.close"))
                    }
                },
            )
        }

        pendingDelete?.let { target ->
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                title = { Text(strings.t("instances.delete.title")) },
                text = { Text(strings.t("instances.delete.body", target.name)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            instanceService?.delete(target.id)
                            refreshInstances()
                            pendingDelete = null
                            launchStatus = strings.t("instances.delete.done", target.name)
                        },
                    ) { Text(strings.t("instances.action.delete")) }
                },
                dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(strings.t("instances.action.cancel")) } },
            )
        }
    }
}

/** 实例卡片：名称、版本、目录、启动与删除。 */
@Composable
internal fun InstanceCard(
    instance: Instance,
    missingFiles: Boolean = false,
    running: Boolean,
    launchAllowed: Boolean = true,
    onLaunch: () -> Unit,
    onRepair: (() -> Unit)? = null,
    onEditParams: (() -> Unit)? = null,
    onDiagnose: (() -> Unit)? = null,
    onOpenSubdirectory: ((String?) -> Unit)? = null,
    onDelete: () -> Unit,
) {
    val strings = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(MmclSpacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MmclSpacing.m),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = instance.name, style = MaterialTheme.typography.titleSmall)
            Text(
                text = strings.t("instances.card.version", instance.versionId, instance.id),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (missingFiles) {
                Text(
                    text = strings.t("instances.card.missing"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        Button(onClick = onLaunch, enabled = !running && launchAllowed) {
            Text(if (running) strings.t("instances.action.running") else strings.t("instances.action.launch"))
        }
        onRepair?.let { TextButton(onClick = it, enabled = !running) { Text(strings.t("instances.action.repair")) } }
        onEditParams?.let { TextButton(onClick = it, enabled = !running) { Text(strings.t("instances.action.params")) } }
        onDiagnose?.let { TextButton(onClick = it) { Text(strings.t("instances.action.diagnose")) } }
        onOpenSubdirectory?.let { open ->
            var folderMenuOpen by remember { mutableStateOf(false) }
            Box {
                TextButton(onClick = { folderMenuOpen = true }, enabled = !running) {
                    Text(strings.t("instances.action.folder"))
                }
                DropdownMenu(expanded = folderMenuOpen, onDismissRequest = { folderMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(strings.t("instances.action.folder.game")) },
                        onClick = {
                            folderMenuOpen = false
                            open(null)
                        },
                    )
                    // 显示名跟语言走，实际打开的仍是真实目录名
                    listOf(
                        "mods" to "instances.folder.mods",
                        "resourcepacks" to "instances.folder.resourcepacks",
                        "shaderpacks" to "instances.folder.shaderpacks",
                        "saves" to "instances.folder.saves",
                    ).forEach { (directory, labelKey) ->
                        DropdownMenuItem(
                            text = { Text(strings.t(labelKey)) },
                            onClick = {
                                folderMenuOpen = false
                                open(directory)
                            },
                        )
                    }
                }
            }
        }
        TextButton(onClick = onDelete, enabled = !running) { Text(strings.t("instances.action.delete")) }
    }
}

/** 实例页的固定页面 id（首页等其它页面跳转用）。 */
const val INSTANCES_PAGE_ID: String = "dev.mmcl.page.instances"

/** 用系统"另存为"对话框导出日志；取消或不选路径时返回失败原因。 */
private fun exportLog(text: String, strings: Strings): Result<Path> =
    runCatching {
        val dialog = FileDialog(null as Frame?, strings.t("instances.log.dialog_title"), FileDialog.SAVE)
        dialog.file = "latest.log"
        dialog.isVisible = true
        val directory = dialog.directory ?: error(strings.t("instances.log.no_directory"))
        val name = dialog.file ?: error(strings.t("instances.log.no_name"))
        val target = Path.of(directory, name)
        Files.writeString(target, text)
        target
    }

/** 默认堆上限（MB），与 `LaunchRequest` 的缺省值保持一致。 */
private const val DEFAULT_MEMORY_MB = 2048

/** 把空格分隔的 JVM 参数拆成列表。 */
internal fun splitJvmArgs(raw: String): List<String> =
    raw.split(Regex("\\s+")).filter { it.isNotBlank() }

/** 把 `KEY=VALUE` 逐行解析成环境变量；忽略空行、注释与没有 `=` 的行。 */
internal fun parseEnvVars(raw: String): Map<String, String> =
    raw.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains('=') }
        .associate { line -> line.substringBefore('=').trim() to line.substringAfter('=').trim() }
        .filterKeys { it.isNotEmpty() }

/** 实例级启动参数编辑：内存上限、额外 JVM 参数、额外环境变量。 */
@Composable
private fun LaunchParamsDialog(
    instance: Instance,
    onDismiss: () -> Unit,
    onSave: (name: String, memoryMb: Int?, extraJvmArgs: String, envVars: String) -> Unit,
) {
    val strings = LocalStrings.current
    var name by remember(instance) { mutableStateOf(instance.name) }
    var memoryText by remember(instance) { mutableStateOf(instance.memoryMb?.toString() ?: "") }
    var jvmArgs by remember(instance) { mutableStateOf(instance.extraJvmArgs) }
    var envVars by remember(instance) { mutableStateOf(instance.envVars) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.t("instances.params.title", instance.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MmclSpacing.s)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.t("instances.params.name")) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = memoryText,
                    onValueChange = { memoryText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(strings.t("instances.params.memory", DEFAULT_MEMORY_MB)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = jvmArgs,
                    onValueChange = { jvmArgs = it },
                    label = { Text(strings.t("instances.params.jvm")) },
                    placeholder = { Text("-XX:+UseG1GC") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = envVars,
                    onValueChange = { envVars = it },
                    label = { Text(strings.t("instances.params.env")) },
                    placeholder = { Text("JAVA_TOOL_OPTIONS=-Dfoo=bar") },
                    minLines = 3,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, memoryText.toIntOrNull(), jvmArgs, envVars) }) {
                Text(strings.t("instances.action.save"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.t("instances.action.cancel")) } },
    )
}

/** 读取版本 JSON 里的 `inheritsFrom`；只用于判断基础版本 jar 是否存在。 */
private val INHERITS_FROM_PATTERN = Regex("\"inheritsFrom\"\\s*:\\s*\"([^\"]+)\"")

/** 加载器 id 的展示名。 */
private fun loaderDisplayName(loaderId: String): String =
    when (loaderId) {
        "fabric" -> "Fabric"
        else -> loaderId
    }

/** 诊断原因 -> 界面文案。 */
private fun crashCauseText(strings: Strings, cause: CrashCause): String =
    when (cause) {
        CrashCause.OUT_OF_MEMORY -> strings.t("instances.crash.memory")
        CrashCause.JAVA_VERSION -> strings.t("instances.crash.java")
        CrashCause.MISSING_DEPENDENCY -> strings.t("instances.crash.dependency")
        CrashCause.MOD_CONFLICT -> strings.t("instances.crash.conflict")
        CrashCause.GRAPHICS -> strings.t("instances.crash.graphics")
        CrashCause.MIXIN -> strings.t("instances.crash.mixin")
        CrashCause.GENERIC -> strings.t("instances.crash.generic")
    }
