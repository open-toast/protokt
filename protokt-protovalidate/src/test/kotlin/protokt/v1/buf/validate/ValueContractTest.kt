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

@file:OptIn(Beta::class)

package protokt.v1.buf.validate

import build.buf.protovalidate.ValidateMessage
import com.google.common.truth.Truth.assertThat
import com.google.protobuf.ByteString
import com.google.protobuf.Descriptors.Descriptor
import org.junit.jupiter.api.Test
import protokt.v1.Beta
import protokt.v1.Bytes
import protokt.v1.Message
import protokt.v1.google.protobuf.BytesValue
import protokt.v1.google.protobuf.Empty
import protokt.v1.google.protobuf.RuntimeContext
import protokt.v1.google.protobuf.Struct
import protokt.v1.google.protobuf.Syntax
import protokt.v1.google.protobuf.Type
import protokt.v1.google.protobuf.UInt32Value
import protokt.v1.google.protobuf.UInt64Value
import protokt.v1.google.protobuf.Value

class ValueContractTest {
    @Test
    fun `unsigned values keep their bits in signed types`() {
        val uint32 = adapt(UInt32Value { value = UInt.MAX_VALUE }, com.google.protobuf.UInt32Value.getDescriptor())
        val uint64 = adapt(UInt64Value { value = ULong.MAX_VALUE }, com.google.protobuf.UInt64Value.getDescriptor())
        assertThat(uint32.getField(uint32.descriptorForType.findFieldByName("value"))).isEqualTo(-1)
        assertThat(uint64.getField(uint64.descriptorForType.findFieldByName("value"))).isEqualTo(-1L)
    }

    @Test
    fun `bytes and enums use protobuf-java scalar types`() {
        val bytes = adapt(BytesValue { value = Bytes.from(byteArrayOf(1, 2)) }, com.google.protobuf.BytesValue.getDescriptor())
        val type = adapt(Type { syntax = Syntax.PROTO3 }, com.google.protobuf.Type.getDescriptor())
        assertThat(bytes.getField(bytes.descriptorForType.findFieldByName("value"))).isEqualTo(ByteString.copyFrom(byteArrayOf(1, 2)))
        assertThat(type.getField(type.descriptorForType.findFieldByName("syntax"))).isEqualTo(1)
    }

    @Test
    fun `map values are messages described by the field's entry type`() {
        val field = com.google.protobuf.Struct.getDescriptor().findFieldByName("fields")
        val empty = adapt(Struct {}, com.google.protobuf.Struct.getDescriptor())
        val struct = adapt(Struct { fields = mapOf("key" to Value {}) }, com.google.protobuf.Struct.getDescriptor())
        val value = (struct.getField(field) as Map<*, *>).entries.single()
        assertThat(empty.hasField(field)).isFalse()
        assertThat(struct.hasField(field)).isTrue()
        assertThat(value.key).isEqualTo("key")
        assertThat((value.value as ValidateMessage).descriptorForType).isSameInstanceAs(field.messageType.findFieldByNumber(2).messageType)
    }

    @Test
    fun `unknown fields make a message nonempty`() {
        val message = Empty.deserialize(byteArrayOf(0xA0.toByte(), 0x06, 0x01))
        assertThat(adapt(Empty {}, com.google.protobuf.Empty.getDescriptor()).isEmpty).isTrue()
        assertThat(adapt(message, com.google.protobuf.Empty.getDescriptor()).isEmpty).isFalse()
    }
}

private fun adapt(message: Message, descriptor: Descriptor): ValidateMessage =
    ProtoktValidateMessage(message, descriptor, RuntimeContext(emptyList()))
