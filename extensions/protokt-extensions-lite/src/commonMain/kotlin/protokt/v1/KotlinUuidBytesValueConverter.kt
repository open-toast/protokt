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

import protokt.v1.google.protobuf.BytesValue
import kotlin.uuid.Uuid

object KotlinUuidBytesValueConverter : Converter<BytesValue, Uuid> {
    override val wireType = BytesValue::class

    override val valueType = Uuid::class

    override fun wrap(unwrapped: BytesValue): Uuid {
        require(unwrapped.unknownFields.isEmpty()) { "cannot wrap a BytesValue with unknown fields" }
        return KotlinUuidBytesConverter.wrap(unwrapped.value)
    }

    override fun unwrap(wrapped: Uuid) =
        BytesValue { value = KotlinUuidBytesConverter.unwrap(wrapped) }
}
