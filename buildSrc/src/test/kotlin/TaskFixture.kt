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

import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import java.io.File
import java.util.Properties

internal class TaskFixture(
    private val projectDir: File,
    private val cacheDir: File
) {
    fun file(path: String) =
        projectDir.resolve(path)

    fun write(path: String, content: String) =
        file(path).apply {
            parentFile.mkdirs()
            writeText(content)
        }

    fun buildScript(tasks: String, classpath: List<File> = listOf(taskClasses)) {
        val entries = classpath.joinToString { "\"${it.scriptPath()}\"" }

        write("settings.gradle.kts", "rootProject.name = \"fixture\"\nbuildCache { local { directory = File(\"${cacheDir.scriptPath()}\") } }\n")
        write("build.gradle.kts", "buildscript { dependencies { classpath(files($entries)) } }\n\n$tasks\n")
    }

    fun run(task: String, environment: Map<String, String> = emptyMap()): TaskOutcome? =
        runner(task, environment).build().outcome(task)

    fun runAndFail(task: String): BuildResult =
        runner(task, emptyMap()).buildAndFail()

    private fun runner(task: String, environment: Map<String, String>) =
        GradleRunner.create()
            .withProjectDir(projectDir)
            .withArguments(task, "--build-cache", "--stacktrace")
            .withEnvironment(System.getenv() + environment)

    private fun BuildResult.outcome(task: String) =
        task(":$task")?.outcome
}

internal fun File.script(content: String) =
    apply {
        parentFile.mkdirs()
        writeText("#!/bin/sh\n$content\n")
        setExecutable(true)
    }

internal fun File.scriptPath() =
    absolutePath.replace("\\", "/")

private val taskClasses = File(VerifyBootstrap::class.java.protectionDomain.codeSource.location.toURI())

internal val buildLogicClasspath =
    Properties()
        .apply { VerifyBootstrap::class.java.classLoader.getResourceAsStream("plugin-under-test-metadata.properties")!!.use(::load) }
        .getProperty("implementation-classpath")
        .split(File.pathSeparator)
        .map(::File)
