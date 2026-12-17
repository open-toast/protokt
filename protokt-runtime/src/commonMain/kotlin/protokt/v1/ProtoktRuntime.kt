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
 * Each setting can be selected once, before its first use: the codec before the first serialization or
 * deserialization, and the collection implementation before the first message collection is built. Selecting the
 * value that is already active does nothing. Selecting a different value throws [IllegalStateException].
 */
object ProtoktRuntime {
    /**
     * Selects [codec] and leaves the collection implementation unchanged.
     */
    fun configure(codec: Codec) {
        RuntimeConfiguration.codec.configure(codec)
    }

    /**
     * Selects [collectionFactory] and leaves the codec unchanged.
     */
    fun configure(collectionFactory: CollectionFactory) {
        RuntimeConfiguration.collectionFactory.configure(collectionFactory)
    }

    /**
     * Selects [codec] and [collectionFactory]. Neither is changed if either selection is rejected.
     */
    fun configure(
        codec: Codec,
        collectionFactory: CollectionFactory,
    ) {
        RuntimeConfiguration.codec.requireConfigurable(codec)
        RuntimeConfiguration.collectionFactory.requireConfigurable(collectionFactory)
        RuntimeConfiguration.codec.configure(codec)
        RuntimeConfiguration.collectionFactory.configure(collectionFactory)
    }
}

internal object RuntimeConfiguration {
    val codec = RuntimeSetting<Codec>("codec", ProtoktCodec)
    val collectionFactory = RuntimeSetting<CollectionFactory>("collection factory", DefaultCollectionFactory)

    internal fun resetForTest() {
        codec.resetForTest()
        collectionFactory.resetForTest()
    }
}

@OptIn(ExperimentalAtomicApi::class)
internal class RuntimeSetting<T : Any>(
    private val name: String,
    private val default: T,
) {
    private val state = AtomicReference<State<T>>(State.Unconfigured())

    fun requireConfigurable(value: T) {
        when (val current = state.load()) {
            is State.Unconfigured -> Unit
            is State.Configured -> check(current.value === value) { "Protokt $name is already configured as ${describe(current.value)}; cannot configure ${describe(value)}" }
            is State.Active -> check(current.value === value) { "Protokt $name ${describe(current.value)} is already in use; cannot configure ${describe(value)}" }
        }
    }

    fun configure(value: T) {
        while (true) {
            val current = state.load()
            requireConfigurable(value)
            if (current !is State.Unconfigured || state.compareAndSet(current, State.Configured(value))) {
                return
            }
        }
    }

    fun active(): T {
        while (true) {
            when (val current = state.load()) {
                is State.Unconfigured -> {
                    if (state.compareAndSet(current, State.Active(default))) {
                        return default
                    }
                }

                is State.Configured -> {
                    if (state.compareAndSet(current, State.Active(current.value))) {
                        return current.value
                    }
                }

                is State.Active -> return current.value
            }
        }
    }

    fun resetForTest() {
        state.store(State.Unconfigured())
    }

    private fun describe(value: T) =
        value::class.simpleName

    private sealed interface State<T> {
        class Unconfigured<T> : State<T>

        class Configured<T>(
            val value: T,
        ) : State<T>

        class Active<T>(
            val value: T,
        ) : State<T>
    }
}
