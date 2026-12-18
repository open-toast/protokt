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

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "gradle-plugin-integration-test"

listOf(
    "jvm-regular",
    "jvm-lite",
    "multiplatform",
    "proto-dep",
    "wrapper-types"
).forEach { include(it) }

val androidGradlePluginMajorVersion = System.getProperty("android-integration.version", "8").substringBefore(".").toInt()

// AGP 8 cannot build its JDK image with the jlink from JDK 27
if (androidGradlePluginMajorVersion >= 9 || Runtime.version().feature() < 27) {
    include("android-test-fixtures")
}

// uses AGP 9's `kotlin.android` KMP target DSL
if (androidGradlePluginMajorVersion >= 9) {
    include("multiplatform-android")
}
