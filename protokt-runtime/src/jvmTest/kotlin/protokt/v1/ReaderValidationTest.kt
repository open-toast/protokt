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
import com.google.protobuf.InvalidProtocolBufferException
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.io.OutputStream

@OptIn(OnlyForUseByGeneratedProtoCode::class)
class ReaderValidationTest {
    companion object {
        @JvmStatic
        fun codecs(): List<Codec> =
            listOf(
                ProtoktCodec,
                loadCodec("protokt.v1.ProtobufJavaCodec"),
                loadCodec("protokt.v1.KotlinxIoCodec"),
                loadCodec("protokt.v1.OptimalKmpCodec"),
                loadCodec("protokt.v1.OptimalJvmCodec")
            )

        private fun loadCodec(fqcn: String): Codec =
            Class.forName(fqcn).getField("INSTANCE").get(null) as Codec

        private val NEGATIVE_ONE_VARINT =
            byteArrayOf(
                0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
                0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x01
            )

        private val INT_MAX_VARINT =
            byteArrayOf(
                0xFF.toByte(),
                0xFF.toByte(),
                0xFF.toByte(),
                0xFF.toByte(),
                0x07
            )
    }

    @Nested
    inner class NegativeLength {
        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `negative string length`(codec: Codec) {
            val bytes = byteArrayOf(0x0a) + NEGATIVE_ONE_VARINT
            val reader = codec.reader(bytes)
            reader.readTag()
            val ex = assertThrows<ProtoktDecodeException> { reader.readString() }
            assertThat(ex).hasMessageThat().endsWith("an embedded string or message which claimed to have negative size.")
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `negative bytes length`(codec: Codec) {
            val bytes = byteArrayOf(0x0a) + NEGATIVE_ONE_VARINT
            val reader = codec.reader(bytes)
            reader.readTag()
            val ex = assertThrows<ProtoktDecodeException> { reader.readBytes() }
            assertThat(ex).hasMessageThat().endsWith("an embedded string or message which claimed to have negative size.")
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `negative message length`(codec: Codec) {
            val bytes = byteArrayOf(0x0a) + NEGATIVE_ONE_VARINT
            val reader = codec.reader(bytes)
            reader.readTag()
            val ex = assertThrows<ProtoktDecodeException> { reader.readMessage(EmptyMessage) }
            assertThat(ex).hasMessageThat().endsWith("an embedded string or message which claimed to have negative size.")
        }
    }

    @Nested
    inner class PrimitivePastNestedLimit {
        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `fixed32 past nested limit`(codec: Codec) {
            val bytes = byteArrayOf(
                0x0a, // outer: field 1, LEN
                0x02, // outer: nested message length = 2
                0x0d, // inner: field 1, wire type 5 (FIXED32) - 1 of 2 bytes
                0x01, // inner: 1 byte of data - 2 of 2 bytes
                0x02,
                0x03,
                0x04 // OUTSIDE nested limit
            )
            val reader = codec.reader(bytes)
            reader.readTag()
            val ex = assertThrows<ProtoktDecodeException> { reader.readMessage(Fixed32FieldMessage) }
            assertThat(ex).hasMessageThat().isEqualTo(WireFormat.TRUNCATED_MESSAGE)
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `fixed64 past nested limit`(codec: Codec) {
            val bytes = byteArrayOf(
                0x0a, // outer: field 1, LEN
                0x02, // outer: nested message length = 2
                0x09, // inner: field 1, wire type 1 (FIXED64)
                0x01, // inner: 1 byte of data
                0x02, 0x03, 0x04, 0x05, 0x06, 0x07 // OUTSIDE nested limit
            )
            val reader = codec.reader(bytes)
            reader.readTag()
            val ex = assertThrows<ProtoktDecodeException> { reader.readMessage(Fixed64FieldMessage) }
            assertThat(ex).hasMessageThat().isEqualTo(WireFormat.TRUNCATED_MESSAGE)
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `varint past nested limit`(codec: Codec) {
            val bytes = byteArrayOf(
                0x0a, // outer: field 1, LEN
                0x01, // outer: nested message length = 1
                0x80.toByte(), // inside limit: continuation bit set
                0x01 // OUTSIDE limit: varint terminator
            )
            val reader = codec.reader(bytes)
            reader.readTag()
            val ex = assertThrows<ProtoktDecodeException> { reader.readMessage(VarintFieldMessage) }
            assertThat(ex).hasMessageThat().isEqualTo(WireFormat.TRUNCATED_MESSAGE)
        }
    }

    @Nested
    inner class RecursionDepth {
        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `deep recursion rejected`(codec: Codec) {
            val bytes = buildDeeplyNestedMessage(200)
            val reader = codec.reader(bytes)
            val ex =
                assertThrows<ProtoktDecodeException> {
                    reader.readTag()
                    reader.readMessage(RecursiveMessage)
                }
            assertThat(ex).hasMessageThat()
                .isEqualTo(WireFormat.TOO_MANY_LEVELS_OF_NESTING)
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `moderate recursion allowed`(codec: Codec) {
            val bytes = buildDeeplyNestedMessage(50)
            val reader = codec.reader(bytes)
            reader.readTag()
            reader.readMessage(RecursiveMessage)
        }
    }

    @Nested
    inner class NestedExceedsParentLimit {
        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `nested length exceeds parent`(codec: Codec) {
            val bytes = byteArrayOf(
                0x0a, // wrapper: field 1, LEN
                0x04, // wrapper: length = 4
                0x0a, // inner:   field 1, LEN
                0x64, // inner:   length = 100 (way past parent's 2 remaining)
                0x00,
                0x00 // filler
            )
            val reader = codec.reader(bytes)
            reader.readTag()
            val ex = assertThrows<ProtoktDecodeException> { reader.readMessage(NestedLenDelimitedMessage) }
            assertThat(ex).hasMessageThat().isEqualTo(WireFormat.TRUNCATED_MESSAGE)
        }
    }

    @Nested
    inner class IntegerOverflow {
        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `message length overflow`(codec: Codec) {
            val bytes = byteArrayOf(0x0a) + INT_MAX_VARINT + byteArrayOf(0x00, 0x00)
            val reader = codec.reader(bytes)
            reader.readTag()
            assertThrows<ProtoktDecodeException> { reader.readMessage(EmptyMessage) }
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `huge string length`(codec: Codec) {
            val bytes = byteArrayOf(0x0a) + INT_MAX_VARINT + byteArrayOf(0x00)
            val reader = codec.reader(bytes)
            reader.readTag()
            val ex = assertThrows<ProtoktDecodeException> { reader.readString() }
            assertThat(ex).hasMessageThat().isEqualTo(WireFormat.TRUNCATED_MESSAGE)
        }
    }

    @Nested
    inner class MalformedWireData {
        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `invalid UTF-8`(codec: Codec) {
            val malformedPayloads =
                listOf(
                    byteArrayOf(0xC0.toByte(), 0xAF.toByte()),
                    byteArrayOf(0x80.toByte()),
                    byteArrayOf(0xED.toByte(), 0xA0.toByte(), 0x80.toByte()),
                    byteArrayOf(0xE2.toByte(), 0x82.toByte()),
                    byteArrayOf(0xF4.toByte(), 0x90.toByte(), 0x80.toByte(), 0x80.toByte()),
                    byteArrayOf(0xE2.toByte(), 0x28, 0xA1.toByte()),
                )

            malformedPayloads.forEach { payload ->
                val reader = codec.reader(byteArrayOf(0x0A, payload.size.toByte()) + payload)
                reader.readTag()

                val exception = assertThrows<ProtoktDecodeException> { reader.readString() }
                assertThat(exception).hasMessageThat().isEqualTo(WireFormat.INVALID_UTF8)

                val converterReader = codec.reader(byteArrayOf(0x0A, payload.size.toByte()) + payload)
                converterReader.readTag()
                val converterException =
                    assertThrows<ProtoktDecodeException> { StringConverter.readValidatedBytes(converterReader) }
                assertThat(converterException).hasMessageThat().isEqualTo(WireFormat.INVALID_UTF8)
            }
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `valid UTF-8 boundary code points`(codec: Codec) {
            val value = "\u0000\u007F\u0080\u07FF\u0800\uD7FF\uE000\uFFFF\uD800\uDC00\uDBFF\uDFFF"
            val payload = value.encodeToByteArray()
            val reader = codec.reader(byteArrayOf(0x0A, payload.size.toByte()) + payload)
            reader.readTag()

            assertThat(reader.readString()).isEqualTo(value)
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `invalid tag`(codec: Codec) {
            assertThrows<ProtoktDecodeException> {
                codec.reader(byteArrayOf(0x00)).readTag()
            }
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `invalid wire type`(codec: Codec) {
            val reader = codec.reader(byteArrayOf(0x0e))
            reader.readTag()

            assertThrows<ProtoktDecodeException> {
                reader.readUnknown()
            }
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `overlong varint`(codec: Codec) {
            val reader = codec.reader(byteArrayOf(0x08) + ByteArray(11) { 0x80.toByte() })
            reader.readTag()

            val exception =
                assertThrows<ProtoktDecodeException> {
                    reader.readUInt64()
                }
            assertThat(exception).hasMessageThat().isEqualTo(WireFormat.MALFORMED_VARINT)
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `largest tag is accepted`(codec: Codec) {
            val largest = byteArrayOf(0xF8.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x0F)

            assertThat(codec.reader(largest).readTag()).isEqualTo(0xFFFFFFF8u)
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `tag with a field number above 29 bits is rejected`(codec: Codec) {
            val slightlyTooHigh = byteArrayOf(0x88.toByte(), 0x80.toByte(), 0x80.toByte(), 0x80.toByte(), 0x40)

            val exception =
                assertThrows<ProtoktDecodeException> {
                    codec.reader(slightlyTooHigh).readTag()
                }
            assertThat(exception).hasMessageThat().isEqualTo(WireFormat.TAG_TOO_LARGE)
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `tag padded past five bytes is rejected`(codec: Codec) {
            val padded = byteArrayOf(0x88.toByte()) + ByteArray(7) { 0x80.toByte() } + byteArrayOf(0x00)

            val exception =
                assertThrows<ProtoktDecodeException> {
                    codec.reader(padded).readTag()
                }
            assertThat(exception).hasMessageThat().isEqualTo(WireFormat.MALFORMED_VARINT)
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `overlong tag varint`(codec: Codec) {
            val exception =
                assertThrows<ProtoktDecodeException> {
                    codec.reader(ByteArray(10) { 0x80.toByte() } + byteArrayOf(0x01)).readTag()
                }
            assertThat(exception).hasMessageThat().isEqualTo(WireFormat.MALFORMED_VARINT)
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `truncated tag`(codec: Codec) {
            assertThrows<ProtoktDecodeException> {
                codec.reader(byteArrayOf(0x80.toByte())).readTag()
            }
        }

        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `group wire type`(codec: Codec) {
            val reader = codec.reader(byteArrayOf(0x0b))
            reader.readTag()

            assertThrows<ProtoktDecodeException> {
                reader.readUnknown()
            }
        }

        @Test
        fun `protobuf-java cause retained`() {
            val reader = loadCodec("protokt.v1.ProtobufJavaCodec").reader(byteArrayOf(0x0a, 0x02, 0x01))
            reader.readTag()

            val exception = assertThrows<ProtoktDecodeException> { reader.readBytes() }
            assertThat(exception).hasCauseThat().isInstanceOf(InvalidProtocolBufferException::class.java)
        }
    }

    @Nested
    inner class CallbackFailures {
        @ParameterizedTest
        @MethodSource("protokt.v1.ReaderValidationTest#codecs")
        fun `application exception is not wrapped and reader state is restored`(codec: Codec) {
            val reader = codec.reader(byteArrayOf(0x0a, 0x00, 0x10, 0x01))
            reader.readTag()

            assertThrows<ApplicationDecodeException> {
                reader.readMessage(ThrowingDeserializer)
            }

            assertThat(reader.readTag()).isEqualTo(0x10u)
            assertThat(reader.readUInt64()).isEqualTo(1uL)
        }
    }

    private fun buildDeeplyNestedMessage(depth: Int): ByteArray {
        var inner = byteArrayOf()
        repeat(depth) {
            val lengthVarint = encodeVarint32(inner.size)
            inner = byteArrayOf(0x0a) + lengthVarint + inner
        }
        return inner
    }

    private fun encodeVarint32(value: Int): ByteArray {
        val result = mutableListOf<Byte>()
        var v = value
        while (v and 0x7f.inv() != 0) {
            result.add(((v and 0x7f) or 0x80).toByte())
            v = v ushr 7
        }
        result.add(v.toByte())
        return result.toByteArray()
    }
}

private class ApplicationDecodeException : RuntimeException()

private object ThrowingDeserializer : AbstractDeserializer<EmptyMessage>() {
    override fun deserialize(reader: Reader): EmptyMessage =
        throw ApplicationDecodeException()
}

@OptIn(OnlyForUseByGeneratedProtoCode::class)
private object EmptyMessage : AbstractDeserializer<EmptyMessage>(), Message {
    override val unknownFields = UnknownFieldSet.empty()

    override fun serialize(outputStream: OutputStream) {
        outputStream.write(serialize())
    }

    override fun serializedSize() =
        0
    override fun serialize(writer: Writer) {}
    override fun serialize() =
        byteArrayOf()

    override fun deserialize(reader: Reader): EmptyMessage {
        while (true) {
            when (reader.readTag()) {
                0u -> return this
                else -> reader.readUnknown()
            }
        }
    }
}

@OptIn(OnlyForUseByGeneratedProtoCode::class)
private object Fixed32FieldMessage : AbstractDeserializer<Fixed32FieldMessage>(), Message {
    override val unknownFields = UnknownFieldSet.empty()

    override fun serialize(outputStream: OutputStream) {
        outputStream.write(serialize())
    }

    override fun serializedSize() =
        0
    override fun serialize(writer: Writer) {}
    override fun serialize() =
        byteArrayOf()

    override fun deserialize(reader: Reader): Fixed32FieldMessage {
        while (true) {
            when (reader.readTag()) {
                0u -> return this

                // field 1, FIXED32
                0x0du -> reader.readFixed32()

                else -> reader.readUnknown()
            }
        }
    }
}

@OptIn(OnlyForUseByGeneratedProtoCode::class)
private object Fixed64FieldMessage : AbstractDeserializer<Fixed64FieldMessage>(), Message {
    override val unknownFields = UnknownFieldSet.empty()

    override fun serialize(outputStream: OutputStream) {
        outputStream.write(serialize())
    }

    override fun serializedSize() =
        0
    override fun serialize(writer: Writer) {}
    override fun serialize() =
        byteArrayOf()

    override fun deserialize(reader: Reader): Fixed64FieldMessage {
        while (true) {
            when (reader.readTag()) {
                0u -> return this

                // field 1, FIXED64
                0x09u -> reader.readFixed64()

                else -> reader.readUnknown()
            }
        }
    }
}

@OptIn(OnlyForUseByGeneratedProtoCode::class)
private object VarintFieldMessage : AbstractDeserializer<VarintFieldMessage>(), Message {
    override val unknownFields = UnknownFieldSet.empty()

    override fun serialize(outputStream: OutputStream) {
        outputStream.write(serialize())
    }

    override fun serializedSize() =
        0
    override fun serialize(writer: Writer) {}
    override fun serialize() =
        byteArrayOf()

    override fun deserialize(reader: Reader): VarintFieldMessage {
        while (true) {
            when (reader.readTag()) {
                0u -> return this
                else -> reader.readUnknown()
            }
        }
    }
}

@OptIn(OnlyForUseByGeneratedProtoCode::class)
private object NestedLenDelimitedMessage : AbstractDeserializer<NestedLenDelimitedMessage>(), Message {
    override val unknownFields = UnknownFieldSet.empty()

    override fun serialize(outputStream: OutputStream) {
        outputStream.write(serialize())
    }

    override fun serializedSize() =
        0
    override fun serialize(writer: Writer) {}
    override fun serialize() =
        byteArrayOf()

    override fun deserialize(reader: Reader): NestedLenDelimitedMessage {
        while (true) {
            when (reader.readTag()) {
                0u -> return this

                // field 1, LEN
                0x0au -> reader.readMessage(EmptyMessage)

                else -> reader.readUnknown()
            }
        }
    }
}

@OptIn(OnlyForUseByGeneratedProtoCode::class)
private object RecursiveMessage : AbstractDeserializer<RecursiveMessage>(), Message {
    override val unknownFields = UnknownFieldSet.empty()

    override fun serialize(outputStream: OutputStream) {
        outputStream.write(serialize())
    }

    override fun serializedSize() =
        0
    override fun serialize(writer: Writer) {}
    override fun serialize() =
        byteArrayOf()

    override fun deserialize(reader: Reader): RecursiveMessage {
        while (true) {
            when (reader.readTag()) {
                0u -> return this

                // field 1, LEN (self)
                0x0au -> reader.readMessage(RecursiveMessage)

                else -> reader.readUnknown()
            }
        }
    }
}
