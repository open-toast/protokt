/*
 * Copyright (c) 2022 Toast, Inc.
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

import protokt.v1.Bytes
import protokt.v1.ProtobufJsCodec
import protokt.v1.ProtoktRuntime
import protokt.v1.configureLong
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class ProtobufJsCodecBytesTest {
    @BeforeTest
    fun before() {
        configureLong()
        ProtoktRuntime.configure(ProtobufJsCodec)
    }

    private fun message() =
        JsBytesTest {
            prefix = "prefix"
            owned = Bytes.from(byteArrayOf(1, 2, 3))
            slice = Bytes.from(byteArrayOf(4, 5, 6)).toBytesSlice()
        }

    @Test
    fun bytes_do_not_alias_the_input_buffer() {
        val input = message().serialize()
        val deserialized = JsBytesTest.deserialize(input)

        input.fill(0)

        assertEquals(Bytes.from(byteArrayOf(1, 2, 3)), deserialized.owned)
        assertEquals("prefix", deserialized.prefix)
    }

    @Test
    fun bytes_slices_reserialize_their_own_range() {
        val input = message().serialize()

        assertContentEquals(input, JsBytesTest.deserialize(input).serialize())
    }
}
