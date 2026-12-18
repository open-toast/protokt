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

package protokt.v1.testing

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow

class WrappedDefaultsTest {
    @Test
    fun `object methods do not throw on a default message with wrapped fields`() {
        val message = Wrappers.deserialize(byteArrayOf())

        assertDoesNotThrow { message.toString() }
        assertDoesNotThrow { message.hashCode() }
        assertDoesNotThrow { message == Wrappers.deserialize(byteArrayOf()) }
    }

    @Test
    fun `messages with equal wire bytes in a wrapped field are equal without converting`() {
        val first = Wrappers.deserialize(invalidUuid)
        val second = Wrappers.deserialize(invalidUuid)

        assertThat(first).isEqualTo(second)
        assertThat(first.hashCode()).isEqualTo(second.hashCode())
        assertThat(first).isNotEqualTo(Wrappers.deserialize(byteArrayOf()))
    }
}

private val invalidUuid =
    byteArrayOf(0x12, 0x03, 1, 2, 3)
