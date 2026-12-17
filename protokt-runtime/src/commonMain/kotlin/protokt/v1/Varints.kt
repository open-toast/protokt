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

package protokt.v1

/**
 * Reads a varint of at most ten bytes supplied by [nextByte] and keeps its low 32 bits.
 */
internal inline fun readVarint32(nextByte: () -> Int): Int {
    var result = 0
    var shift = 0
    while (shift < 32) {
        val b = nextByte()
        result = result or ((b and 0x7f) shl shift)
        if (b and 0x80 == 0) {
            return result
        }
        shift += 7
    }
    repeat(5) {
        if (nextByte() and 0x80 == 0) {
            return result
        }
    }
    throw ProtoktDecodeException(WireFormat.MALFORMED_VARINT)
}

/**
 * Reads a varint of at most ten bytes supplied by [nextByte].
 */
internal inline fun readVarint64(nextByte: () -> Int): ULong {
    var result = 0UL
    var shift = 0
    while (shift < 64) {
        val b = nextByte()
        result = result or ((b.toLong() and 0x7f).toULong() shl shift)
        if (b and 0x80 == 0) {
            return result
        }
        shift += 7
    }
    throw ProtoktDecodeException(WireFormat.MALFORMED_VARINT)
}
