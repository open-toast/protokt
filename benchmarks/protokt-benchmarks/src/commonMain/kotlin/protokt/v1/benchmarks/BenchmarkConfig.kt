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

package protokt.v1.benchmarks

import protokt.v1.Codec
import protokt.v1.KotlinxIoCodec
import protokt.v1.PersistentCollectionFactory
import protokt.v1.ProtoktRuntime

fun applyBenchmarkConfig(collectionFactory: String, codec: String) {
    val requested = collectionFactory to codec
    check(appliedConfiguration == null || appliedConfiguration == requested) {
        "Benchmark runtime is already configured as $appliedConfiguration"
    }
    appliedConfiguration = requested

    val selectedCodec = if (codec == "protokt.v1.KotlinxIoCodec") KotlinxIoCodec else platformCodec(codec)
    selectedCodec?.let { ProtoktRuntime.configure(it) }
    if (collectionFactory == "protokt.v1.PersistentCollectionFactory") {
        ProtoktRuntime.configure(PersistentCollectionFactory)
    }
}

internal expect fun platformCodec(name: String): Codec?

private var appliedConfiguration: Pair<String, String>? = null
