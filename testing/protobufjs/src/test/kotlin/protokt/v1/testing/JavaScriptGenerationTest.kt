/*
 * Copyright (c) 2022 Toast, Inc.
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

import protokt.v1.ProtobufJsCodec
import protokt.v1.ProtoktRuntime
import protokt.v1.configureLong
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class JavaScriptGenerationTest {
    @BeforeTest
    fun before() {
        configureLong()
        ProtoktRuntime.configure(ProtobufJsCodec)
    }

    @Test
    fun test_js_test_round_trip() {
        val jsTest = JsTest { foo = "1" }

        val deserialized = JsTest.deserialize(jsTest.serialize())

        assertEquals(jsTest, deserialized)
    }
}
