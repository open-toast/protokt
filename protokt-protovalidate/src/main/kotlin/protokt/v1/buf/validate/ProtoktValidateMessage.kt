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
import com.google.protobuf.Descriptors.Descriptor
import com.google.protobuf.Descriptors.EnumValueDescriptor
import com.google.protobuf.Descriptors.FieldDescriptor
import com.google.protobuf.Descriptors.FieldDescriptor.Type
import com.google.protobuf.UnsafeByteOperations
import protokt.v1.Beta
import protokt.v1.Bytes
import protokt.v1.Enum
import protokt.v1.Message
import protokt.v1.google.protobuf.RuntimeContext
import protokt.v1.google.protobuf.fieldOptions
import protokt.v1.google.protobuf.getField
import protokt.v1.google.protobuf.hasField
import protokt.v1.google.protobuf.wrap

internal class ProtoktValidateMessage(
    private val message: Message,
    private val descriptor: Descriptor,
    private val context: RuntimeContext
) : ValidateMessage {
    override fun getDescriptorForType() =
        descriptor

    override fun hasField(field: FieldDescriptor): Boolean {
        val value = message.getField(field)
        return when {
            field.isMapField -> (value as Map<*, *>).isNotEmpty()
            field.isRepeated -> (value as List<*>).isNotEmpty()
            !field.hasPresence() && value is Enum -> value.value != (field.defaultValue as EnumValueDescriptor).number
            else -> message.hasField(field)
        }
    }

    override fun isEmpty() =
        message.unknownFields.isEmpty() && super<ValidateMessage>.isEmpty()

    override fun getField(field: FieldDescriptor): Any? {
        val value = message.getField(field) ?: return null
        return when {
            field.isMapField -> {
                val keyField = field.messageType.findFieldByNumber(1)
                val valueField = field.messageType.findFieldByNumber(2)
                (value as Map<*, *>).entries.associate { (k, v) -> plainValue(keyField, k!!) to plainValue(valueField, v!!) }
            }

            field.isRepeated -> (value as List<*>).map { plainValue(field, it!!) }

            else -> plainValue(field, value)
        }
    }

    private fun plainValue(field: FieldDescriptor, value: Any): Any =
        when (val unwrapped = unwrap(field, value)) {
            is Message -> ProtoktValidateMessage(unwrapped, field.messageType, context)
            is Enum -> unwrapped.value
            is UInt -> unwrapped.toInt()
            is ULong -> unwrapped.toLong()
            is Bytes -> UnsafeByteOperations.unsafeWrap(unwrapped.asReadOnlyBuffer())
            else -> unwrapped
        }

    private fun unwrap(field: FieldDescriptor, value: Any): Any {
        if (field.type != Type.MESSAGE || value is Message) {
            return value
        }
        val wrap = wrap(field, fieldOptions(field)) ?: return value
        return context.unwrap(value, field, wrap)
    }
}
