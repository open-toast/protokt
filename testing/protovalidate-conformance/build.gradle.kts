/*
 * Copyright (c) 2024 Toast, Inc.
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

import com.google.protobuf.gradle.proto
import org.gradle.api.distribution.plugins.DistributionPlugin.TASK_INSTALL_NAME
import protokt.v1.gradle.protokt

plugins {
    id("protokt.jvm-conventions")
    application
}

localProtokt(false)

protokt {
    formatOutput = false
}

dependencies {
    implementation(project(":protokt-protovalidate"))
    implementation(project(":protokt-reflect"))
    implementation(kotlin("reflect"))
    implementation(libs.classgraph)
    implementation(libs.protovalidateJava)

    testImplementation(project(":testing:testing-util"))
    testImplementation(libs.truth)
}

val protovalidateVersion = libs.versions.protovalidate.get()
val gobin = layout.buildDirectory.dir("gobin")

val installBuf by tasks.registering(GoInstall::class) {
    module = "github.com/bufbuild/buf/cmd/buf@v${libs.versions.buf.get()}"
    executable = gobin.map { it.file("buf") }
}

val downloadConformanceProtos by tasks.registering(BufExport::class) {
    dependsOn(installBuf)
    buf = installBuf.flatMap { it.executable }
    module = "buf.build/bufbuild/protovalidate-testing:v$protovalidateVersion"
    outputDir = layout.buildDirectory.dir("protovalidate/export")
}

sourceSets.main {
    proto {
        srcDir(downloadConformanceProtos.flatMap { it.outputDir })
    }
}

val installProtovalidateConformance by tasks.registering(GoInstall::class) {
    module = "github.com/bufbuild/protovalidate/tools/protovalidate-conformance@v$protovalidateVersion"
    executable = gobin.map { it.file("protovalidate-conformance") }
}

val conformance by tasks.registering(ProtovalidateConformance::class) {
    description = "Runs protovalidate conformance tests."
    val distribution = tasks.named<Sync>(TASK_INSTALL_NAME).map { it.destinationDir }

    harness = installProtovalidateConformance.flatMap { it.executable }
    runnerDistribution.from(distribution)
    runner = layout.file(distribution.map { it.resolve("bin/${project.name}") })
    javaLauncher = classgraphJavaLauncher()
    expectedFailures = layout.projectDirectory.file("expected_failures.yaml")
    enableNativeRules = providers.environmentVariable("ENABLE_NATIVE_RULES")
    suiteTimeout = "60s"
    report = layout.buildDirectory.file("reports/conformance/conformance.txt")
}

tasks.test { dependsOn(conformance) }

application {
    mainClass.set("protokt.v1.buf.validate.conformance.Main")
    applicationDefaultJvmArgs = emptyList()
}
