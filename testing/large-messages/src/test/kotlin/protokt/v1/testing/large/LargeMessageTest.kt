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

package protokt.v1.testing.large

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import protokt.v1.Bytes

class LargeMessageTest {
    @Test
    fun `message with 300 mixed fields round trips`() {
        val message =
            LargeMixed {
                field1 = "first"
                field2 = 2
                field3 = 3L
                field4 = 4.0
                field5 = true
                field6 = Bytes.from(byteArrayOf(6))
                field7 = LargeEnum.ONE
                field8 = LargeNested { value = 8 }
                field9 = listOf("nine")
                field10 = listOf(10L)
                field11 = mapOf("eleven" to 11)
                field12 = 12
                field13 = "thirteen"
                field14 = 14u
                field15 = 15f
                field16 = -16L
                field300 = 300
            }

        val deserialized = LargeMixed.deserialize(message.serialize())

        assertThat(deserialized).isEqualTo(message)
        assertThat(deserialized.hashCode()).isEqualTo(message.hashCode())
        assertThat(deserialized.field1).isEqualTo("first")
        assertThat(deserialized.field8).isEqualTo(LargeNested { value = 8 })
        assertThat(deserialized.field11).containsExactly("eleven", 11)
        assertThat(deserialized.field300).isEqualTo(300)
        assertThat(deserialized.field17).isEmpty()
        assertThat(deserialized.field28).isNull()
    }

    @Test
    fun `copy of a large message changes only the assigned field`() {
        val message = LargeMixed { field1 = "first" }
        val copy = message.copy { field2 = 2 }

        assertThat(copy.field1).isEqualTo("first")
        assertThat(copy.field2).isEqualTo(2)
        assertThat(copy).isNotEqualTo(message)
        assertThat(copy.copy { field2 = 0 }).isEqualTo(message)
    }

    @Test
    fun `message with 130 double fields round trips`() {
        val message = LargeDoubles { field130 = 130.0 }

        assertThat(LargeDoubles.deserialize(message.serialize())).isEqualTo(message)
        assertThat(LargeDoubles { }.field130).isEqualTo(0.0)
    }

    @Test
    fun `message with 250 string fields round trips`() {
        val message = LargeStrings { field250 = "last" }

        assertThat(LargeStrings.deserialize(message.serialize())).isEqualTo(message)
        assertThat(LargeStrings { }.field250).isEmpty()
    }

    @Test
    fun `message with 1500 string fields round trips`() {
        val message =
            VeryLargeStrings {
                field1 = "first"
                field750 = "middle"
                field1500 = "last"
            }

        val deserialized = VeryLargeStrings.deserialize(message.serialize())

        assertThat(deserialized).isEqualTo(message)
        assertThat(deserialized.hashCode()).isEqualTo(message.hashCode())
        assertThat(deserialized.field750).isEqualTo("middle")
        assertThat(deserialized.field1500).isEqualTo("last")
        assertThat(deserialized.toString()).contains("field1500=last")
    }

    @Test
    fun `message with 3000 string fields round trips`() {
        val message =
            HugeStrings {
                field1 = "first"
                field1500 = "middle"
                field3000 = "last"
            }

        val deserialized = HugeStrings.deserialize(message.serialize())

        assertThat(deserialized).isEqualTo(message)
        assertThat(deserialized.hashCode()).isEqualTo(message.hashCode())
        assertThat(deserialized.serializedSize()).isEqualTo(message.serialize().size)
        assertThat(deserialized.field1500).isEqualTo("middle")
        assertThat(deserialized.field3000).isEqualTo("last")
        assertThat(deserialized.toString()).contains("field3000=last")
    }

    @Test
    fun `message with 3000 string fields compares every field`() {
        val message = HugeStrings { field1 = "first" }

        assertThat(message.copy { field1 = "other" }).isNotEqualTo(message)
        assertThat(message.copy { field1500 = "other" }).isNotEqualTo(message)
        assertThat(message.copy { field3000 = "other" }).isNotEqualTo(message)
        assertThat(message.copy { field3000 = "other" }.field1).isEqualTo("first")
    }

    @Test
    fun `message with 1000 mixed fields and a oneof round trips`() {
        val message =
            VeryLargeMixed {
                field1 = "first"
                field9 = listOf("a", "b")
                field11 = mapOf("k" to 1)
                field984 = LargeNested { value = 984 }
                field1000 = LargeNested { value = 1000 }
                choice = VeryLargeMixed.Choice.ChoiceB(5)
            }

        val deserialized = VeryLargeMixed.deserialize(message.serialize())

        assertThat(deserialized).isEqualTo(message)
        assertThat(deserialized.field9).containsExactly("a", "b").inOrder()
        assertThat(deserialized.field1000).isEqualTo(LargeNested { value = 1000 })
        assertThat(deserialized.choice).isEqualTo(VeryLargeMixed.Choice.ChoiceB(5))
    }

    @Test
    fun `large message preserves unknown fields`() {
        val withExtra = VeryLargeStrings { field1500 = "last" }
        val asSmaller = LargeStrings.deserialize(withExtra.serialize())

        assertThat(asSmaller.unknownFields.isEmpty()).isFalse()
        assertThat(VeryLargeStrings.deserialize(asSmaller.serialize())).isEqualTo(withExtra)
    }
}
