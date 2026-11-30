package dev.mmcl.core.crash

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.slf4j.LoggerFactory

class CrashDiagnoserTest {
    private val logger = LoggerFactory.getLogger("test.crash")
    private lateinit var instanceDir: Path

    @BeforeTest
    fun setUp() {
        instanceDir = Files.createTempDirectory("mmcl-crash-test")
        Files.createDirectories(instanceDir.resolve("crash-reports"))
    }

    @AfterTest
    fun tearDown() {
        instanceDir.toFile().deleteRecursively()
    }

    private fun report(name: String, body: String): Path =
        instanceDir.resolve("crash-reports").resolve(name).also {
            Files.writeString(it, body)
        }

    @Test
    fun `读取最新报告并提取描述`() {
        report("crash-a.txt", "Description: old\n")
        val newest = report("crash-b.txt", "---- Minecraft Crash Report ----\nDescription: Rendering crash\n")

        val analysis = CrashDiagnoser(logger).latest(instanceDir)

        assertNotNull(analysis)
        assertEquals("crash-b.txt", analysis.fileName)
        assertEquals("Rendering crash", analysis.description)
        assertTrue(newest.toFile().exists())
    }

    @Test
    fun `识别内存不足`() {
        val file = report("crash-mem.txt", "Description: Ticking entity\njava.lang.OutOfMemoryError: Java heap space\n")

        val causes = CrashDiagnoser(logger).analyze(file)!!.findings.map { it.cause }

        assertEquals(listOf(CrashCause.OUT_OF_MEMORY), causes)
    }

    @Test
    fun `识别缺少依赖与 Mod 冲突`() {
        val file =
            report(
                "crash-deps.txt",
                "Description: Mod resolution\nnet.fabricmc.loader.api.ModResolutionException: Mod 'a' requires any version of b\n",
            )

        val causes = CrashDiagnoser(logger).analyze(file)!!.findings.map { it.cause }

        assertTrue(CrashCause.MISSING_DEPENDENCY in causes)
    }

    @Test
    fun `识别 Java 版本与图形问题`() {
        val javaFile = report("crash-java.txt", "java.lang.UnsupportedClassVersionError: class file major version 69\n")
        val graphicsFile = report("crash-gl.txt", "Failed to create window: GLFW error 65544\n")

        val diagnoser = CrashDiagnoser(logger)
        assertTrue(CrashCause.JAVA_VERSION in diagnoser.analyze(javaFile)!!.findings.map { it.cause })
        assertTrue(CrashCause.GRAPHICS in diagnoser.analyze(graphicsFile)!!.findings.map { it.cause })
    }

    @Test
    fun `无匹配时回退为通用异常`() {
        val file = report("crash-generic.txt", "Description: Unknown\njava.lang.IllegalStateException: boom\n")

        val findings = CrashDiagnoser(logger).analyze(file)!!.findings

        assertEquals(CrashCause.GENERIC, findings.single().cause)
        assertTrue(findings.single().evidence.contains("IllegalStateException"))
    }
}
