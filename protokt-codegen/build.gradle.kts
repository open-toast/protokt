/*
 * Copyright (c) 2019 Toast, Inc.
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

import protokt.v1.gradle.CODEGEN_NAME

plugins {
    id("protokt.jvm-conventions")
    id("com.google.protobuf")
    alias(libs.plugins.buildConfig)
    application
}

val grpcKotlinGenerator = configurations.create("grpcKotlinGenerator")
configurations.compileOnly {
    extendsFrom(grpcKotlinGenerator)
}

dependencies {
    grpcKotlinGenerator(libs.grpc.kotlin.gen) {
        artifact {
            name = "protoc-gen-grpc-kotlin"
            classifier = "jdk8"
            type = "jar"
            extension = "jar"
        }
    }
}

defaultProtoc()

enablePublishing(defaultJars = false)

application {
    applicationName = CODEGEN_NAME
    mainClass.set("protokt.v1.codegen.MainKt")
}

tasks.named<CreateStartScripts>("startScripts") {
    doLast {
        // Replace the long enumerated classpath with a wildcard to avoid
        // exceeding Windows' command line length limit
        windowsScript.writeText(
            windowsScript.readText().replace(
                Regex("set CLASSPATH=.*"),
                "set CLASSPATH=%APP_HOME%\\\\lib\\\\*"
            )
        )
        unixScript.writeText(
            unixScript.readText().replace(
                Regex("CLASSPATH=.*"),
                "CLASSPATH=\\\$APP_HOME/lib/*"
            )
        )
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-opt-in=protokt.v1.OnlyForUseByGeneratedProtoCode")
        freeCompilerArgs.add("-opt-in=protokt.v1.ProtoktExtensionApi")
        freeCompilerArgs.add("-opt-in=protokt.v1.Beta")
    }
}

dependencies {
    implementation(project(":protokt-bootstrap"))
    implementation(project(":protokt-runtime-protobuf-java"))
    implementation(project(":protokt-runtime-grpc-lite"))
    implementation(kotlin("reflect"))

    implementation(libs.grpc.kotlin.stub)
    implementation(libs.grpc.stub)
    implementation(libs.kotlinLogging)
    implementation(libs.kotlinPoet)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.ktlint)
    implementation(libs.ktlintRuleSetStandard)
    implementation(libs.protobuf.java)
    implementation(libs.slf4jSimple)

    testImplementation(project(":testing:testing-util"))

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.truth)
}

val grpcKotlinGeneratorClasses =
    tasks.register<Sync>("extractGrpcKotlinGeneratorClasses") {
        from(
            provider {
                zipTree(grpcKotlinGenerator.singleFile)
                    .matching { include("io/grpc/kotlin/generator/**") }
            }
        )
        into(layout.buildDirectory.dir("grpc-kotlin-generator-classes"))
    }

dependencies {
    testRuntimeOnly(files(grpcKotlinGeneratorClasses))
}

tasks.named<Jar>("jar") {
    from(grpcKotlinGeneratorClasses)
}

val verifyGrpcKotlinGeneratorPackaging by tasks.registering(VerifyGrpcKotlinGeneratorPackaging::class) {
    codegenJar = tasks.named<Jar>("jar").flatMap { it.archiveFile }
    report = layout.buildDirectory.file("reports/packaging/grpc-kotlin-generator-classes.txt")
}

val verifyCodegenDistribution by tasks.registering(VerifyCodegenDistribution::class) {
    jars.from(tasks.named<Sync>("installDist").map { fileTree(it.destinationDir.resolve("lib")) { include("*.jar") } })
    report = layout.buildDirectory.file("reports/packaging/codegen-distribution.txt")
}

tasks.named("check") {
    dependsOn(verifyGrpcKotlinGeneratorPackaging, verifyCodegenDistribution)
}

configure<PublishingExtension> {
    publications {
        create<MavenPublication>("dist") {
            artifact(
                mapOf(
                    "source" to tasks.findByName("distZip"),
                    "extension" to "zip",
                    "classifier" to "dist"
                )
            )
            artifactId = project.name
            version = "${rootProject.version}"
            groupId = "${rootProject.group}"
        }
    }
}

tasks.withType<Test> {
    afterEvaluate {
        val protoc = configurations.named("protobufToolsLocator_protoc").get().singleFile
        protoc.setExecutable(true)
        environment("PROTOC_PATH", protoc)
    }
}

val bootstrapDirPath = rootProject.file("protokt-bootstrap/src/main/kotlin").absolutePath

val downloadWellKnownProtos by tasks.registering(DownloadWellKnownProtos::class) {
    protobufVersion = libs.versions.protobuf.java
    outputDir = layout.buildDirectory.dir("well-known-protos")
}

val generateBootstrap by tasks.registering(GenerateBootstrap::class) {
    dependsOn("installDist", downloadWellKnownProtos)

    protoc = configurations.named("protobufToolsLocator_protoc").map { layout.projectDirectory.file(it.singleFile.absolutePath) }
    codegen = layout.buildDirectory.file("install/$CODEGEN_NAME/bin/$CODEGEN_NAME")
    codegenClasspath.from(tasks.named<Sync>("installDist").map { fileTree(it.destinationDir.resolve("lib")) { include("*.jar") } })
    extensionsProtoDir = rootProject.layout.projectDirectory.dir("extensions/protokt-extensions-lite/src/extensions-proto")
    wellKnownProtosDir = downloadWellKnownProtos.flatMap { it.outputDir }
    generatedDir = layout.buildDirectory.dir("regenerate-bootstrap")
}

val regenerateBootstrap by tasks.registering(RegenerateBootstrap::class) {
    description = "Regenerates checked-in bootstrap types from descriptor.proto, plugin.proto, and protokt.proto"
    group = "protokt"

    generatedDir = generateBootstrap.flatMap { it.generatedDir }
    bootstrapDir = layout.projectDirectory.dir(bootstrapDirPath)
}

val verifyBootstrap by tasks.registering(VerifyBootstrap::class) {
    description = "Verifies checked-in bootstrap types match what the current codegen would generate"
    group = "protokt"

    generatedDir = generateBootstrap.flatMap { it.generatedDir }
    bootstrapDir = layout.projectDirectory.dir(bootstrapDirPath)
    report = layout.buildDirectory.file("reports/bootstrap/verified-files.txt")
}

sourceSets {
    main {
        java {
            srcDir("../shared-src/codegen")
            srcDir("../shared-src/reflect")
        }
    }
}

buildConfig {
    useKotlinOutput { topLevelConstants = true }
    packageName.set("protokt.v1.gradle")
    buildConfigField("String", "DEFAULT_PROTOBUF_VERSION", "\"${libs.versions.protobuf.java.get()}\"")
    buildConfigField("String", "PROTOKT_VERSION", "\"$version\"")
}
