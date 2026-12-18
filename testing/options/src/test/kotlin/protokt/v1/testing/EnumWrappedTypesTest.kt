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
import org.junit.jupiter.api.Test
import protokt.v1.google.protobuf.Syntax

private val wrapped =
    EnumWrappedTypes {
        syntax = SyntaxBox(Syntax.EDITIONS)
        optionalSyntax = SyntaxBox(Syntax.PROTO3)
        repeatedSyntax = listOf(SyntaxBox(Syntax.PROTO3), SyntaxBox(Syntax.EDITIONS))
        choice = EnumWrappedTypes.Choice.OneofSyntax(SyntaxBox(Syntax.PROTO3))
        mapSyntax = mapOf(1 to SyntaxBox(Syntax.EDITIONS))
    }

private val plain =
    EnumTypes {
        syntax = Syntax.EDITIONS
        optionalSyntax = Syntax.PROTO3
        repeatedSyntax = listOf(Syntax.PROTO3, Syntax.EDITIONS)
        choice = EnumTypes.Choice.OneofSyntax(Syntax.PROTO3)
        mapSyntax = mapOf(1 to Syntax.EDITIONS)
    }

class EnumWrappedTypesTest {
    @Test
    fun `wrapped enums serialize like unwrapped ones`() {
        assertThat(wrapped.serialize()).isEqualTo(plain.serialize())
        assertThat(wrapped.serializedSize()).isEqualTo(plain.serializedSize())
    }

    @Test
    fun `wrapped enums round trip`() {
        assertThat(EnumWrappedTypes.deserialize(plain.serialize())).isEqualTo(wrapped)
        assertThat(EnumWrappedTypes.deserialize(plain.serialize()).serialize()).isEqualTo(plain.serialize())
    }

    @Test
    fun `an unset wrapped enum has the wrapped default and serializes to nothing`() {
        val empty = EnumWrappedTypes {}

        assertThat(empty.syntax).isEqualTo(SyntaxBox(Syntax.PROTO2))
        assertThat(empty.optionalSyntax).isNull()
        assertThat(empty.serialize()).isEmpty()
        assertThat(EnumWrappedTypes.deserialize(empty.serialize())).isEqualTo(empty)
    }
}
