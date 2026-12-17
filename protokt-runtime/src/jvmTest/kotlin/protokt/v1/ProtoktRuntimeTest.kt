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
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.Collections.synchronizedList
import java.util.concurrent.CountDownLatch

class ProtoktRuntimeTest {
    @BeforeEach
    fun resetBeforeTest() {
        RuntimeConfiguration.resetForTest()
    }

    @AfterEach
    fun resetAfterTest() {
        RuntimeConfiguration.resetForTest()
    }

    @Test
    fun `configuration selects both implementations`() {
        ProtoktRuntime.configure(TestCodec, TestCollectionFactory)

        assertThat(codec).isSameInstanceAs(TestCodec)
        assertThat(collectionFactory).isSameInstanceAs(TestCollectionFactory)
    }

    @Test
    fun `optional runtime modules do not change defaults`() {
        assertThat(codec).isSameInstanceAs(ProtoktCodec)
        assertThat(collectionFactory).isSameInstanceAs(DefaultCollectionFactory)
    }

    @Test
    fun `codec-only configuration retains default collections`() {
        ProtoktRuntime.configure(TestCodec)

        assertThat(codec).isSameInstanceAs(TestCodec)
        assertThat(collectionFactory).isSameInstanceAs(DefaultCollectionFactory)
    }

    @Test
    fun `collection-only configuration retains default codec`() {
        ProtoktRuntime.configure(TestCollectionFactory)

        assertThat(codec).isSameInstanceAs(ProtoktCodec)
        assertThat(collectionFactory).isSameInstanceAs(TestCollectionFactory)
    }

    @Test
    fun `settings can be configured in separate calls`() {
        ProtoktRuntime.configure(TestCodec)
        ProtoktRuntime.configure(TestCollectionFactory)

        assertThat(codec).isSameInstanceAs(TestCodec)
        assertThat(collectionFactory).isSameInstanceAs(TestCollectionFactory)
    }

    @Test
    fun `configuring the same value again does nothing`() {
        ProtoktRuntime.configure(TestCodec)
        ProtoktRuntime.configure(TestCodec)
        TestMessage.serialize()
        ProtoktRuntime.configure(TestCodec)

        assertThat(codec).isSameInstanceAs(TestCodec)
    }

    @Test
    fun `configuring a different value fails`() {
        ProtoktRuntime.configure(TestCodec)

        val failure = assertThrows<IllegalStateException> { ProtoktRuntime.configure(OtherCodec) }

        assertThat(failure).hasMessageThat().isEqualTo("Protokt codec is already configured as TestCodec; cannot configure OtherCodec")
    }

    @Test
    fun `configuring a different codec after serialization fails`() {
        TestMessage.serialize()

        val failure = assertThrows<IllegalStateException> { ProtoktRuntime.configure(TestCodec) }

        assertThat(failure).hasMessageThat().isEqualTo("Protokt codec ProtoktCodec is already in use; cannot configure TestCodec")
    }

    @Test
    fun `configuring a different codec after deserialization fails`() {
        TestDeserializer.deserialize(byteArrayOf())

        assertThrows<IllegalStateException> { ProtoktRuntime.configure(TestCodec) }
    }

    @Test
    fun `using the codec does not lock the collection factory`() {
        TestMessage.serialize()

        ProtoktRuntime.configure(TestCollectionFactory)

        assertThat(collectionFactory).isSameInstanceAs(TestCollectionFactory)
    }

    @Test
    fun `configuring a different collection factory after collection construction fails`() {
        Collections.listBuilder<Int>()

        val failure = assertThrows<IllegalStateException> { ProtoktRuntime.configure(TestCollectionFactory) }

        assertThat(failure).hasMessageThat()
            .isEqualTo("Protokt collection factory DefaultCollectionFactory is already in use; cannot configure TestCollectionFactory")
    }

    @Test
    fun `a rejected combined configuration changes neither setting`() {
        Collections.listBuilder<Int>()

        assertThrows<IllegalStateException> { ProtoktRuntime.configure(TestCodec, TestCollectionFactory) }

        assertThat(codec).isSameInstanceAs(ProtoktCodec)
    }

    @Test
    fun `concurrent configuration selects exactly one codec`() {
        val start = CountDownLatch(1)
        val winners = synchronizedList(mutableListOf<Codec>())
        val threads =
            List(16) { index ->
                val requested = if (index % 2 == 0) TestCodec else OtherCodec
                Thread {
                    start.await()
                    if (runCatching { ProtoktRuntime.configure(requested) }.isSuccess) {
                        winners += requested
                    }
                }.apply { start() }
            }

        start.countDown()
        threads.forEach { it.join() }

        assertThat(winners).isNotEmpty()
        assertThat(winners.toSet()).containsExactly(codec)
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

private object TestDeserializer : AbstractDeserializer<TestMessage>() {
    override fun deserialize(reader: Reader) =
        TestMessage
}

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
