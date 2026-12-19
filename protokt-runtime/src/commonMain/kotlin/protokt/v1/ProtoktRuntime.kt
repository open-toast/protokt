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

package protokt.v1

import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * Selects the process-wide codec and collection implementation.
 *
 * A selection applies to every serialization, deserialization and message collection built after it. It can be
 * changed at any time. Operations already in progress finish with the implementation they started with.
 */
@OptIn(ExperimentalAtomicApi::class)
object ProtoktRuntime {
    private val activeCodec = AtomicReference<Codec>(ProtoktCodec)
    private val activeCollectionFactory = AtomicReference<CollectionFactory>(DefaultCollectionFactory)

    internal val codec
        get() = activeCodec.load()

    internal val collectionFactory
        get() = activeCollectionFactory.load()

    /**
     * Selects [codec] and leaves the collection implementation unchanged.
     */
    fun configure(codec: Codec) {
        activeCodec.store(codec)
    }

    /**
     * Selects [collectionFactory] and leaves the codec unchanged.
     */
    fun configure(collectionFactory: CollectionFactory) {
        activeCollectionFactory.store(collectionFactory)
    }

    /**
     * Selects [codec] and [collectionFactory].
     */
    fun configure(
        codec: Codec,
        collectionFactory: CollectionFactory,
    ) {
        configure(codec)
        configure(collectionFactory)
    }
}
