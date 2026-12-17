/*
 * Copyright (c) 2021 Toast, Inc.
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

package protokt.v1.testing.android

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import protokt.v1.OptimalJvmCodec
import protokt.v1.ProtoktRuntime

class AndroidProtobufTest {
    @BeforeEach
    fun configureProtoktRuntime() {
        ProtoktRuntime.configure(OptimalJvmCodec)
    }

    @Test
    fun `can use protobuf lite on android protos`() {
        assertThat(
            TestMessage.deserialize(TestMessage { foo = "foo" }.serialize()).foo
        ).isEqualTo("foo")
    }

    @Test
    fun `protokt descriptor isn't available`() {
        assertThrows<ClassNotFoundException> {
            Class.forName("com.toasttab.protokt.ext.Protokt")
        }
    }
}
