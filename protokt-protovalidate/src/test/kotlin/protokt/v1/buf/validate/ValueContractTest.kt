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

package protokt.v1.buf.validate

import com.google.common.primitives.UnsignedLong
import com.google.common.truth.Truth.assertThat
import com.google.protobuf.ByteString
import com.google.protobuf.BytesValue
import com.google.protobuf.DescriptorProtos.DescriptorProto
import com.google.protobuf.DescriptorProtos.FieldDescriptorProto
import com.google.protobuf.DescriptorProtos.FileDescriptorProto
import com.google.protobuf.Descriptors.FileDescriptor
import com.google.protobuf.NullValue
import com.google.protobuf.Struct
import com.google.protobuf.UnknownFieldSet
import com.google.protobuf.Value
import dev.cel.common.values.CelByteString
import org.junit.jupiter.api.Test
import protokt.v1.google.protobuf.RuntimeContext

class ValueContractTest {
    @Test
    fun `repeated unsigned values preserve their bits`() {
        val protobuf = JvmObjectValue(uintsField, listOf(0, -1), RuntimeContext.EMPTY)
        val protokt = ProtoktObjectValue(uintsField, listOf(0u, UInt.MAX_VALUE), RuntimeContext.EMPTY)
        val expected = listOf(UnsignedLong.ZERO, UnsignedLong.valueOf(0xFFFFFFFFL))
        assertThat(protobuf.jvmValue(List::class.java)).isEqualTo(expected)
        assertThat(protokt.jvmValue(List::class.java)).isEqualTo(expected)
        assertThat(protobuf.celValue()).isEqualTo(expected)
        assertThat(protokt.celValue()).isEqualTo(expected)
    }

    @Test
    fun `protobuf map entries expose map values`() {
        val item = Value.newBuilder().setStringValue("value").build()
        val struct = Struct.newBuilder().putFields("key", item).build()
        val field = Struct.getDescriptor().findFieldByName("fields")
        val value = JvmObjectValue(field, struct.getField(field), RuntimeContext.EMPTY)
        assertThat(value.jvmValue(Map::class.java)).isEqualTo(mapOf("key" to item))
        assertThat(value.celValue()).isEqualTo(mapOf("key" to item))
        assertThat(value.mapValue()).hasSize(1)
        assertThat(value.repeatedValue()).isEmpty()
        assertThat(JvmValidateMessage(struct, Struct.getDescriptor(), RuntimeContext.EMPTY).hasField(field)).isTrue()
        assertThat(JvmValidateMessage(Struct.getDefaultInstance(), Struct.getDescriptor(), RuntimeContext.EMPTY).hasField(field)).isFalse()
    }

    @Test
    fun `bytes and enums expose JVM scalar values`() {
        val bytes = JvmObjectValue(BytesValue.getDescriptor().findFieldByName("value"), ByteString.EMPTY, RuntimeContext.EMPTY)
        val enum = JvmObjectValue(Value.getDescriptor().findFieldByName("null_value"), NullValue.NULL_VALUE.valueDescriptor, RuntimeContext.EMPTY)
        assertThat(bytes.jvmValue(Any::class.java)).isEqualTo(CelByteString.EMPTY)
        assertThat(enum.jvmValue(Number::class.java).toLong()).isEqualTo(0L)
    }

    @Test
    fun `unknown fields make a message nonempty`() {
        val message =
            BytesValue.newBuilder()
                .setUnknownFields(UnknownFieldSet.newBuilder().addField(100, UnknownFieldSet.Field.newBuilder().addVarint(1).build()).build())
                .build()
        assertThat(JvmValidateMessage(message, BytesValue.getDescriptor(), RuntimeContext.EMPTY).isEmpty()).isFalse()
    }
}

private val uintsField =
    FileDescriptor.buildFrom(
        FileDescriptorProto.newBuilder()
            .setName("uints.proto")
            .setSyntax("proto3")
            .addMessageType(
                DescriptorProto.newBuilder().setName("UInts")
                    .addField(
                        FieldDescriptorProto.newBuilder()
                            .setName("values")
                            .setNumber(1)
                            .setLabel(FieldDescriptorProto.Label.LABEL_REPEATED)
                            .setType(FieldDescriptorProto.Type.TYPE_UINT32)
                    )
            )
            .build(),
        emptyArray(),
    ).messageTypes.single().fields.single()
