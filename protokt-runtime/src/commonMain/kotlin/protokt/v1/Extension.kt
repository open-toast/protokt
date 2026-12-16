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

/**
 * An extension of [E] that a caller can name ahead of time, as passed to [validateExtensions].
 */
@Beta
sealed interface KnownExtension<in E : Message>

@Beta
class Extension<in E : Message, out T>(
    val number: UInt,
    internal val codec: ExtensionCodec<@UnsafeVariance T>
) : KnownExtension<E>

@Beta
class RepeatedExtension<in E : Message, out T>(
    val number: UInt,
    internal val codec: ExtensionCodec<@UnsafeVariance T>
) : KnownExtension<E>

@Beta
operator fun <E : Message, T> E.get(ext: Extension<E, T>): T? {
    val field = unknownFields[ext.number] ?: return null
    return ext.codec.decodeSingular(field)
}

@Beta
operator fun <E : Message, T> E.get(ext: RepeatedExtension<E, T>): List<T> {
    val field = unknownFields[ext.number] ?: return emptyList()
    return ext.codec.decodeRepeated(field)
}

/**
 * Decodes each of [extensions] present on this message so that a malformed value fails here instead of on first
 * access. Extensions are otherwise kept as unknown fields and decoded when read.
 *
 * @throws ProtoktDecodeException if a value cannot be decoded
 */
@Beta
fun <E : Message> E.validateExtensions(extensions: Iterable<KnownExtension<E>>): E {
    extensions.forEach {
        when (it) {
            is Extension<E, *> -> this[it]
            is RepeatedExtension<E, *> -> this[it]
        }
    }
    return this
}
