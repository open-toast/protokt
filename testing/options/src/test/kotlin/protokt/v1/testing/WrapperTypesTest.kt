/*
 * Copyright (c) 2019 Toast, Inc.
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
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import protokt.v1.Bytes
import protokt.v1.testing.OneofWrappers.WrappedOneof
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class WrapperTypesTest {
    private val model =
        Wrappers {
            id = Id("asdf")
            ipAddress = InetAddress.getByAddress(byteArrayOf(0, 0, 0, 1))
            uuid = UUID.randomUUID()
            cachingId = CachingId(Bytes.from("asdf".toByteArray()))
            socketAddress = InetSocketAddress(InetAddress.getLocalHost(), 8080)
            instant = Instant.now()
            duration = Duration.ofSeconds(5)
            localDate = LocalDate.of(1950, 10, 4)
            nullableUuid = UUID.randomUUID()
            nullableLocalDate = LocalDate.of(1950, 10, 4)
            googleDate = LocalDate.of(1950, 10, 4)
            optionalUuid = UUID.randomUUID()
            optionalIpAddress = InetAddress.getByAddress(byteArrayOf(0, 0, 0, 1))
            optionalLocalDate = LocalDate.of(1950, 10, 4)
            nonNullUuid = UUID.randomUUID()
            nonNullIpAddress = InetAddress.getByAddress(byteArrayOf(0, 0, 0, 1))
            nonNullLocalDate = LocalDate.of(1950, 10, 4)
        }

    @Test
    fun `uuid property is not nullable`() {
        assertThat(Wrappers::class.propertyIsMarkedNullable("uuid")).isFalse()
    }

    @Test
    fun `ipAddress property is not nullable`() {
        assertThat(Wrappers::class.propertyIsMarkedNullable("ipAddress")).isFalse()
    }

    @Test
    fun `localDate property is not nullable`() {
        assertThat(Wrappers::class.propertyIsMarkedNullable("localDate")).isFalse()
    }

    @Test
    fun `nonnull uuid property is not nullable`() {
        assertThat(Wrappers::class.propertyIsMarkedNullable("nonNullUuid")).isFalse()
    }

    @Test
    fun `nonnull ipAddress property is not nullable`() {
        assertThat(Wrappers::class.propertyIsMarkedNullable("nonNullIpAddress")).isFalse()
    }

    @Test
    fun `nonnull localDate property is not nullable`() {
        assertThat(Wrappers::class.propertyIsMarkedNullable("nonNullLocalDate")).isFalse()
    }

    @Test
    fun `round trip should preserve model`() {
        assertThat(Wrappers.deserialize(model.serialize())).isEqualTo(model)
    }

    @Test
    fun `round trip should preserve generic wrapper`() {
        val deserialized = Wrappers.deserialize(model.serialize())

        assertThat(deserialized.id).isEqualTo(model.id)
    }

    @Test
    fun `round trip should preserve ip address`() {
        val deserialized = Wrappers.deserialize(model.serialize())

        assertThat(deserialized.ipAddress).isEqualTo(model.ipAddress)
    }

    @Test
    fun `round trip should preserve uuid`() {
        val deserialized = Wrappers.deserialize(model.serialize())

        assertThat(deserialized.uuid).isEqualTo(model.uuid)
    }

    @Test
    fun `round trip should preserve socket address`() {
        val deserialized = Wrappers.deserialize(model.serialize())

        assertThat(deserialized.socketAddress).isEqualTo(model.socketAddress)
    }

    @Test
    fun `round trip should preserve instant`() {
        val deserialized = Wrappers.deserialize(model.serialize())

        assertThat(deserialized.instant as Any?).isEqualTo(model.instant)
    }

    @Test
    fun `round trip should preserve duration`() {
        val deserialized = Wrappers.deserialize(model.serialize())

        assertThat(deserialized.duration as Any?).isEqualTo(model.duration)
    }

    @Test
    fun `round trip should preserve localdate`() {
        val deserialized = Wrappers.deserialize(model.serialize())

        assertThat(deserialized.localDate).isEqualTo(model.localDate)
    }

    @Test
    fun `round trip should preserve nullable uuid`() {
        val deserialized = Wrappers.deserialize(model.serialize())

        assertThat(deserialized.nullableUuid as Any?).isEqualTo(model.nullableUuid)
    }

    @Test
    fun `round trip should preserve nullable uuid when null`() {
        val deserialized =
            Wrappers.deserialize(model.copy { nullableUuid = null }.serialize())

        assertThat(deserialized.nullableUuid as Any?).isNull()
    }

    @Test
    fun `round trip should preserve nullable localdate`() {
        val deserialized = Wrappers.deserialize(model.serialize())

        assertThat(deserialized.nullableLocalDate as Any?).isEqualTo(model.nullableLocalDate)
    }

    @Test
    fun `round trip should preserve nullable localdate when null`() {
        val deserialized =
            Wrappers.deserialize(model.copy { nullableLocalDate = null }.serialize())

        assertThat(deserialized.nullableLocalDate as Any?).isNull()
    }

    @Test
    fun `round trip should preserve google localdate`() {
        val deserialized = Wrappers.deserialize(model.serialize())

        assertThat(deserialized.googleDate as Any?).isEqualTo(model.googleDate)
    }

    @Test
    fun `round trip should preserve optional uuid`() {
        val deserialized = Wrappers.deserialize(model.serialize())

        assertThat(deserialized.optionalUuid as Any?).isEqualTo(model.optionalUuid)
    }

    @Test
    fun `round trip should preserve optional uuid when null`() {
        val deserialized =
            Wrappers.deserialize(model.copy { optionalUuid = null }.serialize())

        assertThat(deserialized.optionalUuid as Any?).isNull()
    }

    @Test
    fun `round trip should preserve optional localdate`() {
        val deserialized = Wrappers.deserialize(model.serialize())

        assertThat(deserialized.optionalLocalDate as Any?).isEqualTo(model.optionalLocalDate)
    }

    @Test
    fun `round trip should preserve optional localdate when null`() {
        val deserialized =
            Wrappers.deserialize(model.copy { optionalLocalDate = null }.serialize())

        assertThat(deserialized.optionalLocalDate as Any?).isNull()
    }

    @Test
    fun `round trip should preserve optional ipaddress`() {
        val deserialized = Wrappers.deserialize(model.serialize())

        assertThat(deserialized.optionalIpAddress).isEqualTo(model.optionalIpAddress)
    }

    @Test
    fun `round trip should preserve optional ipaddress when null`() {
        val deserialized =
            Wrappers.deserialize(model.copy { optionalIpAddress = null }.serialize())

        assertThat(deserialized.optionalIpAddress).isNull()
    }

    @Test
    fun `a wrapped oneof value converts on access and reserializes unchanged`() {
        val oneByteUuid = byteArrayOf(0x12, 0x01, 0x00)

        val deserialized = assertDoesNotThrow<OneofWrappers> { OneofWrappers.deserialize(oneByteUuid) }

        assertThat(deserialized.serializedSize()).isEqualTo(oneByteUuid.size)
        assertThat(deserialized.serialize()).isEqualTo(oneByteUuid)
        assertThrows<IllegalArgumentException> { (deserialized.wrappedOneof as WrappedOneof.UuidOneof).uuidOneof }
    }

    @Test
    fun `a wrapped oneof alternative behaves like a data class`() {
        val other = UUID.randomUUID()
        val alternative = WrappedOneof.UuidOneof(model.uuid)
        val (component) = alternative

        assertThat(component).isEqualTo(model.uuid)
        assertThat(alternative).isEqualTo(WrappedOneof.UuidOneof(model.uuid))
        assertThat(alternative.hashCode()).isEqualTo(WrappedOneof.UuidOneof(model.uuid).hashCode())
        assertThat(alternative).isNotEqualTo(WrappedOneof.UuidOneof(other))
        assertThat(alternative.copy()).isEqualTo(alternative)
        assertThat(alternative.copy(uuidOneof = other)).isEqualTo(WrappedOneof.UuidOneof(other))
        assertThat(alternative.toString()).isEqualTo("UuidOneof(uuidOneof=${model.uuid})")
    }

    @Test
    fun `round trip should preserve id oneof`() {
        val deserialized = OneofWrappers.deserialize(
            OneofWrappers {
                wrappedOneof = WrappedOneof.IdOneof(model.id)
            }.serialize()
        )

        assertThat(
            (deserialized.wrappedOneof as WrappedOneof.IdOneof).idOneof
        ).isEqualTo(model.id)
    }

    @Test
    fun `round trip should preserve uuid oneof`() {
        val deserialized = OneofWrappers.deserialize(
            OneofWrappers {
                wrappedOneof = WrappedOneof.UuidOneof(model.uuid)
            }.serialize()
        )

        assertThat(
            (deserialized.wrappedOneof as WrappedOneof.UuidOneof).uuidOneof
        ).isEqualTo(model.uuid)
    }

    @Test
    fun `round trip should preserve ip address oneof`() {
        val deserialized = OneofWrappers.deserialize(
            OneofWrappers {
                wrappedOneof = WrappedOneof.IpAddressOneof(model.ipAddress)
            }.serialize()
        )

        assertThat(
            (deserialized.wrappedOneof as WrappedOneof.IpAddressOneof).ipAddressOneof
        ).isEqualTo(model.ipAddress)
    }

    @Test
    fun `round trip should preserve caching id oneof`() {
        val deserialized = OneofWrappers.deserialize(
            OneofWrappers {
                wrappedOneof = WrappedOneof.CachingIdOneof(model.cachingId)
            }.serialize()
        )

        assertThat(
            (deserialized.wrappedOneof as WrappedOneof.CachingIdOneof).cachingIdOneof
        ).isEqualTo(model.cachingId)
    }

    @Test
    fun `round trip should preserve socket address oneof`() {
        val deserialized = OneofWrappers.deserialize(
            OneofWrappers {
                wrappedOneof = WrappedOneof.SocketAddressOneof(model.requireSocketAddress)
            }.serialize()
        )

        assertThat(
            (deserialized.wrappedOneof as WrappedOneof.SocketAddressOneof).socketAddressOneof
        ).isEqualTo(model.socketAddress)
    }

    @Test
    fun `round trip should preserve instant oneof`() {
        val deserialized = OneofWrappers.deserialize(
            OneofWrappers {
                wrappedOneof = WrappedOneof.InstantOneof(model.requireInstant)
            }.serialize()
        )

        assertThat(
            (deserialized.wrappedOneof as WrappedOneof.InstantOneof).instantOneof
        ).isEqualTo(model.instant)
    }

    @Test
    fun `round trip should preserve duration oneof`() {
        val deserialized = OneofWrappers.deserialize(
            OneofWrappers {
                wrappedOneof = WrappedOneof.DurationOneof(model.requireDuration)
            }.serialize()
        )

        assertThat(
            (deserialized.wrappedOneof as WrappedOneof.DurationOneof).durationOneof
        ).isEqualTo(model.duration)
    }

    @Test
    fun `round trip should preserve localdate oneof`() {
        val deserialized = OneofWrappers.deserialize(
            OneofWrappers {
                wrappedOneof = WrappedOneof.LocalDateOneof(model.localDate)
            }.serialize()
        )

        assertThat(
            (deserialized.wrappedOneof as WrappedOneof.LocalDateOneof).localDateOneof
        ).isEqualTo(model.localDate)
    }

    @Test
    fun `round trip should preserve google localdate oneof`() {
        val deserialized = OneofWrappers.deserialize(
            OneofWrappers {
                wrappedOneof = WrappedOneof.GoogleDateOneof(model.requireGoogleDate)
            }.serialize()
        )

        assertThat(
            (deserialized.wrappedOneof as WrappedOneof.GoogleDateOneof).googleDateOneof
        ).isEqualTo(model.googleDate)
    }

    @Test
    fun `wrapped message should not throw when constructed with null`() {
        val model =
            assertDoesNotThrow {
                model.copy { instant = null }
            }

        assertThat(model.instant as Any?).isNull()

        val thrown =
            assertThrows<IllegalArgumentException> {
                model.requireInstant
            }

        assertThat(thrown)
            .hasMessageThat()
            .isEqualTo("instant is assumed non-null with (protokt.v1.property).generate_non_null_accessor but was null")
    }

    @Test
    fun `round trip preserves repeated wrapped types`() {
        val list = listOf(UUID.randomUUID())

        val obj =
            RepeatedWrappers {
                uuids = list
                uuidsWrapped = list
            }

        assertThat(obj.uuids).isEqualTo(list)
        assertThat(obj.uuidsWrapped).isEqualTo(list)

        assertThat(RepeatedWrappers.deserialize(obj.serialize()))
            .isEqualTo(obj)
    }

    @Test
    fun `round trip preserves map wrapped types`() {
        val map = mapOf(StringBox("some-string") to UUID.randomUUID())

        val obj =
            MapWrappers {
                mapStringUuid = map
            }

        assertThat(obj.mapStringUuid).isEqualTo(map)

        assertThat(MapWrappers.deserialize(obj.serialize()))
            .isEqualTo(obj)
    }

    @Test
    fun `repeated values can move between fields with different wire types`() {
        val values = listOf(UUID.fromString("00112233-4455-6677-8899-aabbccddeeff"))
        val source = RepeatedWrappers { uuids = values }
        val target = RepeatedWrappers { uuidsWrapped = source.uuids }

        assertThat(RepeatedWrappers.deserialize(target.serialize()).uuidsWrapped).isEqualTo(values)
    }

    @Test
    fun `map values can move between fields with different wire types`() {
        val values = mapOf(StringBox("key") to UUID.fromString("00112233-4455-6677-8899-aabbccddeeff"))
        val source = MapWrappers { mapStringUuid = values }
        val target = MapWrappers { mapStringUuidWrapped = source.mapStringUuid }

        assertThat(MapWrappers.deserialize(target.serialize()).mapStringUuidWrapped).isEqualTo(values)
    }

    @Test
    fun `maps with different wire types can be combined in a builder`() {
        val value = UUID.fromString("00112233-4455-6677-8899-aabbccddeeff")
        val source = MapWrappers { mapStringUuid = mapOf(StringBox("source") to value) }
        val target = MapWrappers {
            mapStringUuidWrapped = mapOf(StringBox("target") to value)
            mapStringUuidWrapped += source.mapStringUuid
        }

        assertThat(MapWrappers.deserialize(target.serialize()).mapStringUuidWrapped)
            .isEqualTo(mapOf(StringBox("target") to value, StringBox("source") to value))
    }

    @Test
    fun `decoded wrapped values can move to fields with scalar wire types`() {
        val value = UUID.fromString("00112233-4455-6677-8899-aabbccddeeff")
        val sourceList = RepeatedWrappers.deserialize(RepeatedWrappers { uuidsWrapped = listOf(value) }.serialize())
        val targetList = RepeatedWrappers { uuids = sourceList.uuidsWrapped }
        val values = mapOf(StringBox("key") to value)
        val sourceMap = MapWrappers.deserialize(MapWrappers { mapStringUuidWrapped = values }.serialize())
        val targetMap = MapWrappers { mapStringUuid = sourceMap.mapStringUuidWrapped }

        assertThat(RepeatedWrappers.deserialize(targetList.serialize()).uuids).isEqualTo(listOf(value))
        assertThat(MapWrappers.deserialize(targetMap.serialize()).mapStringUuid).isEqualTo(values)
    }

    @Test
    fun `collections with the same converters are shared between messages`() {
        val value = UUID.fromString("00112233-4455-6677-8899-aabbccddeeff")
        val sourceList = RepeatedWrappers { uuids = listOf(value) }
        val targetList = RepeatedWrappers { uuids = sourceList.uuids }
        val sourceMap = MapWrappers { mapStringUuid = mapOf(StringBox("key") to value) }
        val targetMap = MapWrappers { mapStringUuid = sourceMap.mapStringUuid }

        assertThat(targetList.uuids).isSameInstanceAs(sourceList.uuids)
        assertThat(targetMap.mapStringUuid).isSameInstanceAs(sourceMap.mapStringUuid)
    }
}
