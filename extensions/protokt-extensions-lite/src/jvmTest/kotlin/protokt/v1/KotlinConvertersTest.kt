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
import org.junit.jupiter.api.assertThrows
import protokt.v1.google.protobuf.BytesValue
import protokt.v1.google.protobuf.Timestamp
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.uuid.Uuid
import protokt.v1.google.protobuf.Duration as ProtobufDuration

class KotlinConvertersTest {
    @Test
    fun `uuid round trips through bytes in the same layout as java util UUID`() {
        val uuid = Uuid.parse("123e4567-e89b-12d3-a456-426614174000")
        val bytes = KotlinUuidBytesConverter.unwrap(uuid)

        assertThat(KotlinUuidBytesConverter.wrap(bytes)).isEqualTo(uuid)
        assertThat(bytes).isEqualTo(UuidBytesConverter.unwrap(java.util.UUID.fromString(uuid.toString())))
    }

    @Test
    fun `uuid rejects bytes of the wrong size`() {
        assertThrows<IllegalArgumentException> {
            KotlinUuidBytesConverter.wrap(Bytes.from(byteArrayOf(1, 2, 3)))
        }
    }

    @Test
    fun `uuid round trips through a bytes wrapper`() {
        val uuid = Uuid.parse("123e4567-e89b-12d3-a456-426614174000")

        assertThat(KotlinUuidBytesValueConverter.wrap(KotlinUuidBytesValueConverter.unwrap(uuid))).isEqualTo(uuid)
        assertThat(KotlinUuidBytesValueConverter.unwrap(uuid)).isEqualTo(BytesValue { value = KotlinUuidBytesConverter.unwrap(uuid) })
    }

    @Test
    fun `instant round trips through a timestamp`() {
        val instant = Instant.fromEpochSeconds(1_700_000_000, 123_456_789)
        val timestamp = KotlinInstantConverter.unwrap(instant)

        assertThat(timestamp).isEqualTo(
            Timestamp {
                seconds = 1_700_000_000
                nanos = 123_456_789
            }
        )
        assertThat(KotlinInstantConverter.wrap(timestamp)).isEqualTo(instant)
    }

    @Test
    fun `instant before the epoch keeps nonnegative nanos`() {
        val timestamp = KotlinInstantConverter.unwrap(Instant.fromEpochSeconds(-1, 999_999_999))

        assertThat(timestamp.seconds).isEqualTo(-1)
        assertThat(timestamp.nanos).isEqualTo(999_999_999)
    }

    @Test
    fun `duration round trips`() {
        val duration = 90.seconds + 500.milliseconds
        val protobuf = KotlinDurationConverter.unwrap(duration)

        assertThat(protobuf).isEqualTo(
            ProtobufDuration {
                seconds = 90
                nanos = 500_000_000
            }
        )
        assertThat(KotlinDurationConverter.wrap(protobuf)).isEqualTo(duration)
    }

    @Test
    fun `negative fractional duration keeps seconds and nanos the same sign`() {
        val protobuf = KotlinDurationConverter.unwrap((-500).milliseconds)

        assertThat(protobuf.seconds).isEqualTo(0)
        assertThat(protobuf.nanos).isEqualTo(-500_000_000)
        assertThat(KotlinDurationConverter.wrap(protobuf)).isEqualTo((-500).milliseconds)
    }

    @Test
    fun `a wire value that cannot be reproduced is rejected`() {
        val unknown = UnknownFieldSet.Builder().apply { add(UnknownField.varint(100u, 1)) }.build()

        assertThrows<IllegalArgumentException> { KotlinInstantConverter.wrap(Timestamp { nanos = -1 }) }
        assertThrows<IllegalArgumentException> { KotlinInstantConverter.wrap(Timestamp { seconds = Long.MAX_VALUE }) }
        assertThrows<IllegalArgumentException> { KotlinInstantConverter.wrap(Timestamp { unknownFields = unknown }) }
        assertThrows<IllegalArgumentException> {
            KotlinDurationConverter.wrap(
                ProtobufDuration {
                    seconds = -1
                    nanos = 500_000_000
                }
            )
        }
        assertThrows<IllegalArgumentException> {
            KotlinDurationConverter.wrap(
                ProtobufDuration {
                    seconds = Long.MAX_VALUE / 2
                    nanos = 1
                }
            )
        }
        assertThrows<IllegalArgumentException> { KotlinDurationConverter.wrap(ProtobufDuration { unknownFields = unknown }) }
        assertThrows<IllegalArgumentException> {
            KotlinUuidBytesValueConverter.wrap(
                BytesValue {
                    value = KotlinUuidBytesConverter.unwrap(Uuid.parse("123e4567-e89b-12d3-a456-426614174000"))
                    unknownFields = unknown
                }
            )
        }
    }

    @Test
    fun `negative fractional durations round trip from the wire`() {
        val wire =
            ProtobufDuration {
                seconds = -1
                nanos = -500_000_000
            }

        assertThat(KotlinDurationConverter.unwrap(KotlinDurationConverter.wrap(wire))).isEqualTo(wire)
    }
}
