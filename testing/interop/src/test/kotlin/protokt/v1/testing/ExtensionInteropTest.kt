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
import com.google.protobuf.ByteString
import com.google.protobuf.DescriptorProtos
import com.google.protobuf.UnknownFieldSet
import com.toasttab.protokt.v1.ProtoktProtos
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import protokt.v1.Extension
import protokt.v1.ExtensionCodecs
import protokt.v1.ProtoktDecodeException
import protokt.v1.RepeatedExtension
import protokt.v1.get
import protokt.v1.google.protobuf.FieldOptions
import protokt.v1.validateExtensions
import com.toasttab.protokt.v1.testing.PackedExtensions as JavaPackedExtensions

class ExtensionInteropTest {
    private val propertyExt =
        Extension<FieldOptions, protokt.v1.FieldOptions>(
            1253u,
            ExtensionCodecs.message(protokt.v1.FieldOptions)
        )

    @Test
    fun `read protokt field options from wire bytes`() {
        val javaFieldOptions =
            DescriptorProtos.FieldOptions.newBuilder()
                .setExtension(
                    ProtoktProtos.property,
                    ProtoktProtos.FieldOptions.newBuilder()
                        .setWrap("java.util.UUID")
                        .build()
                )
                .build()

        val protoktFieldOptions =
            FieldOptions.deserialize(javaFieldOptions.toByteArray())

        val opts = protoktFieldOptions[propertyExt]

        assertThat(opts).isNotNull()
        assertThat(opts!!.wrap).isEqualTo("java.util.UUID")
    }

    @Test
    fun `read protokt field options with non-null accessor`() {
        val javaFieldOptions =
            DescriptorProtos.FieldOptions.newBuilder()
                .setExtension(
                    ProtoktProtos.property,
                    ProtoktProtos.FieldOptions.newBuilder()
                        .setGenerateNonNullAccessor(true)
                        .setDeprecationMessage("old field")
                        .build()
                )
                .build()

        val protoktFieldOptions =
            FieldOptions.deserialize(javaFieldOptions.toByteArray())

        val opts = protoktFieldOptions[propertyExt]!!

        assertThat(opts.generateNonNullAccessor).isTrue()
        assertThat(opts.deprecationMessage).isEqualTo("old field")
    }

    @Test
    fun `missing extension returns null`() {
        val javaFieldOptions =
            DescriptorProtos.FieldOptions.newBuilder()
                .setDeprecated(true)
                .build()

        val protoktFieldOptions =
            FieldOptions.deserialize(javaFieldOptions.toByteArray())

        assertThat(protoktFieldOptions[propertyExt]).isNull()
    }

    @Test
    fun `read descriptor field options from live proto`() {
        val descriptor =
            com.toasttab.protokt.v1.testing.WrappersDynamic.Wrappers.getDescriptor()

        val uuidField = descriptor.findFieldByName("uuid")
        val javaOpts = uuidField.options

        val protoktOpts = FieldOptions.deserialize(javaOpts.toByteArray())
        val opts = protoktOpts[propertyExt]

        assertThat(opts).isNotNull()
        assertThat(opts!!.wrap).isEqualTo("java.util.UUID")
    }

    @Test
    fun `scalar extension round-trip`() {
        val ext = Extension<FieldOptions, Boolean>(99999u, ExtensionCodecs.bool)

        val javaFieldOptions =
            DescriptorProtos.FieldOptions.newBuilder()
                .setDeprecated(true)
                .build()

        val protoktFieldOptions =
            FieldOptions.deserialize(javaFieldOptions.toByteArray())

        assertThat(protoktFieldOptions[ext]).isNull()
    }

    @Test
    fun `repeated extension`() {
        val ext = RepeatedExtension<FieldOptions, String>(99999u, ExtensionCodecs.string)

        val javaFieldOptions =
            DescriptorProtos.FieldOptions.newBuilder().build()

        val protoktFieldOptions =
            FieldOptions.deserialize(javaFieldOptions.toByteArray())

        assertThat(protoktFieldOptions[ext]).isEmpty()
    }

    @Test
    fun `validating a string extension rejects invalid UTF-8 that parsing accepts`() {
        val ext = Extension<FieldOptions, String>(99999u, ExtensionCodecs.string)
        val invalidUtf8 = byteArrayOf(0xA0.toByte(), 0xB0.toByte())
        val unknown =
            UnknownFieldSet.newBuilder()
                .addField(99999, UnknownFieldSet.Field.newBuilder().addLengthDelimited(ByteString.copyFrom(invalidUtf8)).build())
                .build()

        val parsed = FieldOptions.deserialize(unknown.toByteArray())

        assertThrows<ProtoktDecodeException> {
            parsed.validateExtensions(listOf(ext))
        }
    }

    @Test
    fun `validating extensions returns the message when values are well formed`() {
        val string = Extension<FieldOptions, String>(99999u, ExtensionCodecs.string)
        val repeated = RepeatedExtension<FieldOptions, Int>(99998u, ExtensionCodecs.int32)
        val unknown =
            UnknownFieldSet.newBuilder()
                .addField(99999, UnknownFieldSet.Field.newBuilder().addLengthDelimited(ByteString.copyFromUtf8("ok")).build())
                .build()

        val parsed = FieldOptions.deserialize(unknown.toByteArray())

        assertThat(parsed.validateExtensions(listOf(string, repeated))).isSameInstanceAs(parsed)
    }

    @Test
    fun `read packed extensions written by protobuf-java`() {
        val javaMessage =
            JavaPackedExtensions.PackedExtensionContainer.newBuilder()
                .addExtension(JavaPackedExtensions.packedInt32Extension, -1)
                .addExtension(JavaPackedExtensions.packedInt32Extension, 150)
                .addExtension(JavaPackedExtensions.packedEnumExtension, JavaPackedExtensions.PackedExtensionEnum.ONE)
                .addExtension(JavaPackedExtensions.packedEnumExtension, JavaPackedExtensions.PackedExtensionEnum.TWO)
                .build()

        val protoktMessage = PackedExtensionContainer.deserialize(javaMessage.toByteArray())

        assertThat(protoktMessage.packedInt32Extension).containsExactly(-1, 150).inOrder()
        assertThat(protoktMessage.packedEnumExtension).containsExactly(PackedExtensionEnum.ONE, PackedExtensionEnum.TWO).inOrder()
    }

    @Test
    fun `read unpacked extension written by protobuf-java`() {
        val javaMessage =
            JavaPackedExtensions.PackedExtensionContainer.newBuilder()
                .addExtension(JavaPackedExtensions.unpackedFixed32Extension, 1)
                .addExtension(JavaPackedExtensions.unpackedFixed32Extension, -1)
                .build()

        val protoktMessage = PackedExtensionContainer.deserialize(javaMessage.toByteArray())

        assertThat(protoktMessage.unpackedFixed32Extension).containsExactly(1u, UInt.MAX_VALUE).inOrder()
    }
}
