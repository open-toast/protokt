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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class UnknownFieldTest {
    @Test
    fun fieldNumberZeroIsRejected() {
        assertFailsWith<IllegalArgumentException> { UnknownField.varint(0u, 1) }
        assertFailsWith<IllegalArgumentException> { UnknownField.fixed32(0u, 1u) }
        assertFailsWith<IllegalArgumentException> { UnknownField.fixed64(0u, 1u) }
        assertFailsWith<IllegalArgumentException> { UnknownField.lengthDelimited(0u, byteArrayOf()) }
    }

    @Test
    fun fieldNumberAboveTheProtobufLimitIsRejected() {
        assertFailsWith<IllegalArgumentException> { UnknownField.varint(536870912u, 1) }
        assertFailsWith<IllegalArgumentException> { UnknownField.varint(UInt.MAX_VALUE, 1) }
    }

    @Test
    fun smallestAndLargestFieldNumbersAreAccepted() {
        assertEquals(1u, UnknownField.varint(1u, 1).fieldNumber)
        assertEquals(536870911u, UnknownField.varint(536870911u, 1).fieldNumber)
    }
}
