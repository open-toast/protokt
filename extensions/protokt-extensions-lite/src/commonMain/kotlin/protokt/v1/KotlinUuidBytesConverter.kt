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

import kotlin.uuid.Uuid

object KotlinUuidBytesConverter : Converter<Bytes, Uuid> {
    override val wireType = Bytes::class

    override val valueType = Uuid::class

    override fun wrap(unwrapped: Bytes): Uuid {
        val bytes = unwrapped.bytes

        require(bytes.size == Uuid.SIZE_BYTES) {
            "UUID source must have size ${Uuid.SIZE_BYTES}; had ${bytes.size}"
        }

        return Uuid.fromByteArray(bytes)
    }

    override fun unwrap(wrapped: Uuid): Bytes =
        Bytes.from(wrapped.toByteArray())
}
