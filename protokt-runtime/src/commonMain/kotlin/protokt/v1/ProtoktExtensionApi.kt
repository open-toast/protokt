/*
 * Copyright (c) 2024 Toast, Inc.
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

/**
 * Marks API for implementing a protokt extension point: a [Codec] or a [CollectionFactory]. Generated code also uses
 * it. Application code that only reads and builds messages should not need it.
 */
@RequiresOptIn(
    message =
"""
This API is intended for implementations of protokt extension points, such as a Codec or a
CollectionFactory, and for generated protobuf code.
""",
    level = RequiresOptIn.Level.ERROR,
)
@Retention(AnnotationRetention.BINARY)
annotation class ProtoktExtensionApi
