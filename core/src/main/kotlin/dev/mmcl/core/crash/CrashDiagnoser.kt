package dev.mmcl.core.crash

import java.nio.file.Files
import java.nio.file.Path
import org.slf4j.Logger

/** 可识别的崩溃原因。 */
enum class CrashCause {
    OUT_OF_MEMORY,
    JAVA_VERSION,
    MISSING_DEPENDENCY,
    MOD_CONFLICT,
    GRAPHICS,
    MIXIN,
    GENERIC,
}

/** 一条诊断结论与证据行。 */
data class CrashFinding(
    val cause: CrashCause,
    val evidence: String,
)

/** 一份崩溃报告的分析结果。 */
data class CrashAnalysis(
    val fileName: String,
    val description: String?,
    val findings: List<CrashFinding>,
    val text: String,
)

/**
 * 读取实例的最新崩溃报告并归类常见原因。
 *
 * 只做本地文本匹配，不上传；证据行保留原文，交给界面展示/复制。
 */
class CrashDiagnoser(
    private val logger: Logger,
) {
    fun latest(instanceDir: Path): CrashAnalysis? {
        val dir = instanceDir.resolve("crash-reports")
        if (!Files.isDirectory(dir)) return null
        val files = mutableListOf<Path>()
        try {
            Files.list(dir).use { stream ->
                for (file in stream) {
                    if (Files.isRegularFile(file) && file.fileName.toString().endsWith(".txt", ignoreCase = true)) {
                        files.add(file)
                    }
                }
            }
        } catch (e: Exception) {
            logger.warn("读取 crash-reports 失败：{}", e.message)
            return null
        }
        val newest =
            files.maxWithOrNull(
                compareBy<Path> { runCatching { Files.getLastModifiedTime(it).toMillis() }.getOrDefault(0) }
                    .thenBy { it.fileName.toString() },
            ) ?: return null
        return analyze(newest)
    }

    fun analyze(file: Path): CrashAnalysis? {
        val text = runCatching { Files.readString(file) }.getOrElse {
            logger.warn("读取崩溃报告失败：{}（{}）", file.fileName, it.message)
            return null
        }
        val description = DESCRIPTION.find(text)?.groupValues?.get(1)?.trim()
        return CrashAnalysis(
            fileName = file.fileName.toString(),
            description = description,
            findings = findings(text),
            text = text,
        )
    }

    private fun findings(text: String): List<CrashFinding> {
        val result = mutableListOf<CrashFinding>()
        fun add(cause: CrashCause, patterns: List<String>) {
            val evidence =
                text.lineSequence().firstOrNull { line -> patterns.any { line.contains(it, ignoreCase = true) } }
                    ?: return
            if (result.none { it.cause == cause }) {
                result += CrashFinding(cause, evidence.trim().take(300))
            }
        }
        add(CrashCause.OUT_OF_MEMORY, listOf("OutOfMemoryError", "Java heap space", "insufficient memory"))
        add(CrashCause.JAVA_VERSION, listOf("UnsupportedClassVersionError", "class file major version", "requires Java", "java.lang.NoClassDefFoundError: java/"))
        add(
            CrashCause.MISSING_DEPENDENCY,
            listOf("ModResolutionException", "requires any version of", "requires version", "depends on", "Missing or unsupported mandatory dependencies"),
        )
        add(
            CrashCause.MOD_CONFLICT,
            listOf("Duplicate mods", "duplicate mod", "Incompatible mod set", "ModResolutionException: Duplicate"),
        )
        add(
            CrashCause.GRAPHICS,
            listOf("Failed to create window", "GLFW error", "OpenGL", "Vulkan", "GL_INVALID", "Couldn't find matching GLX visual"),
        )
        add(CrashCause.MIXIN, listOf("Mixin apply failed", "mixin", "MixinTransformerError", "InvalidMixinException"))
        if (result.isEmpty()) {
            val evidence = text.lineSequence().firstOrNull { it.contains("Exception") || it.contains("Error") }
            result += CrashFinding(CrashCause.GENERIC, evidence?.trim()?.take(300) ?: "未找到异常行")
        }
        return result
    }

    private companion object {
        val DESCRIPTION = Regex("""^Description:\s*(.+)$""", RegexOption.MULTILINE)
    }
}
