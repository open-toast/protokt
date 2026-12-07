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

package protokt.v1.grpc

import io.grpc.Drainable
import io.grpc.KnownLength
import protokt.v1.Message
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream

internal class MessageInputStream(
    private var message: Message?
) : InputStream(),
    Drainable,
    KnownLength {
    private var serialized: ByteArrayInputStream? = null

    override fun drainTo(target: OutputStream): Int {
        val pending = message
        if (pending != null) {
            val size = pending.serializedSize()
            pending.serialize(target)
            message = null
            return size
        }

        val remaining = serialized ?: return 0
        val size = remaining.available()
        remaining.copyTo(target)
        serialized = null
        return size
    }

    override fun read(): Int =
        materialize()?.read() ?: -1

    override fun read(b: ByteArray, off: Int, len: Int): Int =
        materialize()?.read(b, off, len) ?: -1

    override fun available(): Int =
        message?.serializedSize() ?: serialized?.available() ?: 0

    private fun materialize(): ByteArrayInputStream? {
        val pending = message
        if (pending != null) {
            serialized = ByteArrayInputStream(pending.serialize())
            message = null
        }
        return serialized
    }
}
