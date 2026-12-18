/*
 * Copyright (c) 2023 Toast, Inc.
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
import protokt.v1.google.protobuf.StringValue
import protokt.v1.google.protobuf.Timestamp
import java.net.InetAddress
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import protokt.v1.InetSocketAddress as ProtobufInetSocketAddress
import protokt.v1.google.protobuf.Duration as ProtobufDuration

private val unknown = UnknownFieldSet.Builder().apply { add(UnknownField.varint(100u, 1)) }.build()

private val uuidBytes = UuidBytesConverter.unwrap(UUID.fromString("00112233-4455-6677-8899-aabbccddeeff"))

private val ipv4Mapped = Bytes.from(ByteArray(10) + byteArrayOf(-1, -1, 10, 0, 0, 1))

class ConverterRoundTripTest {
    @Test
    fun `timestamps round trip`() {
        listOf(timestamp(0, 0), timestamp(1, 999_999_999), timestamp(-1, 1), timestamp(-62135596800, 0))
            .forEach { assertThat(InstantConverter.unwrap(InstantConverter.wrap(it))).isEqualTo(it) }
    }

    @Test
    fun `a timestamp with nanos out of range is rejected`() {
        assertThrows<IllegalArgumentException> { InstantConverter.wrap(timestamp(0, -1)) }
        assertThrows<IllegalArgumentException> { InstantConverter.wrap(timestamp(0, 1_000_000_000)) }
    }

    @Test
    fun `durations round trip`() {
        listOf(duration(0, 0), duration(1, 500_000_000), duration(0, -500_000_000), duration(-1, -500_000_000), duration(-2, 0), duration(0, 1))
            .forEach { assertThat(DurationConverter.unwrap(DurationConverter.wrap(it))).isEqualTo(it) }
        listOf(Duration.ofMillis(-500), Duration.ofMillis(-1500), Duration.ofNanos(-1), Duration.ofSeconds(Long.MIN_VALUE, 1), Duration.ZERO)
            .forEach { assertThat(DurationConverter.wrap(DurationConverter.unwrap(it))).isEqualTo(it) }
    }

    @Test
    fun `a negative fractional duration has same-signed seconds and nanos`() {
        assertThat(DurationConverter.unwrap(Duration.ofMillis(-500))).isEqualTo(duration(0, -500_000_000))
        assertThat(DurationConverter.unwrap(Duration.ofMillis(-1500))).isEqualTo(duration(-1, -500_000_000))
    }

    @Test
    fun `a duration that is not normalized is rejected`() {
        assertThrows<IllegalArgumentException> { DurationConverter.wrap(duration(0, 1_000_000_000)) }
        assertThrows<IllegalArgumentException> { DurationConverter.wrap(duration(0, -1_000_000_000)) }
        assertThrows<IllegalArgumentException> { DurationConverter.wrap(duration(-1, 500_000_000)) }
        assertThrows<IllegalArgumentException> { DurationConverter.wrap(duration(1, -500_000_000)) }
    }

    @Test
    fun `an IPv4-mapped IPv6 address is rejected`() {
        assertThrows<IllegalArgumentException> { InetAddressBytesConverter.wrap(ipv4Mapped) }
        assertThrows<IllegalArgumentException> { InetAddressBytesValueConverter.wrap(BytesValue { value = ipv4Mapped }) }
        assertThrows<IllegalArgumentException> {
            InetSocketAddressConverter.wrap(
                ProtobufInetSocketAddress {
                    address = ipv4Mapped
                    port = 80
                }
            )
        }
    }

    @Test
    fun `addresses round trip`() {
        listOf(Bytes.from(byteArrayOf(10, 0, 0, 1)), Bytes.from(ByteArray(15) + byteArrayOf(1)))
            .forEach { assertThat(InetAddressBytesConverter.unwrap(InetAddressBytesConverter.wrap(it))).isEqualTo(it) }
    }

    @Test
    fun `local date strings round trip or are rejected`() {
        listOf("2020-01-01", "0000-12-31", "-0001-01-01", "+10000-01-01", "+2020-01-01", "2020-1-1", "20200101", "")
            .forEach {
                val wrapped = runCatching { LocalDateStringConverter.wrap(it) }.getOrNull()
                if (wrapped != null) {
                    assertThat(LocalDateStringConverter.unwrap(wrapped)).isEqualTo(it)
                }
            }
        assertThat(LocalDateStringConverter.wrap("2020-01-01")).isEqualTo(LocalDate.of(2020, 1, 1))
    }

    @Test
    fun `a message with unknown fields is rejected`() {
        assertThrows<IllegalArgumentException> { InstantConverter.wrap(Timestamp { unknownFields = unknown }) }
        assertThrows<IllegalArgumentException> { DurationConverter.wrap(ProtobufDuration { unknownFields = unknown }) }
        assertThrows<IllegalArgumentException> {
            InetSocketAddressConverter.wrap(
                ProtobufInetSocketAddress {
                    address = Bytes.from(byteArrayOf(10, 0, 0, 1))
                    unknownFields = unknown
                }
            )
        }
        assertThrows<IllegalArgumentException> {
            InetAddressBytesValueConverter.wrap(
                BytesValue {
                    value = Bytes.from(byteArrayOf(10, 0, 0, 1))
                    unknownFields = unknown
                }
            )
        }
        assertThrows<IllegalArgumentException> {
            UuidBytesValueConverter.wrap(
                BytesValue {
                    value = uuidBytes
                    unknownFields = unknown
                }
            )
        }
        assertThrows<IllegalArgumentException> {
            LocalDateStringValueConverter.wrap(
                StringValue {
                    value = "2020-01-01"
                    unknownFields = unknown
                }
            )
        }
    }

    @Test
    fun `messages without unknown fields still convert`() {
        assertThat(InstantConverter.wrap(timestamp(1, 2))).isEqualTo(Instant.ofEpochSecond(1, 2))
        assertThat(UuidBytesValueConverter.wrap(BytesValue { value = uuidBytes })).isEqualTo(UuidBytesConverter.wrap(uuidBytes))
        assertThat(InetAddressBytesValueConverter.wrap(BytesValue { value = Bytes.from(byteArrayOf(10, 0, 0, 1)) }))
            .isEqualTo(InetAddress.getByAddress(byteArrayOf(10, 0, 0, 1)))
    }
}

private fun timestamp(seconds: Long, nanos: Int) =
    Timestamp {
        this.seconds = seconds
        this.nanos = nanos
    }

private fun duration(seconds: Long, nanos: Int) =
    ProtobufDuration {
        this.seconds = seconds
        this.nanos = nanos
    }
