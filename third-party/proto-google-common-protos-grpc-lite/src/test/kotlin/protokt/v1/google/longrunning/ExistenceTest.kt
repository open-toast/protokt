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

@file:OptIn(protokt.v1.OnlyForUseByGeneratedProtoCode::class)

package protokt.v1.google.longrunning

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import protokt.v1.grpc.SchemaDescriptor

class ExistenceTest {
    @Test
    fun `descriptors exist`() {
        assertThat(OperationsGrpc::class).isNotNull()
    }

    @Test
    fun `service reports an unavailable file descriptor`() {
        val schemaDescriptor = OperationsGrpc.getServiceDescriptor().schemaDescriptor as SchemaDescriptor

        assertThrows<IllegalStateException> { schemaDescriptor.resolveFileDescriptor() }
    }
}
