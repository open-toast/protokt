/*
 * Copyright (c) 2026 Toast, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import com.google.common.truth.Truth.assertThat
import org.gradle.testkit.runner.TaskOutcome.FROM_CACHE
import org.gradle.testkit.runner.TaskOutcome.SUCCESS
import org.gradle.testkit.runner.TaskOutcome.UP_TO_DATE
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.DisabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import java.io.File

private val bootstrapFiles =
    listOf(
        "protokt/v1/google/protobuf/descriptor.kt" to "protokt/v1/google/protobuf/Descriptor.kt",
        "protokt/v1/google/protobuf/compiler/plugin.kt" to "protokt/v1/google/protobuf/compiler/Plugin.kt",
        "protokt/v1/protokt.kt" to "protokt/v1/Protokt.kt"
    )

@DisabledOnOs(OS.WINDOWS)
class TaskCacheabilityTest {
    @TempDir
    lateinit var temp: File

    private val cacheDir
        get() = temp.resolve("cache")

    private val tools
        get() = temp.resolve("tools")

    private val invocations
        get() = temp.resolve("invocations")

    private fun fixture(name: String, populate: TaskFixture.() -> Unit) =
        TaskFixture(temp.resolve(name).apply { mkdirs() }, cacheDir).apply(populate)

    private fun invocationCount() =
        if (invocations.exists()) invocations.readLines().size else 0

    @Test
    fun `verifyBootstrap is cached and relocatable`() {
        val populate: TaskFixture.() -> Unit = {
            bootstrapFiles.forEach { (generated, checkedIn) ->
                write("generated/$generated", "content of $checkedIn")
                write("bootstrap/$checkedIn", "content of $checkedIn")
            }
            buildScript(
                """
                tasks.register<VerifyBootstrap>("verifyBootstrap") {
                    generatedDir = layout.projectDirectory.dir("generated")
                    bootstrapDir = layout.projectDirectory.dir("bootstrap")
                    report = layout.buildDirectory.file("report.txt")
                }
                """.trimIndent()
            )
        }
        val original = fixture("original", populate)

        assertThat(original.run("verifyBootstrap")).isEqualTo(SUCCESS)
        assertThat(original.run("verifyBootstrap")).isEqualTo(UP_TO_DATE)

        original.file("build").deleteRecursively()
        assertThat(original.run("verifyBootstrap")).isEqualTo(FROM_CACHE)
        assertThat(fixture("relocated", populate).run("verifyBootstrap")).isEqualTo(FROM_CACHE)

        bootstrapFiles.first().let { (generated, checkedIn) ->
            original.write("generated/$generated", "changed")
            original.write("bootstrap/$checkedIn", "changed")
        }
        assertThat(original.run("verifyBootstrap")).isEqualTo(SUCCESS)

        original.write("bootstrap/${bootstrapFiles.first().second}", "stale")
        assertThat(original.runAndFail("verifyBootstrap").output).contains("Bootstrap file Descriptor.kt is out of date")
    }

    @Test
    fun `verifyBootstrap ignores the preamble and compares the rest`() {
        val project =
            fixture("preamble") {
                bootstrapFiles.forEach { (generated, checkedIn) ->
                    write("generated/$generated", "// Generated banner\npackage a\n\nclass A")
                    write("bootstrap/$checkedIn", "/* license */\n\npackage a\n\nclass A")
                }
                buildScript(
                    """
                    tasks.register<VerifyBootstrap>("verifyBootstrap") {
                        generatedDir = layout.projectDirectory.dir("generated")
                        bootstrapDir = layout.projectDirectory.dir("bootstrap")
                        report = layout.buildDirectory.file("report.txt")
                    }
                    """.trimIndent()
                )
            }

        assertThat(project.run("verifyBootstrap")).isEqualTo(SUCCESS)

        project.write("bootstrap/${bootstrapFiles.first().second}", "/* license */\n\npackage a\n\nclass Stale")
        assertThat(project.runAndFail("verifyBootstrap").output).contains("Bootstrap file Descriptor.kt is out of date")
    }

    @Test
    fun `buf export is cached by module and relocatable`() {
        val buf =
            tools.resolve("buf").script(
                """
                for arg in "${'$'}@"; do case "${'$'}arg" in --output=*) out="${'$'}{arg#--output=}";; esac; done
                mkdir -p "${'$'}out/buf/validate"
                echo "${'$'}2" > "${'$'}out/buf/validate/module.txt"
                echo export >> "${invocations.absolutePath}"
                """.trimIndent()
            )

        fun populate(module: String): TaskFixture.() -> Unit =
            {
                buildScript(
                    """
                    tasks.register<BufExport>("export") {
                        buf = file("${buf.scriptPath()}")
                        module = "$module"
                        outputDir = layout.buildDirectory.dir("export")
                    }
                    """.trimIndent()
                )
            }

        val original = fixture("original", populate("example/module:v1"))

        assertThat(original.run("export")).isEqualTo(SUCCESS)
        assertThat(original.file("build/export/buf/validate/module.txt").readText().trim()).isEqualTo("example/module:v1")
        assertThat(original.run("export")).isEqualTo(UP_TO_DATE)

        original.file("build").deleteRecursively()
        assertThat(original.run("export")).isEqualTo(FROM_CACHE)
        assertThat(fixture("relocated", populate("example/module:v1")).run("export")).isEqualTo(FROM_CACHE)
        assertThat(invocationCount()).isEqualTo(1)

        assertThat(fixture("bumped", populate("example/module:v2")).run("export")).isEqualTo(SUCCESS)
        assertThat(invocationCount()).isEqualTo(2)
    }

    @Test
    fun `conformance is cached, relocatable, and keyed on native rules`() {
        val populate: TaskFixture.() -> Unit = {
            file("tools/harness").script(
                """
                echo "PASS native=${'$'}ENABLE_NATIVE_RULES runner=${'$'}{7##*/}"
                echo conformance >> "${invocations.absolutePath}"
                """.trimIndent()
            )
            write("install/bin/runner", "runner")
            write("expected_failures.yaml", "")
            buildScript(
                """
                tasks.register<ProtovalidateConformance>("conformance") {
                    harness = layout.projectDirectory.file("tools/harness")
                    runnerDistribution.from(layout.projectDirectory.dir("install"))
                    runner = layout.projectDirectory.file("install/bin/runner")
                    expectedFailures = layout.projectDirectory.file("expected_failures.yaml")
                    suiteTimeout = "60s"
                    enableNativeRules = providers.environmentVariable("ENABLE_NATIVE_RULES")
                    report = layout.buildDirectory.file("report.txt")
                }
                """.trimIndent()
            )
        }
        val nativeRules = mapOf("ENABLE_NATIVE_RULES" to "true")
        val original = fixture("original", populate)

        assertThat(original.run("conformance", nativeRules)).isEqualTo(SUCCESS)
        assertThat(original.file("build/report.txt").readText().trim()).isEqualTo("PASS native=true runner=runner")
        assertThat(original.run("conformance", nativeRules)).isEqualTo(UP_TO_DATE)

        original.file("build").deleteRecursively()
        assertThat(original.run("conformance", nativeRules)).isEqualTo(FROM_CACHE)
        assertThat(fixture("relocated", populate).run("conformance", nativeRules)).isEqualTo(FROM_CACHE)
        assertThat(invocationCount()).isEqualTo(1)

        assertThat(original.run("conformance", mapOf("ENABLE_NATIVE_RULES" to "false"))).isEqualTo(SUCCESS)
        assertThat(original.file("build/report.txt").readText().trim()).isEqualTo("PASS native=false runner=runner")

        original.write("install/lib/runner.jar", "changed")
        assertThat(original.run("conformance", nativeRules)).isEqualTo(SUCCESS)
        assertThat(invocationCount()).isEqualTo(3)
    }

    @Test
    fun `conformance fails when the harness fails`() {
        val failing =
            fixture("failing") {
                file("tools/harness").script("echo \"FAIL (failed: 1)\"\nexit 1")
                write("install/bin/runner", "runner")
                write("expected_failures.yaml", "")
                buildScript(
                    """
                    tasks.register<ProtovalidateConformance>("conformance") {
                        harness = layout.projectDirectory.file("tools/harness")
                        runnerDistribution.from(layout.projectDirectory.dir("install"))
                        runner = layout.projectDirectory.file("install/bin/runner")
                        expectedFailures = layout.projectDirectory.file("expected_failures.yaml")
                        suiteTimeout = "60s"
                        report = layout.buildDirectory.file("report.txt")
                    }
                    """.trimIndent()
                )
            }

        assertThat(failing.runAndFail("conformance").output).contains("FAIL (failed: 1)")
        assertThat(failing.file("build/report.txt").exists()).isFalse()
    }

    @Test
    fun `go install tracks the module and is not cached`() {
        val go =
            tools.resolve("go").script(
                """
                echo "${'$'}2" > "${'$'}GOBIN/tool"
                echo install >> "${invocations.absolutePath}"
                """.trimIndent()
            )

        fun populate(module: String): TaskFixture.() -> Unit =
            {
                buildScript(
                    """
                    tasks.register<GoInstall>("install") {
                        go = "${go.scriptPath()}"
                        module = "$module"
                        executable = layout.buildDirectory.file("gobin/tool")
                    }
                    """.trimIndent()
                )
            }

        val original = fixture("original", populate("example.com/tool@v1"))

        assertThat(original.run("install")).isEqualTo(SUCCESS)
        assertThat(original.run("install")).isEqualTo(UP_TO_DATE)

        original.file("build").deleteRecursively()
        assertThat(original.run("install")).isEqualTo(SUCCESS)

        populate("example.com/tool@v2")(original)
        assertThat(original.run("install")).isEqualTo(SUCCESS)
        assertThat(original.file("build/gobin/tool").readText().trim()).isEqualTo("example.com/tool@v2")
        assertThat(invocationCount()).isEqualTo(3)
    }
}
