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
import protokt.v1.Bytes
import protokt.v1.LazyConvertingMap
import protokt.v1.OnlyForUseByGeneratedProtoCode

class EnumTest {
    @Test
    fun `aliases with the same wire value refer to the same constant`() {
        assertThat(SomeEnum.VALUE_ALIAS).isSameInstanceAs(SomeEnum.VALUE)
        assertThat(SomeEnum.VALUE_ALIAS.name).isEqualTo("VALUE")
        assertThat(SomeEnum.deserialize(0)).isSameInstanceAs(SomeEnum.VALUE_ALIAS)
    }

    @Test
    fun `known values expose their kind and wire value`() {
        assertThat(SomeEnum.VALUE.kind).isEqualTo(SomeEnum.Kind.VALUE)
        assertThat(SomeEnum.VALUE_ALIAS.kind).isEqualTo(SomeEnum.Kind.VALUE)
        assertThat(SomeEnum.VALUE.value).isEqualTo(0)
    }

    @Test
    fun `unrecognized values keep their wire value`() {
        val unrecognized = SomeEnum.deserialize(10)

        assertThat(unrecognized.kind).isEqualTo(SomeEnum.Kind.UNRECOGNIZED)
        assertThat(unrecognized.value).isEqualTo(10)
        assertThat(unrecognized.name).isEqualTo("UNRECOGNIZED")
        assertThat(unrecognized).isNotEqualTo(SomeEnum.VALUE)
    }

    @Test
    fun `kind supports exhaustive matching`() {
        fun describe(value: SomeEnum) =
            when (value.kind) {
                SomeEnum.Kind.VALUE -> "value"
                SomeEnum.Kind.VALUE_2 -> "value 2"
                SomeEnum.Kind.UNRECOGNIZED -> "unrecognized ${value.value}"
            }

        assertThat(describe(SomeEnum.VALUE)).isEqualTo("value")
        assertThat(describe(SomeEnum.deserialize(10))).isEqualTo("unrecognized 10")
    }

    @Test
    fun `unrecognized values from the same enum are equal`() {
        val first = SomeEnum.deserialize(10)
        val second = SomeEnum.deserialize(10)

        assertThat(first).isEqualTo(second)
        assertThat(first.hashCode()).isEqualTo(second.hashCode())
    }

    @Test
    fun `equal wire values from different enums are unequal`() {
        assertThat(SomeEnum.VALUE).isNotEqualTo(MoreEnum.MORE_VALUE)
    }

    @Test
    fun `messages built with enum aliases are equal`() {
        val canonical = HasAnEnum { enum = SomeEnum.VALUE }
        val alias = HasAnEnum { enum = SomeEnum.VALUE_ALIAS }
        val unknownNumber = HasAnEnum { enum = SomeEnum.deserialize(10) }

        assertThat(alias.enum).isSameInstanceAs(SomeEnum.VALUE)
        assertThat(alias).isEqualTo(canonical)
        assertThat(alias.hashCode()).isEqualTo(canonical.hashCode())
        assertThat(HasAnEnum.deserialize(alias.serialize())).isEqualTo(alias)
        assertThat(unknownNumber.enum).isEqualTo(SomeEnum.deserialize(10))
    }

    @Test
    fun `messages accept aliases in collections and oneofs`() {
        val message =
            HasEnumCollections {
                enums = listOf(SomeEnum.VALUE_ALIAS)
                enumsByName = mapOf("alias" to SomeEnum.VALUE_ALIAS)
                optionalEnum = SomeEnum.VALUE_ALIAS
                selection = HasEnumCollections.Selection.SelectedEnum(SomeEnum.VALUE_ALIAS)
            }

        assertThat(message.enums.single()).isSameInstanceAs(SomeEnum.VALUE)
        assertThat(message.enumsByName.getValue("alias")).isSameInstanceAs(SomeEnum.VALUE)
        assertThat(message.optionalEnum).isSameInstanceAs(SomeEnum.VALUE)
        assertThat((message.selection as HasEnumCollections.Selection.SelectedEnum).selectedEnum)
            .isSameInstanceAs(SomeEnum.VALUE)
    }

    @OptIn(OnlyForUseByGeneratedProtoCode::class)
    @Test
    fun `builder plus retains alias identity and lazy map keys`() {
        val original = HasEnumCollections { enumsByName = mapOf("canonical" to SomeEnum.VALUE) }
        val pair = original.copy { enumsByName += "alias" to SomeEnum.VALUE_ALIAS }
        val map = original.copy { enumsByName += mapOf("alias" to SomeEnum.VALUE_ALIAS) }

        assertThat(pair.enumsByName.getValue("alias")).isSameInstanceAs(SomeEnum.VALUE)
        assertThat(map.enumsByName.getValue("alias")).isSameInstanceAs(SomeEnum.VALUE)
        assertThat(pair).isEqualTo(HasEnumCollections.deserialize(pair.serialize()))
        assertThat(map).isEqualTo(HasEnumCollections.deserialize(map.serialize()))

        val originalKeys = mutableListOf<Bytes>()
        val copiedKeys = mutableListOf<Bytes>()
        (original.enumsByName as LazyConvertingMap<*, *>).wireEntryForEach<Bytes, SomeEnum> { key, _ -> originalKeys.add(key) }
        (pair.enumsByName as LazyConvertingMap<*, *>).wireEntryForEach<Bytes, SomeEnum> { key, _ -> copiedKeys.add(key) }
        assertThat(copiedKeys.first()).isSameInstanceAs(originalKeys.single())
    }

    @Test
    fun `round trip preserves unknown enums`() {
        val with3 = HasMoreEnum { enum = MoreEnum.MORE_VALUE_3 }
        val as2 = HasAnEnum.deserialize(with3.serialize())

        assertThat(as2.enum).isEqualTo(SomeEnum.deserialize(2))

        val as3From2 = HasMoreEnum.deserialize(as2.serialize())

        assertThat(as3From2.enum).isEqualTo(MoreEnum.MORE_VALUE_3)
    }

    @Test
    fun `values named like generated members are suffixed and keep their proto names`() {
        assertThat(ReservedNames.Kind_.value).isEqualTo(1)
        assertThat(ReservedNames.Kind_.name).isEqualTo("Kind")
        assertThat(ReservedNames.name_.name).isEqualTo("name")
        assertThat(ReservedNames.ordinal_.value).isEqualTo(4)
        assertThat(ReservedNames.entries_.value).isEqualTo(5)
        assertThat(ReservedNames.value_.value).isEqualTo(6)
        assertThat(ReservedNames.deserialize(1)).isSameInstanceAs(ReservedNames.Kind_)
        assertThat(ReservedNames.Kind_.kind).isEqualTo(ReservedNames.Kind.Kind_)
    }

    @Test
    fun `a value named UNRECOGNIZED has its own kind`() {
        val named = ReservedNames.UNRECOGNIZED_
        val unknown = ReservedNames.deserialize(99)

        assertThat(named.kind).isEqualTo(ReservedNames.Kind.UNRECOGNIZED_)
        assertThat(unknown.kind).isEqualTo(ReservedNames.Kind.UNRECOGNIZED)
        assertThat(named.name).isEqualTo("UNRECOGNIZED")
        assertThat(ReservedNames.deserialize(2)).isSameInstanceAs(named)
    }
}
