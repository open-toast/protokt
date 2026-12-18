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

import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

plugins {
    id("protokt.multiplatform-published-conventions")
}

compatibleWithAndroid()
enableNativeTargets()

// Metadata compilation tasks produce spurious KLIB duplicate unique_name
// warnings when custom intermediate source sets (nonJvmMain) create
// multiple paths to commonMain.  Suppress -Werror for those tasks.
tasks.withType<KotlinCompilationTask<*>>()
    .matching { it.name.endsWith("KotlinMetadata") }
    .configureEach { compilerOptions { allWarningsAsErrors = false } }

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-opt-in=protokt.v1.OnlyForUseByGeneratedProtoCode")
        freeCompilerArgs.add("-opt-in=protokt.v1.ProtoktExtensionApi")
        freeCompilerArgs.add("-opt-in=protokt.v1.Beta")
    }

    sourceSets {
        val nonJvmMain by creating {
            dependsOn(commonMain.get())
        }

        jsMain.get().dependsOn(nonJvmMain)
        nativeMain.get().dependsOn(nonJvmMain)

        val jvmTest by getting {
            dependencies {
                implementation(project(":protokt-runtime-protobuf-java"))
                implementation(project(":protokt-runtime-kotlinx-io"))
                implementation(libs.protobuf.java)
            }
        }
    }
}
