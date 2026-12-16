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
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.util.zip.ZipFile

@CacheableTask
abstract class VerifyGrpcKotlinGeneratorPackaging : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val codegenJar: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val grpcKotlinClasses = classEntries(codegenJar.get().asFile).filter { it.startsWith("io/grpc/kotlin/") }

        check("io/grpc/kotlin/generator/GeneratorRunner.class" in grpcKotlinClasses)
        check(grpcKotlinClasses.all { it.startsWith("io/grpc/kotlin/generator/") }) {
            "Codegen JAR contains grpc-kotlin runtime classes"
        }

        report.get().asFile.writeText(grpcKotlinClasses.joinToString(separator = "\n", postfix = "\n"))
    }
}

@CacheableTask
abstract class VerifyCodegenDistribution : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val jars: ConfigurableFileCollection

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val distribution = jars.files.sortedBy { it.name }
        check(distribution.none { it.name.startsWith("grpc-kotlin-shim-") })

        val ownersByClass = mutableMapOf<String, MutableList<String>>()
        distribution.forEach { jar ->
            classEntries(jar)
                .filterNot { it.endsWith("module-info.class") }
                .forEach { ownersByClass.getOrPut(it, ::mutableListOf).add(jar.name) }
        }

        val duplicateClasses = ownersByClass.filterValues { it.size > 1 }
        check(duplicateClasses.isEmpty()) {
            duplicateClasses.entries.joinToString(prefix = "Duplicate classes in codegen distribution:\n", separator = "\n") { (name, owners) ->
                "$name: ${owners.joinToString()}"
            }
        }

        report.get().asFile.writeText(distribution.joinToString(separator = "\n", postfix = "\n") { it.name })
    }
}

private fun classEntries(jar: File) =
    ZipFile(jar).use { archive ->
        archive.entries().asSequence()
            .map { it.name }
            .filter { it.endsWith(".class") }
            .toList()
    }
