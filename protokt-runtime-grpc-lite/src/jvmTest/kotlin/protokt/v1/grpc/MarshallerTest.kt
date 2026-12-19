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
import io.grpc.Drainable
import io.grpc.KnownLength
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import protokt.v1.AbstractDeserializer
import protokt.v1.AbstractMessage
import protokt.v1.OnlyForUseByGeneratedProtoCode
import protokt.v1.ProtobufJavaCodec
import protokt.v1.ProtoktRuntime
import protokt.v1.Reader
import protokt.v1.UnknownField
import protokt.v1.UnknownFieldSet
import protokt.v1.Writer
import java.io.ByteArrayOutputStream

class MarshallerTest {
    private val message =
        TestMessage(
            UnknownFieldSet.Builder()
                .apply {
                    add(UnknownField.varint(1u, 150))
                    add(UnknownField.lengthDelimited(2u, "payload".encodeToByteArray()))
                }
                .build()
        )

    private val marshaller = Marshaller(TestMessage)

    companion object {
        @BeforeAll
        @JvmStatic
        fun configureRuntime() {
            ProtoktRuntime.configure(ProtobufJavaCodec)
        }
    }

    @Test
    fun `stream reports its length without serializing`() {
        val stream = marshaller.stream(message)

        assertThat(stream).isInstanceOf(KnownLength::class.java)
        assertThat(stream.available()).isEqualTo(message.serializedSize())
        assertThat(message.serializations).isEqualTo(0)
    }

    @Test
    fun `stream drains the message once into the target`() {
        val expected = message.serialize()
        message.serializations = 0
        val stream = marshaller.stream(message)
        val target = ByteArrayOutputStream()

        val written = (stream as Drainable).drainTo(target)

        assertThat(target.toByteArray()).isEqualTo(expected)
        assertThat(written).isEqualTo(expected.size)
        assertThat(message.serializations).isEqualTo(1)
        assertThat(stream.available()).isEqualTo(0)
        assertThat(stream.read()).isEqualTo(-1)
        assertThat(stream.drainTo(ByteArrayOutputStream())).isEqualTo(0)
    }

    @Test
    fun `stream can be read directly`() {
        val expected = message.serialize()

        assertThat(marshaller.stream(message).readBytes()).isEqualTo(expected)
    }

    @Test
    fun `partially read stream drains the remainder`() {
        val expected = message.serialize()
        val stream = marshaller.stream(message)
        val target = ByteArrayOutputStream()

        assertThat(stream.read()).isEqualTo(expected[0].toInt())
        assertThat(stream.available()).isEqualTo(expected.size - 1)
        val written = (stream as Drainable).drainTo(target)

        assertThat(target.toByteArray()).isEqualTo(expected.copyOfRange(1, expected.size))
        assertThat(written).isEqualTo(expected.size - 1)
    }

    @Test
    fun `parse reads a marshalled stream`() {
        assertThat(marshaller.parse(marshaller.stream(message))).isEqualTo(message)
    }
}

private class TestMessage(
    override val unknownFields: UnknownFieldSet
) : AbstractMessage() {
    var serializations = 0

    override fun serializedSize() =
        unknownFields.size()

    override fun serialize(writer: Writer) {
        serializations++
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
