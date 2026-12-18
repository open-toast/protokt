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

class RepeatedPrimitiveWrappedTypesTest {
    private val wrapped =
        RepeatedPrimitiveWrappedTypes {
            int64 = listOf(LongBox(5), LongBox(300))
            fixed64 = listOf(ULongBox(1u), ULongBox(2u))
            unpackedInt64 = listOf(LongBox(5), LongBox(300))
            string = listOf(StringBox("a"), StringBox("b"))
        }

    private val plain =
        RepeatedPrimitiveTypes {
            int64 = listOf(5, 300)
            fixed64 = listOf(1u, 2u)
            unpackedInt64 = listOf(5, 300)
            string = listOf("a", "b")
        }

    @Test
    fun `wrapped repeated scalars serialize like unwrapped ones`() {
        assertThat(wrapped.serialize()).isEqualTo(plain.serialize())
        assertThat(wrapped.serializedSize()).isEqualTo(plain.serializedSize())
    }

    @Test
    fun `wrapped repeated scalars round trip`() {
        assertThat(RepeatedPrimitiveWrappedTypes.deserialize(wrapped.serialize())).isEqualTo(wrapped)
        assertThat(RepeatedPrimitiveWrappedTypes.deserialize(plain.serialize())).isEqualTo(wrapped)
        assertThat(RepeatedPrimitiveWrappedTypes.deserialize(plain.serialize()).serialize()).isEqualTo(plain.serialize())
    }

    @Test
    fun `empty wrapped repeated scalars serialize to nothing`() {
        assertThat(RepeatedPrimitiveWrappedTypes {}.serialize()).isEmpty()
    }
}
