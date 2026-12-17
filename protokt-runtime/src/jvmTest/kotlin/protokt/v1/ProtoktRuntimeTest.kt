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
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

class ProtoktRuntimeTest {
    @BeforeEach
    fun resetBeforeTest() {
        ProtoktRuntime.configure(ProtoktCodec, DefaultCollectionFactory)
    }

    @AfterEach
    fun resetAfterTest() {
        ProtoktRuntime.configure(ProtoktCodec, DefaultCollectionFactory)
    }

    @Test
    fun `optional runtime modules do not change defaults`() {
        assertThat(codec).isSameInstanceAs(ProtoktCodec)
        assertThat(collectionFactory).isSameInstanceAs(DefaultCollectionFactory)
    }

    @Test
    fun `configuration selects both implementations`() {
        ProtoktRuntime.configure(TestCodec, TestCollectionFactory)

        assertThat(codec).isSameInstanceAs(TestCodec)
        assertThat(collectionFactory).isSameInstanceAs(TestCollectionFactory)
    }

    @Test
    fun `codec-only configuration leaves collections unchanged`() {
        ProtoktRuntime.configure(TestCollectionFactory)
        ProtoktRuntime.configure(TestCodec)

        assertThat(codec).isSameInstanceAs(TestCodec)
        assertThat(collectionFactory).isSameInstanceAs(TestCollectionFactory)
    }

    @Test
    fun `collection-only configuration leaves the codec unchanged`() {
        ProtoktRuntime.configure(TestCodec)
        ProtoktRuntime.configure(TestCollectionFactory)

        assertThat(codec).isSameInstanceAs(TestCodec)
        assertThat(collectionFactory).isSameInstanceAs(TestCollectionFactory)
    }

    @Test
    fun `a later configuration replaces an earlier one`() {
        ProtoktRuntime.configure(TestCodec)
        ProtoktRuntime.configure(OtherCodec)

        assertThat(codec).isSameInstanceAs(OtherCodec)
    }

    @Test
    fun `configuration after use applies to later operations`() {
        TestMessage.serialize()
        Collections.listBuilder<Int>()

        ProtoktRuntime.configure(TestCodec, TestCollectionFactory)

        assertThat(codec).isSameInstanceAs(TestCodec)
        assertThat(collectionFactory).isSameInstanceAs(TestCollectionFactory)
    }

    @Test
    fun `stream and buffer APIs work with the default codec`() {
        val bytes = byteArrayOf(8, 1)
        val message = UnknownOnlyDeserializer.deserialize(bytes)
        val out = ByteArrayOutputStream()
        val buffer = ByteBuffer.wrap(bytes)

        message.serialize(out)

        assertThat(out.toByteArray()).isEqualTo(bytes)
        assertThat(UnknownOnlyDeserializer.deserialize(ByteArrayInputStream(bytes)).serialize()).isEqualTo(bytes)
        assertThat(UnknownOnlyDeserializer.deserialize(buffer).serialize()).isEqualTo(bytes)
        assertThat(buffer.remaining()).isEqualTo(bytes.size)
    }
}

private object TestCodec : Codec by ProtoktCodec

private object OtherCodec : Codec by ProtoktCodec

private object TestCollectionFactory : CollectionFactory by DefaultCollectionFactory

private object TestMessage : AbstractMessage() {
    override val unknownFields = UnknownFieldSet.empty()

    override fun serializedSize() =
        0

    override fun serialize(writer: Writer) =
        Unit
}

private class UnknownOnly(
    override val unknownFields: UnknownFieldSet
) : AbstractMessage() {
    override fun serializedSize() =
        unknownFields.size()

    override fun serialize(writer: Writer) {
        writer.writeUnknown(unknownFields)
    }
}

private object UnknownOnlyDeserializer : AbstractDeserializer<UnknownOnly>() {
    override fun deserialize(reader: Reader): UnknownOnly {
        val unknownFields = UnknownFieldSet.Builder()
        while (reader.readTag() != 0u) {
            unknownFields.add(reader.readUnknown())
        }
        return UnknownOnly(unknownFields.build())
    }
}
