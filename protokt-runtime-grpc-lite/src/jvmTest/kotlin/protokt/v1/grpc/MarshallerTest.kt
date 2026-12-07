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

@file:OptIn(OnlyForUseByGeneratedProtoCode::class)

package protokt.v1.grpc

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import protokt.v1.AbstractDeserializer
import protokt.v1.AbstractMessage
import protokt.v1.OnlyForUseByGeneratedProtoCode
import protokt.v1.Reader
import protokt.v1.UnknownField
import protokt.v1.UnknownFieldSet
import protokt.v1.Writer

class MarshallerTest {
    @Test
    fun `parses a stream without a stream-capable codec`() {
        val message =
            TestMessage(
                UnknownFieldSet.Builder()
                    .apply { add(UnknownField.varint(1u, 150)) }
                    .build()
            )
        val marshaller = Marshaller(TestMessage)

        assertThat(marshaller.parse(marshaller.stream(message))).isEqualTo(message)
    }
}

private class TestMessage(
    override val unknownFields: UnknownFieldSet
) : AbstractMessage() {
    override fun serializedSize() =
        unknownFields.size()

    override fun serialize(writer: Writer) {
        writer.writeUnknown(unknownFields)
    }

    override fun equals(other: Any?) =
        other is TestMessage && other.unknownFields == unknownFields

    override fun hashCode() =
        unknownFields.hashCode()

    companion object : AbstractDeserializer<TestMessage>() {
        override fun deserialize(reader: Reader): TestMessage {
            val unknownFields = UnknownFieldSet.Builder()
            while (reader.readTag() != 0u) {
                unknownFields.add(reader.readUnknown())
            }
            return TestMessage(unknownFields.build())
        }
    }
}
