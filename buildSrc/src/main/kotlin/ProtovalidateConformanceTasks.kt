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

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.io.ByteArrayOutputStream
import javax.inject.Inject

@DisableCachingByDefault(because = "The installed binary is specific to the host platform")
abstract class GoInstall @Inject constructor(
    private val execOperations: ExecOperations
) : DefaultTask() {
    @get:Internal
    abstract val go: Property<String>

    @get:Input
    abstract val module: Property<String>

    @get:OutputFile
    abstract val executable: RegularFileProperty

    init {
        go.convention("go")
    }

    @TaskAction
    fun install() {
        val gobin = executable.get().asFile.parentFile.absolutePath

        execOperations.exec {
            environment("GOBIN", gobin)
            commandLine(go.get(), "install", module.get())
        }
    }
}

@CacheableTask
abstract class BufExport @Inject constructor(
    private val execOperations: ExecOperations
) : DefaultTask() {
    @get:Internal
    abstract val buf: RegularFileProperty

    @get:Input
    abstract val module: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun export() {
        val output = outputDir.get().asFile
        output.deleteRecursively()

        execOperations.exec {
            commandLine(buf.get().asFile.absolutePath, "export", module.get(), "--output=${output.absolutePath}")
        }
    }
}

@CacheableTask
abstract class ProtovalidateConformance @Inject constructor(
    private val execOperations: ExecOperations
) : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val harness: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val runnerDistribution: ConfigurableFileCollection

    @get:Internal
    abstract val runner: RegularFileProperty

    @get:Nested
    @get:Optional
    abstract val javaLauncher: Property<JavaLauncher>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val expectedFailures: RegularFileProperty

    @get:Input
    @get:Optional
    abstract val enableNativeRules: Property<String>

    @get:Input
    abstract val suiteTimeout: Property<String>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun run() {
        val output = ByteArrayOutputStream()
        val result =
            execOperations.exec {
                environment("JAVA_OPTS", "-Xmx64M")
                environment("GOMEMLIMIT", "40MiB")
                javaLauncher.orNull?.let { environment("JAVA_HOME", it.metadata.installationPath.asFile.absolutePath) }
                enableNativeRules.orNull?.let { environment("ENABLE_NATIVE_RULES", it) }
                commandLine(
                    harness.get().asFile.absolutePath,
                    "--strict_message",
                    "--strict_error",
                    "--timeout",
                    suiteTimeout.get(),
                    "--expected_failures",
                    expectedFailures.get().asFile.absolutePath,
                    runner.get().asFile.absolutePath
                )
                standardOutput = output
                isIgnoreExitValue = true
            }

        logger.lifecycle(output.toString())
        result.assertNormalExitValue()
        report.get().asFile.writeBytes(output.toByteArray())
    }
}
