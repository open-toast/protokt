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

@file:OptIn(OnlyForUseByGeneratedProtoCode::class)

package protokt.v1

import kotlin.test.Test
import kotlin.test.assertFails
import kotlin.test.assertTrue

class PersistentCollectionFactoryTest {
    @Test
    fun freezingEmptyListDoesNotRetainMutableInput() {
        val input = mutableListOf<Int>()
        val frozen = PersistentCollectionFactory.freezeList(input)

        input.add(1)

        assertTrue(frozen.isEmpty())
    }

    @Test
    fun frozenListSubListCannotMutateTheList() {
        val frozen = PersistentCollectionFactory.freezeList(listOf(1, 2, 3))

        assertFails { (frozen.subList(0, 2) as MutableList<Int>).clear() }
    }
}
