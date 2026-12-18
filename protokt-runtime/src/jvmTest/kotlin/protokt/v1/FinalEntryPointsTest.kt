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

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.io.InputStream
import java.io.OutputStream
import java.lang.reflect.Modifier
import java.nio.ByteBuffer

class FinalEntryPointsTest {
    @Test
    fun `message serialization entry points are final`() {
        assertThat(isFinal(AbstractMessage::class.java, "serialize")).isTrue()
        assertThat(isFinal(AbstractMessage::class.java, "serialize", OutputStream::class.java)).isTrue()
    }

    @Test
    fun `deserialization entry points other than the reader are final`() {
        val deserializer = AbstractDeserializer::class.java

        assertThat(isFinal(deserializer, "deserialize", Bytes::class.java)).isTrue()
        assertThat(isFinal(deserializer, "deserialize", ByteArray::class.java)).isTrue()
        assertThat(isFinal(deserializer, "deserialize", BytesSlice::class.java)).isTrue()
        assertThat(isFinal(deserializer, "deserialize", InputStream::class.java)).isTrue()
        assertThat(isFinal(deserializer, "deserialize", ByteBuffer::class.java)).isTrue()
        assertThat(isFinal(deserializer, "deserialize", Reader::class.java)).isFalse()
    }
}

private fun isFinal(type: Class<*>, name: String, vararg parameters: Class<*>) =
    Modifier.isFinal(type.getMethod(name, *parameters).modifiers)
